package com.spectest.web.parser;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.Problem;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.spectest.web.service.AstParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Scans a Maven project's src/main/java tree with JavaParser (Java 21) and inventories
 * public classes and methods eligible for jqwik property-based test generation.
 */
@Service
public class JavaAstInventoryService {

    private static final Set<String> SUPPORTED_TYPES = Set.of(
        "int", "long", "double", "boolean", "String", "java.lang.String"
    );

    public InventoryResult scanProject(Path projectRoot) {
        if (projectRoot == null || !Files.isDirectory(projectRoot)) {
            throw new AstParseException("Project root directory does not exist.");
        }
        Path sourceDir = projectRoot.resolve("src/main/java");
        if (!Files.isDirectory(sourceDir)) {
            throw new AstParseException("Missing src/main/java directory in Maven project.");
        }

        List<Path> javaFiles;
        try (var stream = Files.walk(sourceDir)) {
            javaFiles = stream
                .filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().endsWith(".java"))
                .sorted(Comparator.comparing(Path::toString))
                .toList();
        } catch (IOException ex) {
            throw new AstParseException("Failed to traverse src/main/java directory.", ex);
        }

        ParserConfiguration config = new ParserConfiguration()
            .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21);
        JavaParser parser = new JavaParser(config);

        List<ClassInventory> classes = new ArrayList<>();
        for (Path javaFile : javaFiles) {
            String relativePath = projectRoot.relativize(javaFile).toString().replace('\\', '/');
            CompilationUnit cu;
            try {
                String source = Files.readString(javaFile, StandardCharsets.UTF_8);
                ParseResult<CompilationUnit> result = parser.parse(source);
                if (!result.isSuccessful() || result.getResult().isEmpty()) {
                    String summary = result.getProblems().stream()
                        .limit(3)
                        .map(Problem::getVerboseMessage)
                        .collect(Collectors.joining("; "));
                    if (summary.isBlank()) {
                        summary = "Syntax error";
                    }
                    throw new AstParseException("Java syntax error in " + relativePath + ": " + summary);
                }
                cu = result.getResult().get();
            } catch (IOException ex) {
                throw new AstParseException("Failed to read Java source file: " + relativePath, ex);
            }

            String packageName = cu.getPackageDeclaration()
                .map(pkg -> pkg.getNameAsString())
                .orElse("");

            for (TypeDeclaration<?> typeDecl : cu.findAll(TypeDeclaration.class)) {
                if (!typeDecl.isTopLevelType() && !(typeDecl.isNestedType() && typeDecl.isPublic() && typeDecl.isStatic())) {
                    continue;
                }
                if (typeDecl.isEnumDeclaration() || typeDecl.isAnnotationDeclaration()) {
                    continue;
                }
                boolean isEligibleType = false;
                boolean hasNoArgConstructor = false;
                if (typeDecl instanceof ClassOrInterfaceDeclaration cid) {
                    if (!cid.isInterface() && !cid.isAbstract() && cid.isPublic()) {
                        hasNoArgConstructor = cid.getConstructors().isEmpty()
                            || cid.getConstructors().stream().anyMatch(c -> c.isPublic() && c.getParameters().isEmpty());
                        isEligibleType = true;
                    }
                } else if (typeDecl instanceof RecordDeclaration rd && rd.isPublic()) {
                    hasNoArgConstructor = false;
                    isEligibleType = true;
                }
                if (!isEligibleType) {
                    continue;
                }

                String simpleName = typeDecl.getNameAsString();
                String fqcn = typeDecl.getFullyQualifiedName()
                    .orElse(packageName.isEmpty() ? simpleName : packageName + "." + simpleName);

                List<MethodSignature> eligibleMethods = new ArrayList<>();
                for (MethodDeclaration method : typeDecl.getMethods()) {
                    if (!method.isPublic() || method.isAbstract()) {
                        continue;
                    }
                    if (!hasNoArgConstructor && !method.isStatic()) {
                        continue;
                    }
                    String rawReturnType = method.getType().asString();
                    if (!SUPPORTED_TYPES.contains(rawReturnType)) {
                        continue;
                    }
                    boolean allParamsSupported = true;
                    List<ParamInfo> params = new ArrayList<>();
                    for (Parameter param : method.getParameters()) {
                        String rawParamType = param.getType().asString();
                        if (!SUPPORTED_TYPES.contains(rawParamType)) {
                            allParamsSupported = false;
                            break;
                        }
                        String normalizedParamType = "java.lang.String".equals(rawParamType) ? "String" : rawParamType;
                        params.add(new ParamInfo(param.getNameAsString(), normalizedParamType));
                    }
                    if (!allParamsSupported) {
                        continue;
                    }
                    String normalizedReturnType = "java.lang.String".equals(rawReturnType) ? "String" : rawReturnType;
                    String paramListDisplay = params.stream()
                        .map(ParamInfo::type)
                        .collect(Collectors.joining(", "));
                    String signatureDisplay = method.getNameAsString() + "(" + paramListDisplay + ")";
                    eligibleMethods.add(new MethodSignature(
                        fqcn,
                        method.getNameAsString(),
                        signatureDisplay,
                        normalizedReturnType,
                        params,
                        method.isStatic(),
                        hasNoArgConstructor
                    ));
                }

                boolean hasStaticMethod = eligibleMethods.stream().anyMatch(MethodSignature::isStatic);
                if (!eligibleMethods.isEmpty() && (hasNoArgConstructor || hasStaticMethod)) {
                    classes.add(new ClassInventory(fqcn, simpleName, eligibleMethods));
                }
            }
        }

        return new InventoryResult(classes, javaFiles.size());
    }

    public record ParamInfo(String name, String type) {
    }

    public record MethodSignature(
        String className,
        String methodName,
        String signatureDisplay,
        String returnType,
        List<ParamInfo> parameters,
        boolean isStatic,
        boolean hasNoArgConstructor
    ) {
        public MethodSignature {
            parameters = parameters == null ? List.of() : List.copyOf(parameters);
        }
    }

    public record ClassInventory(String fullyQualifiedName, String simpleName, List<MethodSignature> eligibleMethods) {
        public ClassInventory {
            eligibleMethods = eligibleMethods == null ? List.of() : List.copyOf(eligibleMethods);
        }
    }

    public record InventoryResult(List<ClassInventory> classes, int totalFilesScanned) {
        public InventoryResult {
            classes = classes == null ? List.of() : List.copyOf(classes);
        }
    }
}

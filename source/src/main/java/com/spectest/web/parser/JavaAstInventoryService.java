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

        List<Path> javaFiles = collectJavaFiles(sourceDir);
        JavaParser parser = new JavaParser(
            new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));

        List<ClassInventory> classes = new ArrayList<>();
        for (Path javaFile : javaFiles) {
            CompilationUnit cu = parseCompilationUnit(parser, projectRoot, javaFile);
            String packageName = cu.getPackageDeclaration()
                .map(pkg -> pkg.getNameAsString())
                .orElse("");
            for (TypeDeclaration<?> typeDecl : cu.findAll(TypeDeclaration.class)) {
                if (!isEligibleClass(typeDecl)) {
                    continue;
                }
                boolean hasNoArgConstructor = hasPublicNoArgConstructor(typeDecl);
                String simpleName = typeDecl.getNameAsString();
                String fqcn = typeDecl.getFullyQualifiedName()
                    .orElse(packageName.isEmpty() ? simpleName : packageName + "." + simpleName);

                List<MethodSignature> eligibleMethods = typeDecl.getMethods().stream()
                    .filter(method -> isEligibleMethod(method, hasNoArgConstructor))
                    .map(method -> toMethodSignature(fqcn, method, hasNoArgConstructor))
                    .toList();

                boolean hasStaticMethod = eligibleMethods.stream().anyMatch(MethodSignature::isStatic);
                if (!eligibleMethods.isEmpty() && (hasNoArgConstructor || hasStaticMethod)) {
                    classes.add(new ClassInventory(fqcn, simpleName, eligibleMethods));
                }
            }
        }

        return new InventoryResult(classes, javaFiles.size());
    }

    private List<Path> collectJavaFiles(Path sourceDir) {
        try (var stream = Files.walk(sourceDir)) {
            return stream
                .filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().endsWith(".java"))
                .sorted(Comparator.comparing(Path::toString))
                .toList();
        } catch (IOException ex) {
            throw new AstParseException("Failed to traverse src/main/java directory.", ex);
        }
    }

    private CompilationUnit parseCompilationUnit(JavaParser parser, Path projectRoot, Path javaFile) {
        String relativePath = projectRoot.relativize(javaFile).toString().replace('\\', '/');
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
            return result.getResult().get();
        } catch (IOException ex) {
            throw new AstParseException("Failed to read Java source file: " + relativePath, ex);
        }
    }

    boolean isEligibleClass(TypeDeclaration<?> typeDecl) {
        if (!typeDecl.isTopLevelType() && !(typeDecl.isNestedType() && typeDecl.isPublic() && typeDecl.isStatic())) {
            return false;
        }
        if (typeDecl instanceof ClassOrInterfaceDeclaration cid) {
            return !cid.isInterface() && !cid.isAbstract() && cid.isPublic();
        }
        return typeDecl instanceof RecordDeclaration rd && rd.isPublic();
    }

    private boolean hasPublicNoArgConstructor(TypeDeclaration<?> typeDecl) {
        if (!(typeDecl instanceof ClassOrInterfaceDeclaration cid)) {
            return false;
        }
        return cid.getConstructors().isEmpty()
            || cid.getConstructors().stream().anyMatch(c -> c.isPublic() && c.getParameters().isEmpty());
    }

    boolean isEligibleMethod(MethodDeclaration method, boolean hasNoArgConstructor) {
        if (!method.isPublic() || method.isAbstract()) {
            return false;
        }
        if (!hasNoArgConstructor && !method.isStatic()) {
            return false;
        }
        if (!SUPPORTED_TYPES.contains(method.getType().asString())) {
            return false;
        }
        return method.getParameters().stream()
            .allMatch(param -> SUPPORTED_TYPES.contains(param.getType().asString()));
    }

    MethodSignature toMethodSignature(String fqcn, MethodDeclaration method, boolean hasNoArgConstructor) {
        List<ParamInfo> params = new ArrayList<>();
        for (Parameter param : method.getParameters()) {
            params.add(new ParamInfo(param.getNameAsString(), normalizeTypeName(param.getType().asString())));
        }
        String normalizedReturnType = normalizeTypeName(method.getType().asString());
        String paramListDisplay = params.stream()
            .map(ParamInfo::type)
            .collect(Collectors.joining(", "));
        String signatureDisplay = method.getNameAsString() + "(" + paramListDisplay + ")";
        return new MethodSignature(
            fqcn,
            method.getNameAsString(),
            signatureDisplay,
            normalizedReturnType,
            params,
            method.isStatic(),
            hasNoArgConstructor
        );
    }

    String normalizeTypeName(String rawType) {
        return "java.lang.String".equals(rawType) ? "String" : rawType;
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

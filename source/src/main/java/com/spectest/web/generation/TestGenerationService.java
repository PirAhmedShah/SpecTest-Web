package com.spectest.web.generation;

import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.GeneratedTest;
import com.spectest.web.persistence.GeneratedTestRepository;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.InvariantRepository;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.SpecTestException;
import com.spectest.web.service.ValidationException;
import com.spectest.web.service.WorkspaceService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates deterministic jqwik property tests for APPROVED invariants into a dedicated
 * staging directory without mutating the read-only workspace snapshot.
 */
@Service
public class TestGenerationService {

    private static final String GENERATED_PACKAGE = "com.spectest.generated";
    private static final String TEMPLATE_VERSION = "1.0";

    private final Path workspacesDir;
    private final WorkspaceService workspaceService;
    private final InvariantRepository invariantRepository;
    private final GeneratedTestRepository generatedTestRepository;
    private final JavaAstInventoryService astInventoryService;
    private final Map<Invariant.PropertyType, PropertyTemplateStrategy> strategies;

    public TestGenerationService(
            @Value("${spectest.storage.workspaces-dir:./data/workspaces}") String workspacesDir,
            WorkspaceService workspaceService,
            InvariantRepository invariantRepository,
            GeneratedTestRepository generatedTestRepository,
            JavaAstInventoryService astInventoryService,
            List<PropertyTemplateStrategy> strategyList) {
        this.workspacesDir = Path.of(workspacesDir).toAbsolutePath().normalize();
        this.workspaceService = workspaceService;
        this.invariantRepository = invariantRepository;
        this.generatedTestRepository = generatedTestRepository;
        this.astInventoryService = astInventoryService;
        this.strategies = new EnumMap<>(Invariant.PropertyType.class);
        for (PropertyTemplateStrategy strategy : strategyList) {
            this.strategies.put(strategy.supportedType(), strategy);
        }
    }

    @Transactional
    public List<GeneratedTest> generateForWorkspace(Long workspaceId, int sampleCount, Long userId, boolean isAdmin) {
        if (sampleCount < GeneratedTestContext.MIN_SAMPLES || sampleCount > GeneratedTestContext.MAX_SAMPLES) {
            throw new ValidationException(
                "Sample count must be between " + GeneratedTestContext.MIN_SAMPLES
                    + " and " + GeneratedTestContext.MAX_SAMPLES + ".");
        }

        Workspace workspace = workspaceService.getOwnedOrAdminWorkspace(workspaceId, userId, isAdmin);
        Path projectRoot = Path.of(workspace.getRootPath());
        if (!Files.isDirectory(projectRoot)) {
            throw new ValidationException("Workspace source directory is not present on disk.");
        }

        List<Invariant> approved = invariantRepository
            .findByRequirementWorkspaceIdAndStatus(workspaceId, Invariant.Status.APPROVED)
            .stream()
            .filter(inv -> inv.getPropertyType() != Invariant.PropertyType.MANUAL_ONLY)
            .toList();

        if (approved.isEmpty()) {
            throw new ValidationException("At least one APPROVED automated invariant is required to generate tests.");
        }

        JavaAstInventoryService.InventoryResult inventory = astInventoryService.scanProject(projectRoot);
        Path stagingRoot = resolveStagingDir(workspaceId);
        clearDirectory(stagingRoot);

        List<GeneratedTest> existingTests = generatedTestRepository.findByInvariantRequirementWorkspaceId(workspaceId);
        if (!existingTests.isEmpty()) {
            generatedTestRepository.deleteAll(existingTests);
        }

        List<GeneratedTest> generated = new ArrayList<>();
        for (Invariant invariant : approved) {
            Requirement requirement = invariant.getRequirement();
            JavaAstInventoryService.MethodSignature method = resolveMethod(inventory, requirement);
            PropertyTemplateStrategy strategy = strategies.get(invariant.getPropertyType());
            if (strategy == null) {
                throw new ValidationException("No generation strategy available for " + invariant.getPropertyType());
            }

            String className = buildGeneratedClassName(requirement.getExternalKey(), invariant.getId());
            GeneratedTestContext context = new GeneratedTestContext(
                requirement,
                invariant,
                method,
                sampleCount,
                GENERATED_PACKAGE,
                className
            );
            String source = strategy.generateTestClassSource(context);
            String relativePath = "src/test/java/" + GENERATED_PACKAGE.replace('.', '/') + "/" + className + ".java";
            Path targetFile = stagingRoot.resolve(relativePath);
            try {
                Path parent = targetFile.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.writeString(targetFile, source, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                throw new SpecTestException("GENERATION_IO_ERROR", "Failed to write generated test file.", ex);
            }

            GeneratedTest testRecord = new GeneratedTest();
            testRecord.setInvariant(invariant);
            testRecord.setRelativePath(relativePath);
            testRecord.setTemplateVersion(TEMPLATE_VERSION);
            testRecord.setCompileStatus(GeneratedTest.CompileStatus.GENERATED);
            generated.add(generatedTestRepository.save(testRecord));
        }

        return generated;
    }

    public Path resolveStagingDir(Long workspaceId) {
        return workspacesDir.resolve("generated-tests").resolve(String.valueOf(workspaceId)).normalize();
    }

    private JavaAstInventoryService.MethodSignature resolveMethod(
            JavaAstInventoryService.InventoryResult inventory,
            Requirement requirement) {
        for (JavaAstInventoryService.ClassInventory cls : inventory.classes()) {
            if (cls.fullyQualifiedName().equals(requirement.getTargetClass())
                    || cls.simpleName().equals(requirement.getTargetClass())) {
                for (JavaAstInventoryService.MethodSignature method : cls.eligibleMethods()) {
                    if (method.signatureDisplay().equals(requirement.getTargetMethod())
                            || method.methodName().equals(requirement.getTargetMethod())) {
                        return method;
                    }
                }
            }
        }
        throw new ValidationException(
            "Target method not found in AST inventory: "
                + requirement.getTargetClass() + "#" + requirement.getTargetMethod());
    }

    private String buildGeneratedClassName(String externalKey, Long invariantId) {
        String keyPart = externalKey == null ? "Req" : externalKey.replaceAll("[^A-Za-z0-9]", "");
        if (keyPart.isEmpty() || !Character.isLetter(keyPart.charAt(0))) {
            keyPart = "Req" + keyPart;
        }
        return keyPart + "Inv" + invariantId + "PropertyTest";
    }

    private void clearDirectory(Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ex) {
                    throw new SpecTestException("GENERATION_IO_ERROR", "Failed to clean staging directory.", ex);
                }
            });
        } catch (IOException ex) {
            throw new SpecTestException("GENERATION_IO_ERROR", "Failed to traverse staging directory.", ex);
        }
    }
}

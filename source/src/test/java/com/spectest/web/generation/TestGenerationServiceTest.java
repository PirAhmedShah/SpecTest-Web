package com.spectest.web.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.GeneratedTest;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.InvariantService;
import com.spectest.web.service.RequirementService;
import com.spectest.web.service.UserService;
import com.spectest.web.service.ValidationException;
import com.spectest.web.service.WorkspaceService;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TestGenerationServiceTest {

    @Autowired
    TestGenerationService testGenerationService;

    @Autowired
    WorkspaceService workspaceService;

    @Autowired
    RequirementService requirementService;

    @Autowired
    InvariantService invariantService;

    @Autowired
    UserService userService;

    private byte[] buildCalcZip() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            zos.putNextEntry(new ZipEntry("pom.xml"));
            zos.write("<project><modelVersion>4.0.0</modelVersion></project>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("src/main/java/com/demo/Calculator.java"));
            zos.write("""
                package com.demo;
                public class Calculator {
                    public int calculateDiscount(int price, int percent) { return price - (price * percent / 100); }
                }
                """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return bos.toByteArray();
    }

    @Test
    void stagesGeneratedTestsSeparatelyAndNeverMutatesWorkspaceSnapshot() throws Exception {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        Workspace ws = workspaceService.createAndImportWorkspace(owner.getId(), "Gen WS", buildCalcZip());
        Requirement req = requirementService.createRequirement(
            ws.getId(), owner.getId(), false,
            "Bounded discount", "Result in 0..10000", "com.demo.Calculator", "calculateDiscount(int, int)");

        assertThrows(ValidationException.class,
            () -> testGenerationService.generateForWorkspace(ws.getId(), 100, owner.getId(), false));

        Invariant approved = invariantService.createManualInvariant(
            req.getId(), owner.getId(), false,
            Invariant.PropertyType.NUMERIC_RANGE,
            "{\"min\": 0, \"max\": 10000, \"paramMin\": 0, \"paramMax\": 100}",
            "Bounded discount");
        invariantService.reviewInvariant(approved.getId(), owner.getId(), false, Invariant.Status.APPROVED);

        Invariant manualOnly = invariantService.createManualInvariant(
            req.getId(), owner.getId(), false,
            Invariant.PropertyType.MANUAL_ONLY,
            "{}",
            "Manual note");
        assertEquals(Invariant.Status.MANUAL_ONLY, manualOnly.getStatus());

        assertThrows(ValidationException.class,
            () -> testGenerationService.generateForWorkspace(ws.getId(), 5, owner.getId(), false));

        List<GeneratedTest> generated = testGenerationService.generateForWorkspace(ws.getId(), 50, owner.getId(), false);
        assertEquals(1, generated.size());

        Path stagedFile = testGenerationService.resolveStagingDir(ws.getId()).resolve(generated.get(0).getRelativePath());
        assertTrue(Files.isRegularFile(stagedFile));
        assertTrue(Files.readString(stagedFile).contains("@Property(tries = 50)"));

        Path snapshotTestDir = Path.of(ws.getRootPath()).resolve("src/test/java/com/spectest/generated");
        assertFalse(Files.exists(snapshotTestDir));
    }
}

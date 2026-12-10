package com.spectest.web.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class TestRunServiceTest {

    @Autowired
    TestRunService testRunService;

    @Autowired
    WorkspaceService workspaceService;

    @Autowired
    RequirementService requirementService;

    @Autowired
    InvariantService invariantService;

    @Autowired
    UserService userService;

    @MockitoBean
    ProcessExecutor processExecutor;

    private byte[] buildCalcZip() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            zos.putNextEntry(new ZipEntry("pom.xml"));
            zos.write("<project><dependencies></dependencies></project>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("src/main/java/com/demo/Calculator.java"));
            zos.write("""
                package com.demo;
                public class Calculator {
                    public int calculateDiscount(int price, int percent) { return price - percent; }
                }
                """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return bos.toByteArray();
    }

    @Test
    void triggersAsyncGeneratedRunAndPersistsLinkedResults() throws Exception {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        Workspace ws = workspaceService.createAndImportWorkspace(owner.getId(), "Run Async WS", buildCalcZip());
        Requirement req = requirementService.createRequirement(
            ws.getId(), owner.getId(), false,
            "Discount range", "Result >= 0", "com.demo.Calculator", "calculateDiscount(int, int)");
        Invariant inv = invariantService.createManualInvariant(
            req.getId(), owner.getId(), false,
            Invariant.PropertyType.NUMERIC_RANGE,
            "{\"min\": 0, \"max\": 1000}",
            "Bounded");
        invariantService.reviewInvariant(inv.getId(), owner.getId(), false, Invariant.Status.APPROVED);

        String testClassName = "REQ001Inv" + inv.getId() + "PropertyTest";
        when(processExecutor.execute(any(), any(), any())).thenAnswer(invocation -> {
            Path workDir = invocation.getArgument(1);
            Path reports = workDir.resolve("target/surefire-reports");
            Files.createDirectories(reports);
            Files.writeString(reports.resolve("TEST-" + testClassName + ".xml"),
                "<testsuite><testcase name=\"propertyHolds\" classname=\"com.spectest.generated."
                    + testClassName + "\" time=\"0.045\"/></testsuite>");
            return new ProcessExecutor.ExecutionOutcome(0, "Tests run: 1", "", false);
        });

        TestRun run = testRunService.triggerRun(ws.getId(), TestRun.RunType.GENERATED, 100, owner.getId(), false);
        TestRun completed = waitForTerminalStatus(run.getId(), owner.getId());
        assertEquals(TestRun.Status.COMPLETED, completed.getStatus());
        assertNotNull(completed.getCompletedAt());

        List<TestResult> results = testRunService.getResults(run.getId(), owner.getId(), false);
        assertEquals(1, results.size());
        assertEquals(TestResult.Outcome.PASSED, results.get(0).getOutcome());
        assertNotNull(results.get(0).getInvariant());
        assertEquals(inv.getId(), results.get(0).getInvariant().getId());
    }

    @Test
    void rejectsInvalidSampleCountAndMissingApprovedInvariants() throws Exception {
        AppUser owner = userService.getByEmail("demo@spectest.local");
        Workspace ws = workspaceService.createAndImportWorkspace(owner.getId(), "Run Guard WS", buildCalcZip());

        assertThrows(ValidationException.class,
            () -> testRunService.triggerRun(ws.getId(), TestRun.RunType.BASELINE, 9, owner.getId(), false));
        assertThrows(ValidationException.class,
            () -> testRunService.triggerRun(ws.getId(), TestRun.RunType.GENERATED, 100, owner.getId(), false));
    }

    private TestRun waitForTerminalStatus(Long runId, Long userId) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            TestRun current = testRunService.getRun(runId, userId, false);
            if (current.getStatus() != TestRun.Status.QUEUED && current.getStatus() != TestRun.Status.RUNNING) {
                return current;
            }
            Thread.sleep(50);
        }
        return testRunService.getRun(runId, userId, false);
    }
}

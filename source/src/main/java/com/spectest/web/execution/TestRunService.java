package com.spectest.web.execution;

import com.spectest.web.generation.GeneratedTestContext;
import com.spectest.web.generation.TestGenerationService;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestResultRepository;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.TestRunRepository;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.NotFoundException;
import com.spectest.web.service.ValidationException;
import com.spectest.web.service.WorkspaceService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TestRunService {

    private final TestRunRepository testRunRepository;
    private final TestResultRepository testResultRepository;
    private final WorkspaceService workspaceService;
    private final TestGenerationService testGenerationService;
    private final SandboxAsyncRunner sandboxAsyncRunner;

    public TestRunService(
            TestRunRepository testRunRepository,
            TestResultRepository testResultRepository,
            WorkspaceService workspaceService,
            TestGenerationService testGenerationService,
            SandboxAsyncRunner sandboxAsyncRunner) {
        this.testRunRepository = testRunRepository;
        this.testResultRepository = testResultRepository;
        this.workspaceService = workspaceService;
        this.testGenerationService = testGenerationService;
        this.sandboxAsyncRunner = sandboxAsyncRunner;
    }

    public TestRun triggerRun(
            Long workspaceId,
            TestRun.RunType runType,
            int sampleCount,
            Long userId,
            boolean isAdmin) {
        if (runType == null) {
            throw new ValidationException("Run type is required.");
        }
        if (sampleCount < GeneratedTestContext.MIN_SAMPLES || sampleCount > GeneratedTestContext.MAX_SAMPLES) {
            throw new ValidationException(
                "Sample count must be between " + GeneratedTestContext.MIN_SAMPLES
                    + " and " + GeneratedTestContext.MAX_SAMPLES + ".");
        }

        Workspace workspace = workspaceService.getOwnedOrAdminWorkspace(workspaceId, userId, isAdmin);
        if (workspace.getState() != Workspace.State.IMPORTED && workspace.getState() != Workspace.State.PARSED) {
            throw new ValidationException("Workspace must be in IMPORTED or PARSED state before running tests.");
        }
        if (!Files.isDirectory(Path.of(workspace.getRootPath()))) {
            throw new ValidationException("Workspace source directory is not present on disk.");
        }

        if (runType == TestRun.RunType.GENERATED) {
            testGenerationService.generateForWorkspace(workspaceId, sampleCount, userId, isAdmin);
        }

        TestRun run = new TestRun();
        run.setWorkspace(workspace);
        run.setRunType(runType);
        run.setSampleCount(sampleCount);
        run.setStatus(TestRun.Status.QUEUED);
        TestRun saved = testRunRepository.save(run);

        sandboxAsyncRunner.executeRunAsync(saved.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<TestRun> listByWorkspace(Long workspaceId, Long userId, boolean isAdmin) {
        workspaceService.getAccessibleWorkspace(workspaceId, userId, isAdmin);
        return testRunRepository.findByWorkspaceIdOrderByStartedAtDesc(workspaceId);
    }

    @Transactional(readOnly = true)
    public TestRun getRun(Long runId, Long userId, boolean isAdmin) {
        TestRun run = testRunRepository.findById(runId)
            .orElseThrow(() -> new NotFoundException("Test run not found."));
        workspaceService.getAccessibleWorkspace(run.getWorkspace().getId(), userId, isAdmin);
        Hibernate.initialize(run.getWorkspace());
        return run;
    }

    @Transactional(readOnly = true)
    public List<TestResult> getResults(Long runId, Long userId, boolean isAdmin) {
        getRun(runId, userId, isAdmin);
        List<TestResult> results = testResultRepository.findByTestRunIdOrderByIdAsc(runId);
        results.forEach(r -> Hibernate.initialize(r.getInvariant()));
        return results;
    }
}

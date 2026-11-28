package com.spectest.web.execution;

import com.spectest.web.persistence.GeneratedTest;
import com.spectest.web.persistence.GeneratedTestRepository;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestResultRepository;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.TestRunRepository;
import com.spectest.web.persistence.Workspace;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.hibernate.Hibernate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SandboxAsyncRunner {

    private static final Logger log = LoggerFactory.getLogger(SandboxAsyncRunner.class);

    private final TestRunRepository testRunRepository;
    private final TestResultRepository testResultRepository;
    private final GeneratedTestRepository generatedTestRepository;
    private final DockerSandboxFacade dockerSandboxFacade;
    private final TransactionTemplate txTemplate;

    public SandboxAsyncRunner(
            TestRunRepository testRunRepository,
            TestResultRepository testResultRepository,
            GeneratedTestRepository generatedTestRepository,
            DockerSandboxFacade dockerSandboxFacade,
            PlatformTransactionManager transactionManager) {
        this.testRunRepository = testRunRepository;
        this.testResultRepository = testResultRepository;
        this.generatedTestRepository = generatedTestRepository;
        this.dockerSandboxFacade = dockerSandboxFacade;
        this.txTemplate = new TransactionTemplate(transactionManager);
    }

    @Async("sandboxTaskExecutor")
    public CompletableFuture<Void> executeRunAsync(Long runId) {
        try {
            RunExecutionInput input = txTemplate.execute(status -> markRunning(runId));
            if (input == null) {
                return CompletableFuture.completedFuture(null);
            }

            DockerSandboxFacade.SandboxOutcome outcome =
                dockerSandboxFacade.executeInSandbox(input.workspace(), input.runType());

            txTemplate.executeWithoutResult(status -> persistOutcome(runId, input.workspace().getId(), input.runType(), outcome));
        } catch (Exception ex) {
            log.warn("Sandbox execution failed for runId={}: {}", runId, ex.getMessage());
            txTemplate.executeWithoutResult(status -> markFailed(runId));
        }
        return CompletableFuture.completedFuture(null);
    }

    private RunExecutionInput markRunning(Long runId) {
        TestRun run = testRunRepository.findById(runId).orElse(null);
        if (run == null) {
            return null;
        }
        run.setStatus(TestRun.Status.RUNNING);
        testRunRepository.save(run);
        Workspace workspace = run.getWorkspace();
        Hibernate.initialize(workspace);
        return new RunExecutionInput(workspace, run.getRunType());
    }

    private void persistOutcome(
            Long runId,
            Long workspaceId,
            TestRun.RunType runType,
            DockerSandboxFacade.SandboxOutcome outcome) {
        TestRun run = testRunRepository.findById(runId).orElse(null);
        if (run == null) {
            return;
        }

        Map<String, Invariant> classToInvariant = new HashMap<>();
        List<GeneratedTest> generatedTests = List.of();
        if (runType == TestRun.RunType.GENERATED) {
            generatedTests = generatedTestRepository.findByInvariantRequirementWorkspaceId(workspaceId);
            for (GeneratedTest gt : generatedTests) {
                String className = extractClassName(gt.getRelativePath());
                classToInvariant.put(className, gt.getInvariant());
                gt.setCompileStatus(outcome.results().isEmpty()
                    ? GeneratedTest.CompileStatus.FAILED
                    : GeneratedTest.CompileStatus.COMPILED);
                generatedTestRepository.save(gt);
            }
        }

        for (SurefireXmlParser.ParsedTestResult parsed : outcome.results()) {
            TestResult result = new TestResult();
            result.setTestRun(run);
            result.setTestName(parsed.testName());
            result.setOutcome(parsed.outcome());
            result.setDurationMs(parsed.durationMs());
            result.setFailureMessage(parsed.failureMessage());
            if (runType == TestRun.RunType.GENERATED) {
                result.setInvariant(matchInvariant(parsed.testName(), classToInvariant));
            }
            testResultRepository.save(result);
        }

        run.setStatus(outcome.status());
        run.setCompletedAt(Instant.now());
        testRunRepository.save(run);
    }

    private void markFailed(Long runId) {
        TestRun run = testRunRepository.findById(runId).orElse(null);
        if (run == null) {
            return;
        }
        if (run.getRunType() == TestRun.RunType.GENERATED) {
            List<GeneratedTest> generatedTests =
                generatedTestRepository.findByInvariantRequirementWorkspaceId(run.getWorkspace().getId());
            for (GeneratedTest gt : generatedTests) {
                if (gt.getCompileStatus() == GeneratedTest.CompileStatus.GENERATED) {
                    gt.setCompileStatus(GeneratedTest.CompileStatus.FAILED);
                    generatedTestRepository.save(gt);
                }
            }
        }
        run.setStatus(TestRun.Status.FAILED);
        run.setCompletedAt(Instant.now());
        testRunRepository.save(run);
    }

    private String extractClassName(String relativePath) {
        String fileName = relativePath;
        int slash = fileName.lastIndexOf('/');
        if (slash >= 0) {
            fileName = fileName.substring(slash + 1);
        }
        if (fileName.endsWith(".java")) {
            fileName = fileName.substring(0, fileName.length() - 5);
        }
        return fileName;
    }

    private Invariant matchInvariant(String testName, Map<String, Invariant> classToInvariant) {
        for (Map.Entry<String, Invariant> entry : classToInvariant.entrySet()) {
            if (testName != null && testName.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private record RunExecutionInput(Workspace workspace, TestRun.RunType runType) {
    }
}

package com.spectest.web.reporting;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.execution.TestRunService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.InvariantRepository;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.RequirementRepository;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.SpecTestException;
import java.time.Instant;
import java.util.List;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CR-001: Generates structured JSON exports for test runs, traceability, and outcomes.
 */
@Service
public class JsonReportService {

    private final TestRunService testRunService;
    private final RequirementRepository requirementRepository;
    private final InvariantRepository invariantRepository;
    private final ObjectMapper objectMapper;

    public JsonReportService(
            TestRunService testRunService,
            RequirementRepository requirementRepository,
            InvariantRepository invariantRepository,
            ObjectMapper objectMapper) {
        this.testRunService = testRunService;
        this.requirementRepository = requirementRepository;
        this.invariantRepository = invariantRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public String generateJsonReport(Long runId, Long userId, boolean isAdmin) {
        TestRun run = testRunService.getRun(runId, userId, isAdmin);
        Workspace workspace = run.getWorkspace();
        Hibernate.initialize(workspace);
        List<Requirement> requirements = requirementRepository.findByWorkspaceIdOrderByExternalKeyAsc(workspace.getId());
        List<Invariant> approvedInvariants = invariantRepository.findByRequirementWorkspaceIdAndStatus(
            workspace.getId(), Invariant.Status.APPROVED);
        approvedInvariants.forEach(inv -> Hibernate.initialize(inv.getRequirement()));
        List<TestResult> results = testRunService.getResults(runId, userId, isAdmin);
        return generateJsonReport(run, requirements, approvedInvariants, results);
    }

    public String generateJsonReport(
            TestRun run,
            List<Requirement> requirements,
            List<Invariant> approvedInvariants,
            List<TestResult> results) {
        Workspace workspace = run.getWorkspace();
        SummaryDto summary = new SummaryDto(
            countOutcome(results, TestResult.Outcome.PASSED),
            countOutcome(results, TestResult.Outcome.FAILED),
            countOutcome(results, TestResult.Outcome.ERROR),
            countOutcome(results, TestResult.Outcome.SKIPPED),
            countOutcome(results, TestResult.Outcome.TIMED_OUT)
        );
        List<RequirementDto> reqDtos = requirements.stream()
            .map(r -> new RequirementDto(r.getId(), r.getExternalKey(), r.getTitle(),
                r.getTargetClass(), r.getTargetMethod()))
            .toList();
        List<InvariantDto> invDtos = approvedInvariants.stream()
            .map(i -> new InvariantDto(i.getId(), i.getRequirement().getExternalKey(),
                i.getPropertyType().name(), i.getConfigJson(), i.getRationale()))
            .toList();
        List<TestResultDto> resDtos = results.stream()
            .map(tr -> new TestResultDto(
                tr.getTestName(),
                tr.getInvariant() == null ? null : tr.getInvariant().getId(),
                tr.getOutcome().name(),
                tr.getDurationMs(),
                tr.getFailureMessage()))
            .toList();

        JsonReportPayload payload = new JsonReportPayload(
            run.getId(),
            workspace.getName(),
            workspace.getSourceHash(),
            run.getRunType().name(),
            run.getSampleCount(),
            run.getStatus().name(),
            run.getStartedAt(),
            run.getCompletedAt(),
            summary,
            reqDtos,
            invDtos,
            resDtos
        );
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new SpecTestException("REPORT_SERIALIZATION_ERROR", "Failed to serialize JSON report.", ex);
        }
    }

    private long countOutcome(List<TestResult> results, TestResult.Outcome outcome) {
        return results.stream().filter(r -> r.getOutcome() == outcome).count();
    }

    public record SummaryDto(long passed, long failed, long error, long skipped, long timedOut) {
    }

    public record RequirementDto(Long id, String externalKey, String title, String targetClass, String targetMethod) {
    }

    public record InvariantDto(Long id, String requirementKey, String propertyType, String configJson, String rationale) {
    }

    public record TestResultDto(String testName, Long invariantId, String outcome, long durationMs, String failureMessage) {
    }

    public record JsonReportPayload(
        Long runId,
        String workspaceName,
        String sourceHash,
        String runType,
        int sampleCount,
        String status,
        Instant startedAt,
        Instant completedAt,
        SummaryDto summary,
        List<RequirementDto> requirements,
        List<InvariantDto> approvedInvariants,
        List<TestResultDto> results
    ) {
        public JsonReportPayload {
            requirements = requirements == null ? List.of() : List.copyOf(requirements);
            approvedInvariants = approvedInvariants == null ? List.of() : List.copyOf(approvedInvariants);
            results = results == null ? List.of() : List.copyOf(results);
        }
    }
}

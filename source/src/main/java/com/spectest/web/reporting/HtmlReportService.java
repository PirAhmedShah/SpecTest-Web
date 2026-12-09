package com.spectest.web.reporting;

import com.spectest.web.execution.TestRunService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.InvariantRepository;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.RequirementRepository;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

/**
 * Generates self-contained, HTML-escaped HTML5 traceability and test-run reports.
 */
@Service
public class HtmlReportService {

    private static final DateTimeFormatter TS_FMT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

    private final TestRunService testRunService;
    private final RequirementRepository requirementRepository;
    private final InvariantRepository invariantRepository;

    public HtmlReportService(
            TestRunService testRunService,
            RequirementRepository requirementRepository,
            InvariantRepository invariantRepository) {
        this.testRunService = testRunService;
        this.requirementRepository = requirementRepository;
        this.invariantRepository = invariantRepository;
    }

    @Transactional(readOnly = true)
    public String generateHtmlReport(Long runId, Long userId, boolean isAdmin) {
        TestRun run = testRunService.getRun(runId, userId, isAdmin);
        Workspace workspace = run.getWorkspace();
        Hibernate.initialize(workspace);
        List<Requirement> requirements = requirementRepository.findByWorkspaceIdOrderByExternalKeyAsc(workspace.getId());
        List<Invariant> approvedInvariants = invariantRepository.findByRequirementWorkspaceIdAndStatus(
            workspace.getId(), Invariant.Status.APPROVED);
        approvedInvariants.forEach(inv -> Hibernate.initialize(inv.getRequirement()));
        List<TestResult> results = testRunService.getResults(runId, userId, isAdmin);
        return generateHtmlReport(run, requirements, approvedInvariants, results);
    }

    public String generateHtmlReport(
            TestRun run,
            List<Requirement> requirements,
            List<Invariant> approvedInvariants,
            List<TestResult> results) {
        Workspace workspace = run.getWorkspace();
        long passed = countOutcome(results, TestResult.Outcome.PASSED);
        long failed = countOutcome(results, TestResult.Outcome.FAILED);
        long errored = countOutcome(results, TestResult.Outcome.ERROR);
        long skipped = countOutcome(results, TestResult.Outcome.SKIPPED);
        long timedOut = countOutcome(results, TestResult.Outcome.TIMED_OUT);

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n")
            .append("<meta charset=\"UTF-8\"/>\n")
            .append("<title>SpecTest Web Report - Run #").append(run.getId()).append("</title>\n")
            .append("<style>\n")
            .append("body{font-family:system-ui,-apple-system,sans-serif;margin:2rem;color:#1f2937;background:#f8fafc;}\n")
            .append("h1,h2{color:#0f172a;} .card{background:#fff;border:1px solid #e2e8f0;border-radius:8px;"
                + "padding:1rem 1.25rem;margin-bottom:1.25rem;}\n")
            .append("table{width:100%;border-collapse:collapse;margin-top:.5rem;background:#fff;}\n")
            .append("th,td{border:1px solid #cbd5e1;padding:.5rem .65rem;text-align:left;font-size:.9rem;}\n")
            .append("th{background:#f1f5f9;} code{background:#f1f5f9;padding:.1rem .3rem;border-radius:4px;}\n")
            .append(".badge{display:inline-block;padding:.15rem .45rem;border-radius:4px;font-weight:600;font-size:.8rem;}\n")
            .append(".PASSED{background:#dcfce7;color:#166534;} .FAILED,.ERROR,.TIMED_OUT{background:#fee2e2;color:#991b1b;}\n")
            .append(".SKIPPED{background:#fef9c3;color:#854d0e;}\n")
            .append("</style>\n</head>\n<body>\n");

        html.append("<h1>SpecTest Web — Verification Report</h1>\n")
            .append("<div class=\"card\">\n")
            .append("<p><strong>Workspace:</strong> ").append(esc(workspace.getName())).append("</p>\n")
            .append("<p><strong>SHA-256 Source Hash:</strong> <code>").append(esc(workspace.getSourceHash())).append("</code></p>\n")
            .append("<p><strong>Run ID:</strong> ").append(run.getId())
            .append(" | <strong>Type:</strong> ").append(esc(run.getRunType().name()))
            .append(" | <strong>Sample Count:</strong> ").append(run.getSampleCount())
            .append(" | <strong>Status:</strong> ").append(esc(run.getStatus().name())).append("</p>\n")
            .append("<p><strong>Started:</strong> ").append(esc(TS_FMT.format(run.getStartedAt())))
            .append(" | <strong>Completed:</strong> ")
            .append(run.getCompletedAt() == null ? "In Progress" : esc(TS_FMT.format(run.getCompletedAt())))
            .append("</p>\n")
            .append("<p><strong>Summary:</strong> Passed=").append(passed)
            .append(", Failed=").append(failed)
            .append(", Error=").append(errored)
            .append(", Skipped=").append(skipped)
            .append(", Timed Out=").append(timedOut).append("</p>\n")
            .append("</div>\n");

        html.append("<div class=\"card\">\n<h2>Requirements (").append(requirements.size()).append(")</h2>\n")
            .append("<table><thead><tr><th>Key</th><th>Title</th><th>Target Class</th><th>Target Method</th></tr></thead><tbody>\n");
        for (Requirement req : requirements) {
            html.append("<tr><td>").append(esc(req.getExternalKey())).append("</td><td>")
                .append(esc(req.getTitle())).append("</td><td><code>")
                .append(esc(req.getTargetClass())).append("</code></td><td><code>")
                .append(esc(req.getTargetMethod())).append("</code></td></tr>\n");
        }
        if (requirements.isEmpty()) {
            html.append("<tr><td colspan=\"4\">No requirements defined.</td></tr>\n");
        }
        html.append("</tbody></table>\n</div>\n");

        html.append("<div class=\"card\">\n<h2>Approved Invariants (").append(approvedInvariants.size()).append(")</h2>\n")
            .append("<table><thead><tr><th>ID</th><th>Requirement</th><th>Template</th>"
                + "<th>Config</th><th>Rationale</th></tr></thead><tbody>\n");
        for (Invariant inv : approvedInvariants) {
            html.append("<tr><td>#").append(inv.getId()).append("</td><td>")
                .append(esc(inv.getRequirement().getExternalKey())).append("</td><td>")
                .append(esc(inv.getPropertyType().name())).append("</td><td><code>")
                .append(esc(inv.getConfigJson())).append("</code></td><td>")
                .append(esc(inv.getRationale())).append("</td></tr>\n");
        }
        if (approvedInvariants.isEmpty()) {
            html.append("<tr><td colspan=\"5\">No approved automated invariants.</td></tr>\n");
        }
        html.append("</tbody></table>\n</div>\n");

        html.append("<div class=\"card\">\n<h2>Test Outcomes (").append(results.size()).append(")</h2>\n")
            .append("<table><thead><tr><th>Test Name</th><th>Invariant</th><th>Outcome</th>"
                + "<th>Duration (ms)</th><th>Details</th></tr></thead><tbody>\n");
        for (TestResult res : results) {
            String invLabel = res.getInvariant() == null ? "-" : "#" + res.getInvariant().getId();
            String outcomeName = res.getOutcome().name();
            html.append("<tr><td><code>").append(esc(res.getTestName())).append("</code></td><td>")
                .append(esc(invLabel)).append("</td><td><span class=\"badge ").append(esc(outcomeName)).append("\">")
                .append(esc(outcomeName)).append("</span></td><td>")
                .append(res.getDurationMs()).append("</td><td>")
                .append(res.getFailureMessage() == null ? "" : esc(res.getFailureMessage()))
                .append("</td></tr>\n");
        }
        if (results.isEmpty()) {
            html.append("<tr><td colspan=\"5\">No test results recorded for this run.</td></tr>\n");
        }
        html.append("</tbody></table>\n</div>\n</body>\n</html>\n");
        return html.toString();
    }

    private long countOutcome(List<TestResult> results, TestResult.Outcome outcome) {
        return results.stream().filter(r -> r.getOutcome() == outcome).count();
    }

    private String esc(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }
}

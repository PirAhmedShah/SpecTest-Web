package com.spectest.web.reporting;

import com.spectest.web.execution.TestRunService;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import java.util.List;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CR-001: Generates RFC 4180 compliant CSV exports for test run results.
 */
@Service
public class CsvReportService {

    private static final String HEADER =
        "run_id,workspace_name,source_hash,run_type,sample_count,test_name,invariant_id,outcome,duration_ms,failure_message";

    private final TestRunService testRunService;

    public CsvReportService(TestRunService testRunService) {
        this.testRunService = testRunService;
    }

    @Transactional(readOnly = true)
    public String generateCsvReport(Long runId, Long userId, boolean isAdmin) {
        TestRun run = testRunService.getRun(runId, userId, isAdmin);
        Hibernate.initialize(run.getWorkspace());
        List<TestResult> results = testRunService.getResults(runId, userId, isAdmin);
        return generateCsvReport(run, results);
    }

    public String generateCsvReport(TestRun run, List<TestResult> results) {
        Workspace workspace = run.getWorkspace();
        StringBuilder csv = new StringBuilder();
        csv.append(HEADER).append("\r\n");

        for (TestResult result : results) {
            String invId = result.getInvariant() == null ? "" : String.valueOf(result.getInvariant().getId());
            csv.append(run.getId()).append(',')
                .append(escapeCsv(workspace.getName())).append(',')
                .append(escapeCsv(workspace.getSourceHash())).append(',')
                .append(escapeCsv(run.getRunType().name())).append(',')
                .append(run.getSampleCount()).append(',')
                .append(escapeCsv(result.getTestName())).append(',')
                .append(escapeCsv(invId)).append(',')
                .append(escapeCsv(result.getOutcome().name())).append(',')
                .append(result.getDurationMs()).append(',')
                .append(escapeCsv(result.getFailureMessage()))
                .append("\r\n");
        }
        return csv.toString();
    }

    String escapeCsv(String raw) {
        if (raw == null) {
            return "";
        }
        boolean needsQuotes = raw.indexOf(',') >= 0
            || raw.indexOf('"') >= 0
            || raw.indexOf('\n') >= 0
            || raw.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return raw;
        }
        return '"' + raw.replace("\"", "\"\"") + '"';
    }
}

package com.spectest.web.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvReportServiceTest {

    @Test
    void generatesRfc4180CsvWithProperQuoteCommaNewlineEscaping() {
        CsvReportService service = new CsvReportService(null);

        Workspace ws = new Workspace();
        ws.setName("Calc, \"Pro\"");
        ws.setSourceHash("sha256abc");

        TestRun run = new TestRun() {
            @Override
            public Long getId() {
                return 9L;
            }
        };
        run.setWorkspace(ws);
        run.setRunType(TestRun.RunType.GENERATED);
        run.setSampleCount(100);

        Invariant inv = new Invariant() {
            @Override
            public Long getId() {
                return 5L;
            }
        };

        TestResult r1 = new TestResult();
        r1.setInvariant(inv);
        r1.setTestName("com.spectest.generated.CalcTest#prop");
        r1.setOutcome(TestResult.Outcome.FAILED);
        r1.setDurationMs(35L);
        r1.setFailureMessage("Line 1\nLine \"2\", detail");

        String csv = service.generateCsvReport(run, List.of(r1));
        String[] lines = csv.split("\r\n", 2);
        assertEquals(
            "run_id,workspace_name,source_hash,run_type,sample_count,test_name,invariant_id,outcome,duration_ms,failure_message",
            lines[0]);
        assertTrue(csv.contains("\"Calc, \"\"Pro\"\"\""));
        assertTrue(csv.contains("\"Line 1\nLine \"\"2\"\", detail\""));
        assertTrue(csv.contains(",5,FAILED,35,"));
    }
}

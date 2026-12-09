package com.spectest.web.reporting;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class HtmlReportServiceTest {

    @Test
    void generatesEscapedSelfContainedHtml5Report() {
        HtmlReportService service = new HtmlReportService(null, null, null);

        Workspace ws = new Workspace();
        ws.setName("Demo <script>alert(1)</script>");
        ws.setSourceHash("abc123def456");

        TestRun run = new TestRun() {
            @Override
            public Long getId() {
                return 7L;
            }
        };
        run.setWorkspace(ws);
        run.setRunType(TestRun.RunType.GENERATED);
        run.setSampleCount(100);
        run.setStatus(TestRun.Status.COMPLETED);
        run.setCompletedAt(Instant.now());

        Requirement req = new Requirement();
        req.setExternalKey("REQ-001");
        req.setTitle("Non-negative");
        req.setTargetClass("com.demo.Calc");
        req.setTargetMethod("add(int, int)");

        Invariant inv = new Invariant() {
            @Override
            public Long getId() {
                return 11L;
            }
        };
        inv.setRequirement(req);
        inv.setPropertyType(Invariant.PropertyType.NUMERIC_RANGE);
        inv.setConfigJson("{\"min\":0,\"max\":100}");
        inv.setRationale("Bounded output");

        TestResult result = new TestResult();
        result.setInvariant(inv);
        result.setTestName("com.spectest.generated.REQ001Inv11PropertyTest#propertyHolds");
        result.setOutcome(TestResult.Outcome.FAILED);
        result.setDurationMs(42L);
        result.setFailureMessage("Falsified with <counterexample>");

        String html = service.generateHtmlReport(run, List.of(req), List.of(inv), List.of(result));
        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertTrue(html.contains("abc123def456"));
        assertTrue(html.contains("REQ-001"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(html.contains("&lt;counterexample&gt;"));
        assertFalse(html.contains("<script>alert(1)</script>"));
    }
}

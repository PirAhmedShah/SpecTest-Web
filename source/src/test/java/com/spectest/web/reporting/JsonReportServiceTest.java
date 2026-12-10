package com.spectest.web.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonReportServiceTest {

    @Test
    void generatesStructuredJsonReportWithSummaryAndTraceability() throws Exception {
        ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        JsonReportService service = new JsonReportService(null, null, null, mapper);

        Workspace ws = new Workspace();
        ws.setName("JSON Test WS");
        ws.setSourceHash("deadbeef");

        TestRun run = new TestRun() {
            @Override
            public Long getId() {
                return 12L;
            }
        };
        run.setWorkspace(ws);
        run.setRunType(TestRun.RunType.GENERATED);
        run.setSampleCount(150);
        run.setStatus(TestRun.Status.COMPLETED);
        run.setCompletedAt(Instant.now());

        Requirement req = new Requirement() {
            @Override
            public Long getId() {
                return 21L;
            }
        };
        req.setExternalKey("REQ-001");
        req.setTitle("Non-negative");
        req.setTargetClass("com.demo.Calc");
        req.setTargetMethod("add(int, int)");

        Invariant inv = new Invariant() {
            @Override
            public Long getId() {
                return 31L;
            }
        };
        inv.setRequirement(req);
        inv.setPropertyType(Invariant.PropertyType.NUMERIC_RANGE);
        inv.setConfigJson("{\"min\":0,\"max\":100}");
        inv.setRationale("Bounded");

        TestResult res = new TestResult();
        res.setInvariant(inv);
        res.setTestName("CalcTest#prop");
        res.setOutcome(TestResult.Outcome.PASSED);
        res.setDurationMs(18L);

        String json = service.generateJsonReport(run, List.of(req), List.of(inv), List.of(res));
        JsonNode root = mapper.readTree(json);
        assertEquals(12L, root.get("runId").asLong());
        assertEquals("JSON Test WS", root.get("workspaceName").asText());
        assertEquals("deadbeef", root.get("sourceHash").asText());
        assertEquals(1L, root.get("summary").get("passed").asLong());
        assertEquals("REQ-001", root.get("requirements").get(0).get("externalKey").asText());
        assertEquals(31L, root.get("approvedInvariants").get(0).get("id").asLong());
        assertEquals("PASSED", root.get("results").get(0).get("outcome").asText());
    }
}

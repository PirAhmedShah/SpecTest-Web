package com.spectest.web.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.service.InvariantService;
import com.spectest.web.service.LlmIntegrationException;
import com.spectest.web.service.RequirementService;
import com.spectest.web.service.ValidationException;
import com.spectest.web.service.WorkspaceService;
import java.net.http.HttpTimeoutException;
import java.util.List;
import org.junit.jupiter.api.Test;

class OpenAiCompatibleLlmAdapterTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Requirement sampleRequirement() {
        Requirement req = new Requirement();
        req.setExternalKey("REQ-001");
        req.setTitle("Positive discount");
        req.setStatement("Discount must be non-negative.");
        req.setTargetClass("com.demo.Calculator");
        req.setTargetMethod("calculateDiscount(int, int)");
        return req;
    }

    @Test
    void rejectsUnconfiguredApiKeyAndNonHttpsEndpoint() {
        LlmHttpTransport transport = mock(LlmHttpTransport.class);
        OpenAiCompatibleLlmAdapter unconfigured = new OpenAiCompatibleLlmAdapter(
            "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "", 45, 2, transport, objectMapper);
        assertFalse(unconfigured.isConfigured());
        ConsentPreview preview = unconfigured.buildConsentPreview(sampleRequirement(), "calculateDiscount(int, int)");
        assertThrows(LlmIntegrationException.class, () -> unconfigured.proposeInvariants(preview));

        OpenAiCompatibleLlmAdapter insecure = new OpenAiCompatibleLlmAdapter(
            "http://api.openai.com/v1/chat/completions", "gpt-4o-mini", "sk-secret", 45, 2, transport, objectMapper);
        assertTrue(insecure.isConfigured());
        assertThrows(LlmIntegrationException.class, () -> insecure.proposeInvariants(preview));
    }

    @Test
    void retriesTwiceOnTimeoutAndMapsUnsupportedTemplateToManualOnly() throws Exception {
        LlmHttpTransport transport = mock(LlmHttpTransport.class);
        String llmJson = """
            {
              "choices": [{
                "message": {
                  "content": "{\\"proposals\\":[{\\"propertyType\\":\\"NUMERIC_RANGE\\",\\"config\\":{\\"min\\":0,\\"max\\":100},\\"rationale\\":\\"Bounded output\\"},{\\"propertyType\\":\\"CUSTOM_TEMPORAL\\",\\"config\\":{},\\"rationale\\":\\"Requires manual check\\"}]}"
                }
              }]
            }
            """;
        when(transport.postJson(any(), any(), any(), any()))
            .thenThrow(new HttpTimeoutException("timeout 1"))
            .thenThrow(new HttpTimeoutException("timeout 2"))
            .thenReturn(llmJson);

        OpenAiCompatibleLlmAdapter adapter = new OpenAiCompatibleLlmAdapter(
            "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "sk-top-secret-key", 45, 2,
            transport, objectMapper);
        ConsentPreview preview = adapter.buildConsentPreview(sampleRequirement(), "calculateDiscount(int, int)");
        List<LlmProposal> proposals = adapter.proposeInvariants(preview);

        verify(transport, times(3)).postJson(any(), any(), any(), any());
        assertEquals(2, proposals.size());
        assertEquals(Invariant.PropertyType.NUMERIC_RANGE, proposals.get(0).mappedPropertyType());
        assertFalse(proposals.get(0).manualOnly());
        assertEquals(Invariant.PropertyType.MANUAL_ONLY, proposals.get(1).mappedPropertyType());
        assertTrue(proposals.get(1).manualOnly());
    }

    @Test
    void redactsSecretsOnExhaustedRetriesAndRejectsMalformedSchema() throws Exception {
        LlmHttpTransport transport = mock(LlmHttpTransport.class);
        when(transport.postJson(any(), any(), any(), any()))
            .thenThrow(new HttpTimeoutException("Failed with Bearer sk-top-secret-key"));

        OpenAiCompatibleLlmAdapter adapter = new OpenAiCompatibleLlmAdapter(
            "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "sk-top-secret-key", 45, 2,
            transport, objectMapper);
        ConsentPreview preview = adapter.buildConsentPreview(sampleRequirement(), "calculateDiscount(int, int)");

        LlmIntegrationException ex = assertThrows(LlmIntegrationException.class,
            () -> adapter.proposeInvariants(preview));
        verify(transport, times(3)).postJson(any(), any(), any(), any());
        assertFalse(ex.getMessage().contains("sk-top-secret-key"));

        LlmHttpTransport badSchemaTransport = mock(LlmHttpTransport.class);
        when(badSchemaTransport.postJson(any(), any(), any(), any()))
            .thenReturn("{\"choices\":[{\"message\":{\"content\":\"{\\\"unexpected\\\":[]}\"}}]}");
        OpenAiCompatibleLlmAdapter badAdapter = new OpenAiCompatibleLlmAdapter(
            "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "sk-secret", 45, 0,
            badSchemaTransport, objectMapper);
        assertThrows(LlmIntegrationException.class, () -> badAdapter.proposeInvariants(preview));
    }

    @Test
    void orchestratorRequiresConsentAndFallsBackToManualOnLlmFailure() {
        LlmClient failingClient = mock(LlmClient.class);
        RequirementService reqService = mock(RequirementService.class);
        WorkspaceService wsService = mock(WorkspaceService.class);
        InvariantService invService = mock(InvariantService.class);

        Requirement req = sampleRequirement();
        com.spectest.web.persistence.Workspace ws = new com.spectest.web.persistence.Workspace();
        req.setWorkspace(ws);
        when(reqService.getRequirement(1L, 2L, false)).thenReturn(req);
        when(failingClient.buildConsentPreview(any(), any())).thenReturn(
            new ConsentPreview("REQ-001", "T", "S", "C", "M", "{}"));
        when(failingClient.proposeInvariants(any())).thenThrow(
            new LlmIntegrationException("LLM API key is not configured; using manual mode."));

        LlmProposalOrchestrator orchestrator = new LlmProposalOrchestrator(
            failingClient, reqService, wsService, invService);

        assertThrows(ValidationException.class,
            () -> orchestrator.proposeAndSave(1L, "M", false, 2L, false));

        LlmProposalOutcome outcome = orchestrator.proposeAndSave(1L, "M", true, 2L, false);
        assertFalse(outcome.usedLlm());
        assertTrue(outcome.fallbackToManual());
        assertTrue(outcome.createdInvariants().isEmpty());
    }
}

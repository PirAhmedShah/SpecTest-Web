package com.spectest.web.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.service.LlmIntegrationException;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * OpenAI-compatible HTTPS LLM adapter with bounded retries, strict JSON schema validation,
 * and automatic secret redaction.
 */
@Service
public class OpenAiCompatibleLlmAdapter implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleLlmAdapter.class);

    private static final String SYSTEM_PROMPT = """
        You are a specification-guided Java property-based testing assistant.
        Return strictly a JSON object with a "proposals" array.
        Each item in "proposals" must contain:
        - "propertyType": one of NON_NULL_RETURN, NUMERIC_RANGE, EXCEPTION_ON_INVALID_INPUT, or MANUAL_ONLY
        - "config": a JSON object matching the property template parameters
        - "rationale": a concise non-empty justification linked to the requirement
        """;

    private final String endpoint;
    private final String model;
    private final String apiKey;
    private final int timeoutSeconds;
    private final int maxRetries;
    private final LlmHttpTransport transport;
    private final ObjectMapper objectMapper;

    public OpenAiCompatibleLlmAdapter(
            @Value("${spectest.llm.endpoint:https://api.openai.com/v1/chat/completions}") String endpoint,
            @Value("${spectest.llm.model:gpt-4o-mini}") String model,
            @Value("${spectest.llm.api-key:}") String apiKey,
            @Value("${spectest.llm.timeout-seconds:45}") int timeoutSeconds,
            @Value("${spectest.llm.max-retries:2}") int maxRetries,
            LlmHttpTransport transport,
            ObjectMapper objectMapper) {
        this.endpoint = endpoint == null ? "" : endpoint.trim();
        this.model = model == null ? "gpt-4o-mini" : model.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.timeoutSeconds = Math.max(1, timeoutSeconds);
        this.maxRetries = Math.max(0, maxRetries);
        this.transport = transport;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    @Override
    public ConsentPreview buildConsentPreview(Requirement requirement, String methodSignature) {
        String sig = (methodSignature == null || methodSignature.isBlank())
            ? requirement.getTargetMethod()
            : methodSignature.trim();
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("externalKey", requirement.getExternalKey());
        payload.put("title", requirement.getTitle());
        payload.put("statement", requirement.getStatement());
        payload.put("targetClass", requirement.getTargetClass());
        payload.put("methodSignature", sig);
        try {
            String serialized = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
            return new ConsentPreview(
                requirement.getExternalKey(),
                requirement.getTitle(),
                requirement.getStatement(),
                requirement.getTargetClass(),
                sig,
                serialized
            );
        } catch (JsonProcessingException ex) {
            throw new LlmIntegrationException("Failed to serialize requirement preview for LLM.", ex);
        }
    }

    @Override
    public List<LlmProposal> proposeInvariants(ConsentPreview preview) {
        if (!isConfigured()) {
            throw new LlmIntegrationException("LLM API key is not configured; using manual mode.");
        }
        URI uri = parseHttpsEndpoint(endpoint);
        String requestBody = buildRequestBody(preview);

        int totalAttempts = 1 + maxRetries;
        Exception lastFailure = null;
        for (int attempt = 1; attempt <= totalAttempts; attempt++) {
            try {
                log.info("Invoking LLM endpoint={} model={} attempt={}/{}", uri.getHost(), model, attempt, totalAttempts);
                String rawResponse = transport.postJson(uri, apiKey, requestBody, Duration.ofSeconds(timeoutSeconds));
                return parseAndValidateResponse(rawResponse);
            } catch (IOException ex) {
                lastFailure = ex;
                log.warn("LLM request failed on attempt {}/{}: {}", attempt, totalAttempts, redactSecrets(ex.getMessage()));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new LlmIntegrationException("LLM request interrupted; using manual mode.", ex);
            }
        }
        String reason = lastFailure == null ? "unknown error" : redactSecrets(lastFailure.getMessage());
        throw new LlmIntegrationException("LLM proposal request failed after " + totalAttempts + " attempts: " + reason);
    }

    private URI parseHttpsEndpoint(String rawEndpoint) {
        if (rawEndpoint == null || rawEndpoint.isBlank()) {
            throw new LlmIntegrationException("LLM endpoint is not configured.");
        }
        URI uri;
        try {
            uri = URI.create(rawEndpoint);
        } catch (IllegalArgumentException ex) {
            throw new LlmIntegrationException("Invalid LLM endpoint URL.");
        }
        if (uri.getScheme() == null || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new LlmIntegrationException("LLM endpoint must use HTTPS.");
        }
        return uri;
    }

    private String buildRequestBody(ConsentPreview preview) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", model);
        root.put("temperature", 0.2);
        ObjectNode responseFormat = root.putObject("response_format");
        responseFormat.put("type", "json_object");

        ArrayNode messages = root.putArray("messages");
        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", SYSTEM_PROMPT);

        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", "Requirement & Target Method:\n" + preview.serializedPayload());

        try {
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException ex) {
            throw new LlmIntegrationException("Failed to build LLM request payload.", ex);
        }
    }

    private List<LlmProposal> parseAndValidateResponse(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new LlmIntegrationException("LLM returned an empty response.");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(rawResponse);
        } catch (JsonProcessingException ex) {
            throw new LlmIntegrationException("LLM returned invalid JSON.", ex);
        }

        JsonNode proposalContainer = root;
        if (root.has("choices")) {
            JsonNode choices = root.get("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new LlmIntegrationException("LLM response contained no choices.");
            }
            JsonNode contentNode = choices.get(0).path("message").path("content");
            if (!contentNode.isTextual() || contentNode.asText().isBlank()) {
                throw new LlmIntegrationException("LLM response choice did not contain message content.");
            }
            String content = stripCodeFences(contentNode.asText());
            try {
                proposalContainer = objectMapper.readTree(content);
            } catch (JsonProcessingException ex) {
                throw new LlmIntegrationException("LLM message content was not valid JSON.", ex);
            }
        }

        JsonNode proposalsNode = proposalContainer.get("proposals");
        if (proposalsNode == null || !proposalsNode.isArray() || proposalsNode.isEmpty()) {
            throw new LlmIntegrationException("LLM response JSON is missing a non-empty 'proposals' array.");
        }

        List<LlmProposal> proposals = new ArrayList<>();
        for (JsonNode item : proposalsNode) {
            if (!item.isObject()) {
                throw new LlmIntegrationException("LLM proposal entry must be a JSON object.");
            }
            JsonNode typeNode = item.get("propertyType");
            JsonNode configNode = item.get("config");
            JsonNode rationaleNode = item.get("rationale");

            if (typeNode == null || !typeNode.isTextual() || typeNode.asText().isBlank()) {
                throw new LlmIntegrationException("LLM proposal is missing non-blank 'propertyType'.");
            }
            if (configNode == null || !configNode.isObject()) {
                throw new LlmIntegrationException("LLM proposal is missing JSON object 'config'.");
            }
            if (rationaleNode == null || !rationaleNode.isTextual() || rationaleNode.asText().isBlank()) {
                throw new LlmIntegrationException("LLM proposal is missing non-blank 'rationale'.");
            }

            String rawType = typeNode.asText().trim();
            Invariant.PropertyType mappedType = mapPropertyType(rawType);
            boolean manualOnly = mappedType == Invariant.PropertyType.MANUAL_ONLY;
            try {
                String configJson = objectMapper.writeValueAsString(configNode);
                proposals.add(new LlmProposal(
                    rawType,
                    mappedType,
                    configJson,
                    rationaleNode.asText().trim(),
                    manualOnly
                ));
            } catch (JsonProcessingException ex) {
                throw new LlmIntegrationException("Failed to serialize LLM proposal config.", ex);
            }
        }
        return proposals;
    }

    private Invariant.PropertyType mapPropertyType(String rawType) {
        return switch (rawType.toUpperCase()) {
            case "NON_NULL_RETURN" -> Invariant.PropertyType.NON_NULL_RETURN;
            case "NUMERIC_RANGE" -> Invariant.PropertyType.NUMERIC_RANGE;
            case "EXCEPTION_ON_INVALID_INPUT" -> Invariant.PropertyType.EXCEPTION_ON_INVALID_INPUT;
            default -> Invariant.PropertyType.MANUAL_ONLY;
        };
    }

    private String stripCodeFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private String redactSecrets(String input) {
        if (input == null || input.isBlank()) {
            return "connection error";
        }
        String sanitized = input;
        if (!apiKey.isBlank()) {
            sanitized = sanitized.replace(apiKey, "[REDACTED]");
        }
        return sanitized.replaceAll("(?i)Bearer\\s+[A-Za-z0-9._-]+", "Bearer [REDACTED]");
    }
}

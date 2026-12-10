# Personal Software Process (PSP) Review Checklist — Muhammed Maaz (24P-3032)

**Module Focus**: Optional HTTPS LLM Adapter, Deterministic jqwik Property Templates & Docker Sandbox Execution  
**Release Scope**: `v0.2-beta` through `v1.1`

| # | Checklist Item | Status | Evidence / Notes |
|---|---|---|---|
| 1 | `OpenAiCompatibleLlmAdapter` enforces `https://` endpoint, 45s timeout, 2 retries, and strict JSON schema. | Pass | Verified in `OpenAiCompatibleLlmAdapterTest`. |
| 2 | `SPECTEST_LLM_API_KEY` is redacted from logs, exceptions, HTML UI, and exported reports. | Pass | Verified in `OpenAiCompatibleLlmAdapterTest` and `AdminControllerTest`. |
| 3 | Explicit user consent (`consentConfirmed=true`) is enforced before any outbound LLM call. | Pass | Verified in `LlmProposalOrchestrator` and `OpenAiCompatibleLlmAdapterTest`. |
| 4 | Only `APPROVED` non-`MANUAL_ONLY` invariants generate jqwik property tests; staged outside `<workspaceRoot>`. | Pass | Verified in `TestGenerationServiceTest`. |
| 5 | `ExceptionOnInvalidInputStrategy` validates `exceptionClass` against safe whitelist and supports `targetParamIndex`/`targetParamName`. | Pass | Verified in `PropertyTemplateStrategyTest`. |
| 6 | Docker CLI uses argument arrays (never `sh -c`) with `--network=none`, `--user 1000:1000`, `--cap-drop=ALL`, `--cpus`, `--memory`. | Pass | Verified in `DockerSandboxFacadeTest`. |
| 7 | `SurefireXmlParser` disables external DTDs / `DOCTYPE` declarations to block XXE injection. | Pass | Verified in `SurefireXmlParserTest`. |

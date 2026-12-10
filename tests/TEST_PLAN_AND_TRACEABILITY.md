# SpecTest Web — Test Plan & SRS Traceability Matrix

## 1. Test Scope & Strategy
- **Unit & Fault-Tolerance Tests**: Test ZIP boundary limits, AST syntax error handling, LLM retry/redaction/fallback, jqwik strategy validation/generation, Docker CLI assembly/timeouts, XXE-hardened XML parsing, and HTML/CSV/JSON report formatting.
- **Characterization Tests**: `LegacyZipExtractorCharacterizationTest` locks down salvaged ZIP extraction before and after Refactor #1.
- **MockMvc Integration Tests (H2 PostgreSQL Mode)**: Verify Flyway migrations (`V1`–`V3`), BCrypt logins, CSRF enforcement, RBAC (`/admin/**`), workspace ownership isolation, and end-to-end workflows with mocked `ProcessExecutor` and `LlmClient`.

## 2. Requirements-to-Test Traceability Matrix

| Req ID | Requirement Summary | Verifying Test Class(es) |
|---|---|---|
| **FR-01** | User Registration & BCrypt Login (`V3` demo seeds) | `UserServiceTest`, `AuthControllerTest` |
| **FR-02** | Role-Based Access Control (`USER` vs `ADMIN`) & Workspace Isolation | `WorkspaceServiceTest`, `AdminControllerTest`, `WorkspaceFlowIntegrationTest`, `TestRunControllerTest` |
| **FR-03** | Safe Maven ZIP Import, SHA-256 Hashing & Zip-Slip/Bomb Guards | `LegacyZipExtractorCharacterizationTest`, `SafeZipImportServiceTest`, `WorkspaceServiceTest` |
| **FR-04** | Java 21 AST Inventory Scan & Syntax Error Reporting | `JavaAstInventoryServiceTest`, `WorkspaceServiceTest` |
| **FR-05** | Requirement CRUD & Non-Reused Sequential `REQ-NNN` Keys | `RequirementServiceTest`, `WorkspaceFlowIntegrationTest` |
| **FR-06** | Optional HTTPS LLM Invariant Proposal + Consent Preview + Manual Fallback | `OpenAiCompatibleLlmAdapterTest`, `WorkspaceFlowIntegrationTest` |
| **FR-07** | Manual Invariant Creation & Human-in-the-Loop Review Lifecycle | `InvariantServiceTest`, `WorkspaceFlowIntegrationTest` |
| **FR-08** | Deterministic jqwik Property Generation (3 Templates + `MANUAL_ONLY` Exclusion) | `PropertyTemplateStrategyTest`, `TestGenerationServiceTest` |
| **FR-09** | Separate Generated Test Staging (Immutable `<workspaceRoot>`) | `TestGenerationServiceTest`, `DockerSandboxFacadeTest` |
| **FR-10** | Ephemeral Docker Sandbox Execution (`BASELINE` vs `GENERATED` Isolation) | `DockerSandboxFacadeTest`, `TestRunServiceTest` |
| **FR-11** | XXE-Safe Surefire XML Parsing & Asynchronous Run Tracking | `SurefireXmlParserTest`, `TestRunServiceTest` |
| **FR-12** | Self-Contained Escaped HTML5 Verification Report Export | `HtmlReportServiceTest`, `WorkspaceFlowIntegrationTest` |
| **FR-13** | CR-001 RFC 4180 CSV & Structured JSON Test Run Exports (`v1.1`) | `CsvReportServiceTest`, `JsonReportServiceTest`, `TestRunControllerTest` |
| **NFR-01** | Zero Host Execution of Untrusted Code (`--network=none`, `--cap-drop=ALL`, arg arrays) | `DockerSandboxFacadeTest` |
| **NFR-02** | Secret Isolation (`SPECTEST_LLM_API_KEY` redacted & never in UI/logs/reports) | `OpenAiCompatibleLlmAdapterTest`, `AdminControllerTest` |
| **NFR-03** | CSRF & Authentication Hardening | `AuthControllerTest`, `AdminControllerTest` |
| **NFR-04** | Safe User-Facing Error Handling (No Stack Traces) & XXE Hardening | `SurefireXmlParserTest`, `WorkspaceFlowIntegrationTest` |
| **NFR-05** | Asynchronous Bounded Execution (`2` concurrent threads, 60s timeout) | `DockerSandboxFacadeTest`, `TestRunServiceTest` |
| **NFR-06** | Code Quality Gates (0 Checkstyle, 0 new SpotBugs, >= 65% JaCoCo coverage) | Verified via `./mvnw clean verify` |

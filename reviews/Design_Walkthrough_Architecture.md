# Architecture Design Walkthrough — SpecTest Web

- **Walkthrough Date**: 2026-12-11
- **Participants**: **Pir Ahmed Shah (24P-3000)**, **Muhammed Maaz (24P-3032)**, **Muhammad Muzammil Ayan (24-3044)**

## 1. Layered Package Architecture
1. **Presentation (`com.spectest.web.presentation`)**: Thin Spring MVC / Thymeleaf controllers (`AuthController`, `DashboardController`, `WorkspaceController`, `RequirementController`, `TestRunController`, `AdminController`) + `GlobalExceptionHandler` (`@ControllerAdvice`).
2. **Application & Domain Services (`com.spectest.web.service`)**: `UserService`, `WorkspaceService`, `RequirementService`, `InvariantService` enforcing RBAC ownership boundaries (`getAccessibleWorkspace` vs `getOwnedOrAdminWorkspace`) and `@Transactional(readOnly = true)` for LAZY-association safety under `open-in-view: false`.
3. **Importer & AST Parser (`com.spectest.web.importer`, `com.spectest.web.parser`)**: `SafeZipImportService` + salvaged `LegacyZipExtractor` (Zip-Slip, entry-count, and zip-bomb protections) and `JavaAstInventoryService` (JavaParser Java 21 eligibility scanning).
4. **AI Adapter (`com.spectest.web.ai`)**: `LlmClient` interface implemented by `OpenAiCompatibleLlmAdapter` using `LlmHttpTransport` seam (`JdkLlmHttpTransport`), coordinated by `LlmProposalOrchestrator` with mandatory consent preview and automatic manual fallback.
5. **Property Generation (`com.spectest.web.generation`)**: Strategy pattern (`PropertyTemplateStrategy`, `AbstractPropertyStrategy`, `NonNullReturnStrategy`, `NumericRangeStrategy`, `ExceptionOnInvalidInputStrategy`) invoked by `TestGenerationService` into a separate staging directory so `<workspaceRoot>` remains immutable.
6. **Sandbox Execution (`com.spectest.web.execution`)**: Facade pattern (`DockerSandboxFacade` + `DockerCommandBuilder` + `ProcessExecutor` + XXE-hardened `SurefireXmlParser`) driven asynchronously via `@Async("sandboxTaskExecutor")` on `SandboxAsyncRunner` and `TestRunService`.
7. **Reporting (`com.spectest.web.reporting`)**: `HtmlReportService` (`v1.0`), `CsvReportService` and `JsonReportService` (`v1.1`, CR-001).

## 2. Walkthrough Conclusions
- All GoF design patterns (Adapter, Strategy, Facade) decouple external dependencies (`JdkLlmHttpTransport`, `ProcessExecutor`, template strategies) for deterministic unit/MockMvc testing without live Docker or OpenAI network calls.
- Security boundaries (host execution prohibition, secret isolation, consent gate, human-in-the-loop invariant approval, CSRF, RBAC) are verified by automated tests.

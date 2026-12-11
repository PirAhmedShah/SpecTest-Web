# SpecTest Web — Source Module (`v1.1`)

Spring Boot 3.4 / Java 21 web application implementing Specification-Guided Property-Based Testing (jqwik) with JavaParser AST scanning, optional HTTPS LLM invariant proposals, isolated Docker sandbox execution, and HTML/CSV/JSON reporting (`CR-001`).

## Quick Build & Verify (Java 21)
```bash
cd source
./mvnw clean verify
```
Runs JUnit 5 + jqwik + MockMvc tests (H2 PostgreSQL compatibility mode), Checkstyle (`checkstyle.xml`), SpotBugs, and JaCoCo coverage (`target/site/jacoco/`).

## Run Locally
```bash
export SPECTEST_DB_URL=jdbc:postgresql://localhost:5432/spectest
export SPECTEST_DB_USER=spectest
export SPECTEST_DB_PASSWORD=spectest_dev_pass
# Optional HTTPS LLM integration (leave empty for offline manual mode):
export SPECTEST_LLM_API_KEY=

cd source
./mvnw spring-boot:run
```
(Requires PostgreSQL 16 running, or use `cd deployment && docker compose up -d --build` for the full HTTPS stack.)

## Packages
- `com.spectest.web.persistence` — 7 JPA entities & repositories (`V1`–`V3` Flyway migrations)
- `com.spectest.web.security` — Spring Security 6 BCrypt(10), CSRF, RBAC
- `com.spectest.web.importer` — `SafeZipImportService` + salvaged `LegacyZipExtractor`
- `com.spectest.web.parser` — `JavaAstInventoryService` (JavaParser Java 21)
- `com.spectest.web.service` — `UserService`, `WorkspaceService`, `RequirementService`, `InvariantService`
- `com.spectest.web.ai` — `OpenAiCompatibleLlmAdapter`, `LlmProposalOrchestrator`
- `com.spectest.web.generation` — `AbstractPropertyStrategy`, 3 jqwik strategies, `TestGenerationService`
- `com.spectest.web.execution` — `DockerSandboxFacade`, `DockerCommandBuilder`, `SurefireXmlParser`, `SandboxAsyncRunner`, `TestRunService`
- `com.spectest.web.reporting` — `HtmlReportService`, `CsvReportService`, `JsonReportService`
- `com.spectest.web.presentation` — Thymeleaf MVC controllers & `@ControllerAdvice` error handler

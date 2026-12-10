# SpecTest Web — Source Module (`v1.1`)

Spring Boot 3.4 / Java 21 web application implementing Specification-Guided Property-Based Testing (jqwik) with JavaParser AST scanning, optional HTTPS LLM invariant proposals, isolated Docker sandbox execution, and HTML/CSV/JSON reporting.

## Quick Build & Verify (Java 21)
```bash
cd /home/ahmd/workspace/scd/source
JAVA_HOME=/usr/lib/jvm/java-1.21.0-openjdk-amd64 ./mvnw clean verify
```

## Run Locally
```bash
JAVA_HOME=/usr/lib/jvm/java-1.21.0-openjdk-amd64 ./mvnw spring-boot:run
```
(Requires PostgreSQL running or configured via `SPECTEST_DB_URL`, `SPECTEST_DB_USER`, `SPECTEST_DB_PASSWORD`.)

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

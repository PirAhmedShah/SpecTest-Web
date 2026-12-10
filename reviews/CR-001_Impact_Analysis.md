# Change Request CR-001 Impact Analysis: CSV & JSON Test Run Exports (`v1.1`)

## 1. Change Summary
- **Change ID**: CR-001
- **Baseline Release**: `v1.0` (Phase 3)
- **Target Release**: `v1.1`
- **Requirement**: Enable users to export test run traceability and per-test outcomes as RFC 4180 CSV (`GET /runs/{runId}/report.csv`) and structured JSON (`GET /runs/{runId}/report.json`) directly from the Run Detail screen (`run-detail.html`).

## 2. Affected Artefacts
| Layer | File | Change Type | Description |
|---|---|---|---|
| Reporting Service | `com.spectest.web.reporting.CsvReportService` | Added | `@Transactional(readOnly = true)` service producing RFC 4180 CSV with strict quote/comma/newline escaping. |
| Reporting Service | `com.spectest.web.reporting.JsonReportService` | Added | `@Transactional(readOnly = true)` service serializing run metadata, summary counts, requirements, approved invariants, and test results via Jackson `ObjectMapper`. |
| Presentation Controller | `com.spectest.web.presentation.TestRunController` | Modified | Added `GET /runs/{runId}/report.csv` and `GET /runs/{runId}/report.json` download endpoints with `Content-Disposition` headers. |
| Thymeleaf Template | `templates/run-detail.html` | Modified | Added `Download CSV` and `Download JSON` buttons alongside `Download HTML Report`. |
| Automated Tests | `CsvReportServiceTest`, `JsonReportServiceTest`, `TestRunControllerTest` | Added | Unit & MockMvc integration tests covering RFC 4180 escaping, JSON schema structure, HTTP headers, auth, and workspace ownership isolation. |

## 3. Risk & Security Assessment
- **Authorization / Data Leakage**: Low risk. Both `CsvReportService` and `JsonReportService` delegate run and result loading through `TestRunService.getRun` and `TestRunService.getResults`, which enforce `WorkspaceService.getAccessibleWorkspace`. Non-owners of private workspaces receive HTTP `403`.
- **Lazy Initialization (`open-in-view: false`)**: Mitigated by `@Transactional(readOnly = true)` and `Hibernate.initialize(...)` inside both report services.
- **CSV / JSON Injection & Encoding**: RFC 4180 quoting handles embedded commas, quotes, and newlines; UTF-8 charset is enforced on `Content-Type` headers; Jackson handles JSON string escaping. No secrets (`SPECTEST_LLM_API_KEY`) are referenced or serialized.
- **Database Schema Impact**: None (read-only over existing `workspace`, `requirement`, `invariant`, `test_run`, and `test_result` tables; no Flyway migration required).

## 4. Regression Scope & Verification
- Existing HTML report generation (`HtmlReportServiceTest`) and end-to-end workspace flow (`WorkspaceFlowIntegrationTest`) remain unaffected.
- Verified with `CsvReportServiceTest`, `JsonReportServiceTest`, `TestRunControllerTest`, Checkstyle, and full `./mvnw clean verify` gate.

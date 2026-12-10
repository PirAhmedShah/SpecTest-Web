# Personal Software Process (PSP) Review Checklist — Muhammad Muzammil Ayan (24-3044)

**Module Focus**: Thymeleaf UI (7 Pages), HTML/CSV/JSON Report Exporters, Deployment & CR-001  
**Release Scope**: `v1.0` through `v1.1`

| # | Checklist Item | Status | Evidence / Notes |
|---|---|---|---|
| 1 | All 7 functional UI screens render cleanly with Bootstrap 5 + local `app.css` fallback. | Pass | Verified in `AuthControllerTest`, `AdminControllerTest`, `WorkspaceFlowIntegrationTest`, `TestRunControllerTest`. |
| 2 | CSRF tokens present on all POST forms; unauthenticated or tokenless POSTs rejected (`403`). | Pass | Verified in `AuthControllerTest`. |
| 3 | `GlobalExceptionHandler` displays user-friendly error messages with zero raw stack traces. | Pass | Configured `server.error.include-stacktrace: never` and `@ControllerAdvice`. |
| 4 | `HtmlReportService` escapes all dynamic workspace/result text via `HtmlUtils.htmlEscape`. | Pass | XSS payload test passes in `HtmlReportServiceTest`. |
| 5 | `CsvReportService` conforms to RFC 4180 (quotes, commas, CR/LF escaping) and `JsonReportService` emits structured schema. | Pass | Verified in `CsvReportServiceTest`, `JsonReportServiceTest`, `TestRunControllerTest`. |
| 6 | `deployment/backup.sh` and `deployment/restore.sh` pass `bash -n` and verify SHA-256 checksums. | Pass | Verified via `bash -n`. |
| 7 | `CR-001_Impact_Analysis.md` documents scope, risk, and regression verification for `v1.1`. | Pass | Recorded in `reviews/CR-001_Impact_Analysis.md`. |

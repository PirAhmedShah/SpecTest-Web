# Formal Code Inspection 02 — Security, Thymeleaf UI, Reporting & Deployment

- **Inspection Date**: 2026-12-10
- **Baseline / Tag**: `v1.0` (`7e2f6eb`) & `v1.1` (`e326f88`)
- **Inspection Team**:
  - Moderator / Reader: **Muhammad Muzammil Ayan (24-3044)**
  - Author / Inspector: **Pir Ahmed Shah (24P-3000)**
  - Scribe / Inspector: **Muhammed Maaz (24P-3032)**
- **Inspected Artefacts**: `SecurityConfig`, `V3__fix_demo_passwords.sql`, `GlobalExceptionHandler`, `AuthController`, `DashboardController`, `WorkspaceController`, `RequirementController`, `TestRunController`, `AdminController`, `HtmlReportService`, `CsvReportService`, `JsonReportService`, `deployment/*`.

## Findings & Resolutions
| ID | Severity | Location | Finding | Resolution |
|---|---|---|---|---|
| INS2-01 | Major | `V2__seed_demo_data.sql` | Phase 1 demo BCrypt hash did not match `AdminPass123!` or `DemoUser123!`. | Added `V3__fix_demo_passwords.sql` with verified BCrypt(10) hashes without altering `V1`/`V2`; verified in `UserServiceTest` & `AuthControllerTest`. |
| INS2-02 | Minor | `HtmlReportService.java:115` | Table header line exceeded Checkstyle 140-character limit (145 chars). | Wrapped string concatenation cleanly; Checkstyle returned 0 violations. |
| INS2-03 | Minor | `GlobalExceptionHandler.java` | Ensure Spring Security `AccessDeniedException` returns HTTP `403` rather than generic `500`. | Explicitly mapped `{ResourceAccessException.class, AccessDeniedException.class}` to `HttpStatus.FORBIDDEN`. |
| INS2-04 | Info | `AdminController.java` & `admin.html` | Verify `SPECTEST_LLM_API_KEY` is never exposed to view model. | Confirmed only boolean `llmConfigured`, `llmEndpoint`, and `llmModel` are passed to `admin.html`. |

## Inspection Outcome
**Accepted** for `v1.0` and `v1.1` release gates with all security, RBAC, CSRF, and formatting checks passing.

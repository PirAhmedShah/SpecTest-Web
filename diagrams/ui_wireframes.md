# SpecTest Web — UI Wireframes (7 Functional Screens)

1. **Auth Screen (`/login` & `/register`)**:
   - Centered Bootstrap 5 card with Email, Display Name (register), Password (>= 10 chars), CSRF token, and validation/status banners (`?error`, `?logout`, `?registered`).
2. **Dashboard (`/dashboard`)**:
   - Two-column layout: Left table lists accessible workspaces (`name`, truncated SHA-256 `sourceHash`, `state` badge, `Shared Demo`/`Private` badge, Open & Runs actions); Right card provides multipart ZIP upload form (`name` + `.zip` <= 25 MB).
3. **Workspace Detail (`/workspaces/{id}`)**:
   - Top header with `sourceHash`, `state`, `Test Runs`, `Rescan AST`, and `Delete` actions; Left panel renders discovered Java 21 classes and eligible method signatures; Right panel lists requirements (`REQ-001`, ...) and the Add Requirement form.
4. **Requirement Detail (`/requirements/{reqId}`)**:
   - Left column displays requirement details, inline edit/delete forms, and the **AI Invariant Proposal Consent Panel** showing the exact outbound JSON payload + mandatory `consentConfirmed` checkbox; Right column lists invariants with status badges (`DRAFT`, `APPROVED`, `REJECTED`, `MANUAL_ONLY`), Approve/Reject/Delete controls, and the Create Manual Invariant form.
5. **Test Runs (`/workspaces/{id}/runs`)**:
   - Left card triggers `BASELINE` or `GENERATED` runs (`sampleCount` 10–500, default 100); Right table shows execution history with live status badges and meta-refresh polling when `QUEUED`/`RUNNING`.
6. **Run Detail (`/runs/{runId}`)**:
   - Header bar with run metadata, status badge, and export buttons (**Download HTML Report**, **Download CSV**, **Download JSON**); summary grid (`Passed`, `Failed`, `Error`, `Skipped`, `Timed Out`); per-test outcomes table linking failing counterexamples to invariant IDs.
7. **Admin Panel (`/admin`)**:
   - Top cards display LLM endpoint/model/configured-status (never exposing `SPECTEST_LLM_API_KEY`) and Backup/Restore readiness + verification trigger; bottom table lists users with role, active status, and toggle action (preventing admin self-deactivation).

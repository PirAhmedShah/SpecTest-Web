# Personal Software Process (PSP) Review Checklist — Pir Ahmed Shah (24P-3000)

**Module Focus**: Salvaged ZIP Importer, JavaParser AST Inventory, Domain Services & Security Architecture  
**Release Scope**: `v0.1-alpha` through `v1.1`

| # | Checklist Item | Status | Evidence / Notes |
|---|---|---|---|
| 1 | All public methods validate null/blank/out-of-range inputs cleanly with `ValidationException`. | Pass | Enforced across `SafeZipImportService`, `WorkspaceService`, `RequirementService`, `InvariantService`. |
| 2 | Zip-Slip traversal, entry count caps, and zip-bomb byte caps enforced on archive extraction. | Pass | `LegacyZipExtractor` + `LegacyZipExtractorCharacterizationTest` + `SafeZipImportServiceTest`. |
| 3 | SpotBugs null-dereference defect (`LegacyZipExtractor.java:50`) resolved without breaking baseline behavior. | Pass | Fixed in Refactor #1 (`7e1ab72`) via `ensureParentDirectory`. |
| 4 | Read-only shared demo workspace cannot be mutated or executed by non-owner users. | Pass | `getAccessibleWorkspace` vs `getOwnedOrAdminWorkspace` tested in `WorkspaceServiceTest` & `WorkspaceFlowIntegrationTest`. |
| 5 | `spring.jpa.open-in-view: false` respected with `@Transactional(readOnly = true)` and `Hibernate.initialize`. | Pass | Zero `LazyInitializationException` occurrences in service and MockMvc tests. |
| 6 | BCrypt strength-10 hashes verified for seeded demo accounts via `V3__fix_demo_passwords.sql`. | Pass | Verified in `UserServiceTest` and `AuthControllerTest`. |
| 7 | Checkstyle (4-space indent, <=140 chars, braces, clean imports) reports 0 violations. | Pass | Verified via `maven-checkstyle-plugin`. |

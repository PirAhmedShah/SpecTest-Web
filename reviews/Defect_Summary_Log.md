# Defect Summary Log — SpecTest Web (`v0.1-alpha` to `v1.1`)

| Defect ID | Phase Found | Component / File | Description | Root Cause | Resolution & Verification |
|---|---|---|---|---|---|
| DEF-001 | Phase 1 -> 2 | `V2__seed_demo_data.sql` | Seeded BCrypt hash did not match `AdminPass123!` or `DemoUser123!`. | Static placeholder hash used in `V2` seed SQL. | Added `V3__fix_demo_passwords.sql` with verified BCrypt(10) hashes; verified in `UserServiceTest` & `AuthControllerTest`. |
| DEF-002 | Phase 1 -> 2 | `LegacyZipExtractor.java:50` | SpotBugs `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` on `resolvedPath.getParent()`. | Unchecked `Path.getParent()` passed directly to `Files.createDirectories`. | Extracted null-safe `ensureParentDirectory(Path)` in Refactor #1 (`f304d63`); `LegacyZipExtractorCharacterizationTest` green. |
| DEF-003 | Phase 2 | `SurefireXmlParser.java:56` | `ParserConfigurationException` when parsing valid Surefire XML reports. | Wrong feature URI (`http://xml.org/...` instead of `http://apache.org/xml/features/nonvalidating/load-external-dtd`). | Fixed URI in `SurefireXmlParser.java`; `SurefireXmlParserTest`, `DockerSandboxFacadeTest`, `TestRunServiceTest` pass. |
| DEF-004 | Phase 2 | `WorkspaceService`, `RequirementService`, `InvariantService`, `TestRunService`, `SandboxAsyncRunner` | SpotBugs `RV_RETURN_VALUE_IGNORED_NO_SIDE_EFFECT` on LAZY getter priming calls. | Calling `.getDisplayName()`/`.getName()` without using return value. | Replaced with `Hibernate.initialize(...)` inside `@Transactional`; SpotBugs warnings eliminated. |
| DEF-005 | Phase 3 | `HtmlReportService.java:115` | Checkstyle `LineLength` violation (145 > 140 chars). | Long HTML table header string literal. | Wrapped string across lines; `checkstyle:check` reports 0 violations. |

# Phase 2 Refactoring Log (`v0.1-alpha` -> `v0.2-beta`)

All 6 refactorings were committed as distinct, behaviour-preserving Git commits prior to tagging `v0.2-beta`:

| # | Commit Hash | Target File(s) | Refactoring Applied | Rationale & Quality Impact |
|---|---|---|---|---|
| #1 | `f304d63` | `LegacyZipExtractor.java` | Null-safe parent directory guard (`ensureParentDirectory`) + `extractSingleEntry` extraction | Eliminated SpotBugs `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` at line 50 while preserving `LegacyZipExtractorCharacterizationTest`. |
| #2 | `98e7ffc` | `SafeZipImportService.java` | Extracted `validateRawArchive` and `slugifyWorkspaceName` + target directory traversal guard | Improved input validation clarity and isolated slugification from archive orchestration. |
| #3 | `4b46d47` | `JavaAstInventoryService.java` | Extracted `isEligibleClass`, `isEligibleMethod`, `toMethodSignature`, and `normalizeTypeName` | Reduced nesting depth and method length in `scanProject` for higher readability and testability. |
| #4 | `e6b7db7` | `generation/AbstractPropertyStrategy.java` + 3 strategy classes | Pull Up Method into `AbstractPropertyStrategy` (`parseObject`, `renderPropertyTestClass`, `buildTargetCall`, `formatValidParam`) | Eliminated duplicated jqwik class/header/invocation rendering across all 3 property strategies. |
| #5 | `bbaad49` | `DockerCommandBuilder.java`, `DockerSandboxFacade.java` | Extracted `DockerCommandBuilder` (`buildDockerRunCommand`) and `prepareSandboxCopy` | Separated Docker CLI array assembly and disposable workspace staging from process execution and XML parsing. |
| #6 | `ddb1412` | `SurefireXmlParser.java` | Extracted `createSecureDocumentBuilder` and `classifyTestCase` | Isolated XXE-hardened DOM configuration from `<testcase>` outcome classification (`PASSED`/`FAILED`/`ERROR`/`SKIPPED`/`TIMED_OUT`). |

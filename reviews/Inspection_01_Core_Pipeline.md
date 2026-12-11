# Formal Code Inspection 01 — Core Pipeline (Importer, AST Parser, LLM Adapter, jqwik & Docker Sandbox)

- **Inspection Date**: 2026-12-03
- **Baseline / Tag**: `v0.2-beta` (`2cc9b17`)
- **Inspection Team**:
  - Moderator / Reader: **Pir Ahmed Shah (24P-3000)**
  - Author / Inspector: **Muhammed Maaz (24P-3032)**
  - Scribe / Inspector: **Muhammad Muzammil Ayan (24-3044)**
- **Inspected Artefacts**: `LegacyZipExtractor`, `SafeZipImportService`, `JavaAstInventoryService`, `OpenAiCompatibleLlmAdapter`, `AbstractPropertyStrategy` + strategies, `TestGenerationService`, `DockerSandboxFacade`, `SurefireXmlParser`, `SandboxAsyncRunner`, `TestRunService`.

## Findings & Resolutions
| ID | Severity | Location | Finding | Resolution |
|---|---|---|---|---|
| INS1-01 | Major | `LegacyZipExtractor.java:50` | SpotBugs flagged `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` on `resolvedPath.getParent()`. | Resolved in Refactor #1 (`7e1ab72`) via null-safe `ensureParentDirectory` helper. |
| INS1-02 | Major | `SurefireXmlParser.java:56` | Non-Xerces feature URI `http://xml.org/xml/features/nonvalidating/load-external-dtd` threw `ParserConfigurationException`. | Corrected to `http://apache.org/xml/features/nonvalidating/load-external-dtd` + `disallow-doctype-decl=true`. |
| INS1-03 | Minor | `WorkspaceService.java`, `InvariantService.java`, `TestRunService.java` | SpotBugs `RV_RETURN_VALUE_IGNORED_NO_SIDE_EFFECT` on LAZY getter priming calls. | Replaced with `Hibernate.initialize(...)` inside `@Transactional(readOnly = true)` methods. |
| INS1-04 | Minor | `generation/*Strategy.java` | Duplicated package/imports/class header/target-call rendering across 3 strategies. | Consolidated via Pull Up Method into `AbstractPropertyStrategy` (Refactor #4, `4c90db1`). |
| INS1-05 | Minor | `DockerSandboxFacade.java` | Docker CLI assembly and sandbox staging mixed into `executeInSandbox`. | Extracted `DockerCommandBuilder` and `prepareSandboxCopy` (Refactor #5, `b947bab`). |

## Inspection Outcome
**Accepted** for `v0.2-beta` release gate with all major and minor findings resolved and verified.

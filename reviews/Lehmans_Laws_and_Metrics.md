# Software Evolution Metrics & Lehman's Laws Analysis

## 1. Release Evolution Metrics (`v0.1-alpha` -> `v1.1`)
Measured directly from Git release tags across `source/src/`:

| Release Tag | Commit | Total Commits | Source Files | Main Java Files | Test Java Files | Total LOC (`.java/.html/.sql/.css/.yml`) | Key Milestone |
|---|---|---:|---:|---:|---:|---:|---|
| `v0.1-alpha` | `0959229` | 1 | 29 | 23 | 2 | 1,430 | Phase 1: Schema, security, salvaged ZIP importer |
| `v0.2-beta` | `2cc9b17` | 9 | 72 | 54 | 13 | 5,181 | Phase 2: AST parser, LLM adapter, jqwik templates, Docker sandbox + 6 refactorings |
| `v1.0` | `7e2f6eb` | 10 | 96 | 63 | 17 | 7,174 | Phase 3: 7 Thymeleaf pages, HTML reporting, admin panel, deployment |
| `v1.1` | `e326f88` | 11 | 101 | 65 | 20 | 7,671 | Phase 4: CR-001 CSV & JSON exports + regression tests |

## 2. Analysis of Lehman's Laws of Software Evolution

1. **Law I — Continuing Change**: SpecTest Web evolved continuously across 4 tagged releases (`v0.1-alpha` -> `v0.2-beta` -> `v1.0` -> `v1.1`) to satisfy new stakeholder needs—moving from foundational ZIP ingestion, to automated AST/LLM/jqwik/Docker verification, to a full browser UI, and finally CR-001 machine-readable CSV/JSON exports.
2. **Law II — Increasing Complexity**: As the system grew from 1,430 LOC to 5,181 LOC in `v0.2-beta`, structural complexity rose (3 generation strategies, Docker staging, XML parsing, AST traversal). To prevent complexity decay, we applied 6 explicit refactorings (`7e1ab72`–`55bb7b0`), pulling up `AbstractPropertyStrategy` and extracting `DockerCommandBuilder`, `createSecureDocumentBuilder`, and eligibility helpers.
3. **Law III — Self Regulation**: Feature growth and defect remediation followed an explicit release-gate rhythm (characterization tests -> core pipeline -> static analysis gates via Checkstyle/SpotBugs/JaCoCo -> tagged release), keeping defect density low (5 tracked defects, all resolved prior to release).
4. **Law VI — Continuing Growth**: Functional scope expanded monotonically from 2 test suites (`v0.1-alpha`) to 13 (`v0.2-beta`), 17 (`v1.0`), and 20 (`v1.1`), while adding 7 web screens, 3 property templates, and 3 report formats without breaking prior contracts.
5. **Law VII — Declining Quality (Unless Maintained)**: Left unchecked, legacy code (`LegacyZipExtractor.java:50` null-parent bug) and Phase 1 seed hashes (`V2__seed_demo_data.sql`) would have degraded runtime reliability. Proactive SpotBugs/Checkstyle enforcement, `V3__fix_demo_passwords.sql`, and CR-001 regression testing maintained quality and >= 65% JaCoCo coverage across every release.
6. **Law VIII — Feedback System**: End-to-end verification feedback (characterization tests, SpotBugs reports, `CR-001_Impact_Analysis.md`, and formal inspections) fed directly back into architectural cleanup and test hardening.

# SpecTest Web — Verification Summary (`v1.1`)

**Verification Run:** 2026-12-10 17:07–17:08 (+05:00)

## 1. Canonical Verification Command
```bash
cd /home/ahmd/workspace/scd/source
JAVA_HOME=/usr/lib/jvm/java-1.21.0-openjdk-amd64 ./mvnw clean verify
```

## 2. Gate Results Summary
| Check | Outcome | Metrics / Notes |
|---|---|---|
| **Automated Test Suite** (`maven-surefire-plugin`) | **PASSED** | **45 tests run, 0 failures, 0 errors, 0 skipped** across 20 test classes (`H2` PostgreSQL compatibility mode + Flyway `V1`–`V3` + mocked `ProcessExecutor` / `LlmClient`) |
| **Checkstyle** (`source/checkstyle.xml`) | **PASSED** | **0 violations** |
| **SpotBugs** (`spotbugs-maven-plugin`) | **PASSED** | **0 non-`EI` SpotBugs defects** (`LegacyZipExtractor.java:50` `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` resolved in Refactor #1; `UserService.java:77` `NP_NULL_PARAM_DEREF` resolved prior to final gate) |
| **JaCoCo Code Coverage** (`jacoco-maven-plugin`) | **PASSED** | **82.21% instruction / 81.57% line** coverage on core packages (`service`, `importer`, `parser`, `ai`, `generation`, `execution`, `reporting`); **80.01%** overall (exceeds `>= 65%` gate) |
| **Shell Script Syntax** (`bash -n`) | **PASSED** | `bash -n deployment/backup.sh deployment/restore.sh` exited `0` |
| **Git Release Tags** | **VERIFIED** | `v0.1-alpha`, `v0.2-beta` (with 6 refactoring commits), `v1.0`, `v1.1` |

## 3. Copied Verification Evidence
- Test source mirror: `tests/src/test/java/`
- Surefire XML & text reports: `tests/reports/surefire-reports/`
- JaCoCo CSV & HTML summary: `tests/reports/jacoco/`
- Traceability Matrix: `tests/TEST_PLAN_AND_TRACEABILITY.md`

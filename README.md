# SpecTest Web — Specification-Guided Property-Based Testing Assistant

**Release:** `v1.1` (SRS v3.0 / `SCD-SRS-SPECTEST-001`)  
**Stack:** Java 21 · Spring Boot 3.4 · Thymeleaf + Bootstrap 5 · PostgreSQL 16 + Flyway · JavaParser · jqwik · Docker · Nginx TLS 1.2/1.3

**Team Members**
- Pir Ahmed Shah (`24P-3000`)
- Muhammed Maaz (`24P-3032`)
- Muhammad Muzammil Ayan (`24-3044`)

---

## Overview

SpecTest Web helps Java developers turn natural-language requirements into executable **jqwik** property-based tests:

1. **Safe Maven ZIP Import & AST Scan** — Validates archives against Zip-Slip and scans Java 21 sources via JavaParser to build a class/method inventory.
2. **Requirement & Invariant Management** — Links requirements to target methods; supports consent-gated HTTPS LLM invariant proposals with offline manual fallback and human-in-the-loop Approve/Reject review.
3. **Property-Based Test Generation** — Materializes jqwik tests via Strategy templates (`NON_NULL_RETURN`, `NUMERIC_RANGE`, `EXCEPTION_ON_INVALID_INPUT`).
4. **Isolated Docker Sandbox Execution** — Runs `BASELINE` or `GENERATED` Maven suites inside ephemeral `--network=none --cap-drop=ALL` containers and parses Surefire XML safely (XXE-hardened).
5. **Traceable Reporting** — Exports run results as **HTML**, **CSV**, and **JSON** (`CR-001`).

---

## Quick Start (Docker Compose — HTTPS)

```bash
cd deployment
docker compose up -d --build
```

Open **`https://localhost`** (self-signed TLS certificate for local deployment).

### Seeded Demo Accounts (`V3__fix_demo_passwords.sql`)
| Role | Email | Password |
|---|---|---|
| Admin | `admin@spectest.local` | `AdminPass123!` |
| Developer | `demo@spectest.local` | `DemoUser123!` |

See [deployment/DEPLOYMENT_GUIDE.md](deployment/DEPLOYMENT_GUIDE.md) for backup/restore (`backup.sh`, `restore.sh`) and environment configuration.

---

## Local Build & Verification

### Prerequisites
- JDK 21
- PostgreSQL 16 (production/local run; automated tests run against H2 in PostgreSQL mode)
- Docker Engine (sandbox execution & containerized stack)

### Build, Tests & Static Analysis
```bash
cd source
./mvnw clean verify
```
Runs JUnit 5 + jqwik + MockMvc tests, Checkstyle (`source/checkstyle.xml`), SpotBugs, and JaCoCo coverage (`source/target/site/jacoco/`).

### Run Locally (Spring Boot)
```bash
export SPECTEST_DB_URL=jdbc:postgresql://localhost:5432/spectest
export SPECTEST_DB_USER=spectest
export SPECTEST_DB_PASSWORD=spectest_dev_pass
# Optional HTTPS LLM integration (leave empty for offline manual mode):
export SPECTEST_LLM_API_KEY=

cd source
./mvnw spring-boot:run
```
Open `http://localhost:8080`.

### End-to-End Browser Tests (Python + Selenium)
With the Docker stack running at `https://localhost`:
```bash
cd e2e
./.venv/bin/pytest -v
```
See [e2e/README.md](e2e/README.md) for first-time virtual environment setup.

---

## Architecture & Diagrams

All Mermaid sources and rendered `.svg` / `.png` outputs live in [diagrams/](diagrams/README.md):

| Diagram | Source | Rendered |
|---|---|---|
| Deployment Diagram | [deployment_diagram.mmd](diagrams/deployment_diagram.mmd) | [SVG](diagrams/rendered/deployment_diagram.svg) · [PNG](diagrams/rendered/deployment_diagram.png) |
| Entity-Relationship Diagram | [er_diagram.mmd](diagrams/er_diagram.mmd) | [SVG](diagrams/rendered/er_diagram.svg) · [PNG](diagrams/rendered/er_diagram.png) |
| UML Class Diagram | [uml_class_diagram.mmd](diagrams/uml_class_diagram.mmd) | [SVG](diagrams/rendered/uml_class_diagram.svg) · [PNG](diagrams/rendered/uml_class_diagram.png) |
| UML Sequence Diagram | [uml_sequence_diagram.mmd](diagrams/uml_sequence_diagram.mmd) | [SVG](diagrams/rendered/uml_sequence_diagram.svg) · [PNG](diagrams/rendered/uml_sequence_diagram.png) |
| UML Activity Diagram | [uml_activity_diagram.mmd](diagrams/uml_activity_diagram.mmd) | [SVG](diagrams/rendered/uml_activity_diagram.svg) · [PNG](diagrams/rendered/uml_activity_diagram.png) |
| UI Wireframes | [ui_wireframes.md](diagrams/ui_wireframes.md) | 7 Bootstrap 5 Thymeleaf screens |

---

## Repository Layout

| Path | Description |
|---|---|
| [source/](source/README.md) | Maven Java 21 Spring Boot application & automated unit/integration tests |
| [database/](database/README.md) | Flyway SQL migrations (`V1`–`V3`) & schema documentation |
| [diagrams/](diagrams/README.md) | Mermaid UML, ER, Deployment diagrams, rendered SVG/PNG assets & UI wireframes |
| [deployment/](deployment/DEPLOYMENT_GUIDE.md) | Dockerfile, `docker-compose.yml`, `nginx.conf`, `backup.sh`, `restore.sh`, deployment guide |
| [e2e/](e2e/README.md) | Python + Selenium end-to-end browser test suite (12 tests) |
| [tests/](tests/TEST_PLAN_AND_TRACEABILITY.md) | Traceability matrix, verification summary, test sources & reports |
| [reviews/](reviews/) | PSP checklists, code inspections, walkthrough, refactoring & defect logs, `CR-001`, Lehman's Laws |
| [report/](report/) | Final project report (`SCD_Project_Report.pdf` & `SCD_Project_Report.md`) |
| [README.txt](README.txt) | Plain-text submission README |

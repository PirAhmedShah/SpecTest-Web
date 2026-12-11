SpecTest Web — Specification-Guided Property-Based Testing Assistant
=======================================================================
Release: v1.1 (SRS v3.0 / SCD-SRS-SPECTEST-001)

Team Members:
- Pir Ahmed Shah (24P-3000)
- Muhammed Maaz (24P-3032)
- Muhammad Muzammil Ayan (24-3044)

1. Prerequisites
----------------
- JDK 21 (e.g. /usr/lib/jvm/java-1.21.0-openjdk-amd64)
- PostgreSQL 16 (for production/local run; automated tests use H2 in PostgreSQL mode)
- Docker Engine (for sandbox test execution & containerized deployment)
- Python 3 + Chrome (optional, for the Selenium E2E suite in e2e/)

2. Local Build & Verification
-----------------------------
cd source
./mvnw clean verify

This runs:
- JUnit 5 + jqwik + MockMvc integration tests (H2 PostgreSQL compatibility mode)
- Checkstyle (source/checkstyle.xml)
- SpotBugs static analysis
- JaCoCo code coverage report (source/target/site/jacoco/)

3. Running Locally
------------------
export SPECTEST_DB_URL=jdbc:postgresql://localhost:5432/spectest
export SPECTEST_DB_USER=spectest
export SPECTEST_DB_PASSWORD=spectest_dev_pass
# Optional HTTPS LLM integration (leave empty for offline manual mode):
export SPECTEST_LLM_API_KEY=

cd source
./mvnw spring-boot:run

Open http://localhost:8080

4. Live HTTPS Deployment (Docker Compose)
-----------------------------------------
See deployment/DEPLOYMENT_GUIDE.md for Docker Compose + PostgreSQL 16 + Nginx TLS 1.2/1.3 setup.

Quick start:
  cd deployment
  docker compose up -d --build
  chmod +x backup.sh restore.sh
  bash -n backup.sh restore.sh

Open https://localhost

5. End-to-End Browser Tests (Selenium + Python)
-----------------------------------------------
With the Docker Compose stack running at https://localhost:
  cd e2e
  ./.venv/bin/pytest -v

See e2e/README.md for virtual environment setup and options.

6. Seeded Demo Credentials (V3__fix_demo_passwords.sql)
--------------------------------------------------------
- Admin Account:     admin@spectest.local / AdminPass123!
- Developer Account: demo@spectest.local  / DemoUser123!

7. Submission Package Layout
----------------------------
- report/      Final project report (SCD_Project_Report.pdf & SCD_Project_Report.md)
- source/      Maven Java 21 Spring Boot application & tests (see source/README.md)
- database/    Flyway SQL migrations (V1, V2, V3) & schema README (see database/README.md)
- diagrams/    Mermaid UML (Class, Sequence, Activity), ER, Deployment, rendered SVG/PNG & UI Wireframes (see diagrams/README.md)
- e2e/         Python + Selenium E2E test suite (12 tests; see e2e/README.md)
- tests/       Traceability matrix, verification summary, test sources & reports
- deployment/  Dockerfile, docker-compose.yml, nginx.conf, backup.sh, restore.sh, guide
- reviews/     PSP checklists, inspections, walkthrough, refactoring & defect logs, CR-001, Lehman's Laws
- README.md    Markdown project README
- README.txt   This file

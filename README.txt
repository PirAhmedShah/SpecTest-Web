SpecTest Web — Specification-Guided Property-Based Testing Assistant
=======================================================================
Release: v1.1 (SRS v3.0 / SCD-SRS-SPECTEST-001)

Team Members:
- Pir Ahmed Shah (24P-3000)
- Muhammed Maaz (24P-3032)
- Muhammad Muzammil Ayan (24-3044)

1. Prerequisites
----------------
- JDK 21 (on this host: /usr/lib/jvm/java-1.21.0-openjdk-amd64)
- PostgreSQL 16 (for production/local run; automated tests use H2 in PostgreSQL mode)
- Docker Engine (for sandbox test execution & containerized deployment)

2. Local Build & Verification
-----------------------------
cd source
JAVA_HOME=/usr/lib/jvm/java-1.21.0-openjdk-amd64 ./mvnw clean verify

This runs:
- JUnit 5 + jqwik + MockMvc integration tests (H2 PostgreSQL compatibility mode)
- Checkstyle (source/checkstyle.xml)
- SpotBugs static analysis
- JaCoCo code coverage report (target/site/jacoco/)

3. Running Locally
------------------
export SPECTEST_DB_URL=jdbc:postgresql://localhost:5432/spectest
export SPECTEST_DB_USER=spectest
export SPECTEST_DB_PASSWORD=spectest_dev_pass
# Optional HTTPS LLM integration (leave empty for offline manual mode):
export SPECTEST_LLM_API_KEY=

cd source
JAVA_HOME=/usr/lib/jvm/java-1.21.0-openjdk-amd64 ./mvnw spring-boot:run

Open http://localhost:8080

4. Live HTTPS Deployment
------------------------
See deployment/DEPLOYMENT_GUIDE.md for Docker Compose + PostgreSQL 16 + Nginx TLS 1.2/1.3 setup.
Production HTTPS URL Placeholder: https://spectest.example.edu

Quick start:
  cd deployment
  docker compose up -d --build
  chmod +x backup.sh restore.sh
  bash -n backup.sh restore.sh

5. Seeded Demo Credentials (V3__fix_demo_passwords.sql)
--------------------------------------------------------
- Admin Account:     admin@spectest.local / AdminPass123!
- Developer Account: demo@spectest.local  / DemoUser123!

6. Submission Package Layout
----------------------------
- report/      Project report slot (REPORT_PLACEHOLDER.md)
- source/      Maven Java 21 Spring Boot application & tests
- database/    Flyway SQL migrations (V1, V2, V3) & schema README
- diagrams/    Mermaid UML (Class, Sequence, Activity), ER, Deployment & UI Wireframes
- tests/       Traceability matrix, verification summary, test sources & reports
- deployment/  Dockerfile, docker-compose.yml, nginx.conf, backup.sh, restore.sh, guide
- reviews/     PSP checklists, inspections, walkthrough, refactoring & defect logs, CR-001, Lehman's Laws
- README.txt   This file

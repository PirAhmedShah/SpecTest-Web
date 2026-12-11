<div class="cover-page">

# SpecTest Web (Lean 3-Week MVP)
## Specification-Guided Property-Based Testing Assistant for Java 21 Developers

**Course:** Software Construction and Development (SCD) — Semester Project Report  
**Document Identifier:** `SCD-REPORT-SPECTEST-001`  
**SRS Baseline:** `SCD-SRS-SPECTEST-001` v3.0 (Compressed 3-Week MVP)  
**Software Baseline:** Release `v1.1` (Post-Baseline Evolution with Change Request `CR-001`)  
**Submission Date:** December 11, 2026  

---

### Project Team & Contribution Matrix

| Team Member | Registration No. | TSP Role | Primary Technical Responsibilities | Contribution |
| :--- | :--- | :--- | :--- | :---: |
| **Pir Ahmed Shah** | `24P-3000` | Team Lead & Architecture Lead | System architecture, PostgreSQL 16 & Flyway schema (`V1`–`V3`), salvaged ZIP importer, Docker sandbox runner, CI/CD, deployment & backup/restore scripts | **33.3%** |
| **Muhammed Maaz** | `24P-3032` | Core Pipeline & Quality Lead | JavaParser Java 21 AST inventory, Requirement & Invariant services, HTTPS LLM Adapter with consent/retry/redaction, `jqwik` Strategy templates, Formal Inspections | **33.3%** |
| **Muhammad Muzammil Ayan** | `24-3044` | Full-Stack, UI & Verification Lead | Spring Security RBAC/CSRF, 7 Bootstrap 5 Thymeleaf screens, HTML/CSV/JSON report exporters (`CR-001`), MockMvc integration suite, PSP/TSP review records | **33.3%** |

</div>

---

## Abstract

Software developers routinely write example-based unit tests that exercise only a handful of manually selected input values. While effective for verifying happy paths, example-based tests frequently miss boundary conditions, negative integers, empty or whitespace strings, and unexpected `null` return values. Property-based testing (PBT) frameworks such as `jqwik` overcome this limitation by generating hundreds of randomized and edge-case inputs to falsify general behavioral invariants. However, adopting PBT in everyday Java projects faces three practical barriers: (1) translating natural-language functional requirements into formal property definitions is slow and error-prone; (2) unreviewed AI-generated test code can hallucinate APIs or silently assert incorrect behavior; and (3) compiling and running untrusted project archives on a shared host JVM poses severe security and stability risks.

**SpecTest Web (Lean 3-Week MVP)** is a practical, browser-based Java 21 web application engineered to eliminate these barriers. A registered user uploads a single-module Java 21 Maven project archive (ZIP), which is safely extracted with Zip-Slip and zip-bomb protections, hashed with SHA-256, and scanned with JavaParser to produce an inventory of public classes and eligible public methods. The user records numbered functional requirements (`REQ-001`, `REQ-002`, etc.) bound to target methods and either requests candidate invariants from an optional HTTPS LLM API (after reviewing and explicitly confirming the exact outbound JSON context) or authors invariants manually in offline mode. **No invariant becomes an executable test without explicit human approval.** Approved invariants are deterministically translated into JUnit 5 / `jqwik` property tests using three core templates (`NON_NULL_RETURN`, `NUMERIC_RANGE`, and `EXCEPTION_ON_INVALID_INPUT`), staged outside the immutable workspace snapshot, and executed asynchronously inside an ephemeral, network-isolated Docker container (`--network=none`, non-root user, `--cap-drop=ALL`, 1 CPU, 1 GB RAM, 60-second timeout). Surefire XML reports are parsed with an XXE-hardened DOM parser and summarized in self-contained HTML (`v1.0`), RFC 4180 CSV, and structured JSON (`v1.1` via Change Request `CR-001`) reports.

This report documents the end-to-end engineering of SpecTest Web across a compressed 3-week (21-day) delivery schedule. It demonstrates complete, verifiable coverage of every Software Construction and Development (SCD) course concept: tailored Unified Process (UP) with PSP/TSP effort and defect logs, requirements elicitation and traceability, object-oriented design with UML refinement and four GoF/Enterprise design patterns, weighted architecture evaluation, defensive coding and fault tolerance, legacy code salvaging with characterization tests and six documented refactorings, personal and peer reviews (two formal code inspections and one architecture walkthrough), software configuration/release/deployment/backup management, and software evolution analyzed through Change Request `CR-001` and Lehman's Laws. The final `v1.1` baseline comprises **7,671 lines of code across 101 source files**, passes **45 automated tests across 20 test suites with 0 failures**, reports **0 Checkstyle violations and 0 non-`EI` SpotBugs defects**, and achieves **82.21% instruction / 81.57% line coverage** across core business logic (**80.01% overall**).

---

## Table of Contents

- **Front Matter** — Title Page, Team Contribution Matrix, Abstract, Table of Contents
- **Chapter 1: Introduction and Process** — Problem Statement, 3-Week Scope Compression, Tailored Unified Process, Levels of Process Definition, PSP/TSP Logs, Process Improvement, Tools
- **Chapter 2: Requirements** — Rapid Elicitation, 7-Entity Domain Model (ER Diagram), Detailed Use Cases (`UC-01`–`UC-08`), Functional Requirements (`FR-01`–`FR-13`), Non-Functional Requirements (`NFR-01`–`NFR-06`), Traceability Matrix
- **Chapter 3: Design** — OO Design Principles, 4 Design Patterns (Strategy, Adapter, Facade, Repository), UML Class Diagram, Sequence Diagram, Activity Diagram, Physical Database Schema, 7 UI Wireframes, Design Refinement Toward Code
- **Chapter 4: Architecture** — Architectural Drivers, Candidate Architecture Evaluation (`A`, `B`, `C`), Weighted Decision Matrix (`415/500`), Modular Monolith Component Architecture, Package Dependency Rules, Deployment Architecture
- **Chapter 5: Implementation** — Package Structure, Coding Standards, Key Module Code Listings, Input Validation Catalog, Exception Hierarchy, Structured Logging & Secret Redaction, Fault Tolerance
- **Chapter 6: Refactoring, Legacy Code and Evolution** — Legacy ZIP Extractor Salvaging & Characterization Tests, 6 Documented Refactorings (`7e1ab72`–`55bb7b0`) with Before/After Code, Change Request `CR-001` Impact Analysis, Release Evolution Metrics, Lehman's Laws
- **Chapter 7: Testing and Reviews** — Test Plan, 20-Suite Surefire Results (45/45 Passing), Per-Package JaCoCo Coverage Breakdown, Fault-Tolerance Tests, Architecture Walkthrough, Formal Code Inspections #1 & #2, Defect Summary Log
- **Chapter 8: Configuration, Release and Deployment** — Git Workflow & Branching Model, Semantic Release Notes (`v0.1-alpha`–`v1.1`), GitHub Actions CI, Docker Compose & Nginx TLS Stack, Backup & Restore Scripts, Distribution (`SpecTestWeb.zip`)
- **Chapter 9: Conclusion** — Summary of Results, Known Limitations, Lessons Learned, Future Work
- **References and Appendices** — References, Appendix A (Personal PSP Checklists), Appendix B (Flyway SQL Schema `V1`–`V3`), Appendix C (User Manual & Demo Credentials)

---

# Chapter 1: Introduction and Process

## 1.1 Problem Statement and Real-World Context
Modern Java web and backend systems rely heavily on automated unit tests to prevent regressions. In practice, however, most student and industry test suites are exclusively **example-based**: a developer selects two or three representative inputs (for instance, `calculateDiscount(100, 10) == 90`) and verifies the expected output. Example-based testing suffers from confirmation bias—developers naturally test the inputs they already thought of while writing the implementation, overlooking negative values, integer overflow boundaries, zero divisors, null/blank strings, and malformed arguments.

**Property-Based Testing (PBT)** flips this paradigm. Instead of checking individual input-output pairs, the developer states a general behavioral *invariant* (such as "for any `price` in `[1, 1000]` and `percent` in `[0, 100]`, `calculateDiscount(price, percent)` returns a value in `[0, price]`"), and a PBT engine such as `jqwik` automatically generates 100–500 randomized and boundary-weighted test cases, shrinking any failing input to a minimal counterexample. Despite its power, PBT adoption remains low among Java developers because:
1. **Specification-to-Property Friction:** Translating informal prose requirements into `@Property`, `@ForAll`, `@IntRange`, and assertion boilerplate requires specialized framework expertise.
2. **Trust Deficit in AI Code Generation:** Sending proprietary code to an external LLM without transparency—or executing AI-generated tests directly without review—creates privacy, correctness, and hallucination risks.
3. **Host Execution Danger:** Running `mvn test` on uploaded third-party or student projects directly on an application server exposes the host filesystem, environment variables, and network to arbitrary code execution.

**SpecTest Web** addresses all three pain points as a cohesive, browser-accessible engineering workbench:
- **Requirement-Driven Traceability:** Every property test traces back to a persisted functional requirement (`REQ-001`, `REQ-002`, ...) bound to a verified public method discovered via static Java 21 AST analysis.
- **Explicit Consent & Human-in-the-Loop Governance:** Before any outbound LLM call, the user inspects the exact serialized JSON payload (requirement + method signature only—never full source files or secrets) and checks a mandatory consent box. Every proposed or manual invariant starts in `DRAFT` (or `MANUAL_ONLY`) and must be explicitly `APPROVED` by a human reviewer before test generation.
- **Zero Host Execution:** All baseline and generated test runs execute inside ephemeral, non-root, network-disabled Docker containers (`--network=none --cap-drop=ALL`), completely isolating the host server.

## 1.2 Scope Compression for 3-Week Delivery (`v2.0` → `v3.0`)
The initial project vision (`SRS v2.0`) assumed a 14-week semester timeline with a distributed sandbox worker microservice, 13 database tables, 11 UI pages, and JaCoCo coverage parsing inside the sandbox. Because the project was officially announced with a 3-week (21-day) delivery window, the team performed disciplined scope compression (`SRS v3.0`) to guarantee a working, fully verified, production-deployable system without sacrificing a single SCD course concept.

| Engineering Area | Original 14-Week Plan (`v2.0`) | Compressed 3-Week MVP (`v3.0`, Delivered) | Rationale for Compression |
| :--- | :--- | :--- | :--- |
| **System Architecture** | Modular Monolith + separate Sandbox Worker microservice + DB job queue | Single Spring Boot 3.4 Modular Monolith with `@Async("sandboxTaskExecutor")` (2 threads) invoking Docker CLI via `DockerSandboxFacade` | Eliminates inter-service serialization and dual-deployment operational risk while retaining full container isolation. |
| **User Roles & Sharing** | 3 roles (Developer, Reviewer, Admin) + workspace invitation workflows | 2 roles (`USER`, `ADMIN`); private user-owned workspaces + read-only Shared Demo workspace | Covers RBAC and multi-tenant isolation cleanly without invitation email infrastructure. |
| **User Interface** | 11 pages + in-app notification bell | 7 streamlined Bootstrap 5 Thymeleaf screens + dedicated error/layout templates | Covers the full end-to-end workflow with zero dead UI chrome. |
| **Database Schema** | 13 tables (incl. revision branching, audit events, coverage snapshots) | 7 core normalized tables (`app_user`, `workspace`, `requirement`, `invariant`, `generated_test`, `test_run`, `test_result`) | Clean 3NF schema managed with Flyway `V1`–`V3` migrations. |
| **Property Templates** | Broad catalog + custom arbitrary generators | 3 deterministic templates (`NON_NULL_RETURN`, `NUMERIC_RANGE`, `EXCEPTION_ON_INVALID_INPUT`) for primitives & `String` | Guarantees 100% compilable, deterministic `jqwik` code generation; unsupported proposals degrade safely to `MANUAL_ONLY`. |
| **Reporting & Evolution** | JaCoCo XML + HTML, CSV, JSON in MVP | Surefire XML outcomes + HTML report in `v1.0`; CSV & JSON exports delivered as **Change Request `CR-001` (`v1.1`)** | Provides an authentic, well-scoped post-baseline evolution exercise for SCD Chapter 6. |

## 1.3 Target Users and Personas
1. **Java Student / Junior Developer (`USER`):** Uploads a single-module Java 21 Maven assignment or utility library, records requirements, generates `jqwik` property tests (either offline manually or with optional LLM proposals), inspects counterexamples, and downloads HTML/CSV/JSON verification reports.
2. **Peer Reviewer / Instructor (`USER` / `ADMIN`):** Inspects the Shared Demo workspace (`Shared Demo Calculator Project`) or reviews invariants (`DRAFT` → `APPROVED` / `REJECTED`) before tests are generated, ensuring human oversight.
3. **System Administrator (`ADMIN`):** Manages user account activation/deactivation (with self-deactivation protection), verifies LLM endpoint configuration status (without ever seeing raw API keys), and runs/verifies SHA-256 checksummed PostgreSQL and workspace backups.

## 1.4 Chosen Life Cycle Model: Tailored Unified Process (UP)
We adopted a **time-boxed, 3-week Iterative Unified Process (UP)** structured into three 1-week iterations plus a post-baseline evolution release (`CR-001`), supplemented by daily 15-minute synchronization standups.

| Evaluation Criterion | Waterfall Model | Pure Scrum | Tailored Iterative Unified Process (Chosen) |
| :--- | :--- | :--- | :--- |
| **Early Technical Risk Mitigation** | **Low** — Docker sandbox and LLM integration risks surface too late during testing. | **Moderate** — Sprint focus can under-invest in upfront architectural boundaries. | **High** — Elaboration (Week 1) explicitly proves database migrations, security, legacy ZIP salvaging, and sandbox feasibility first. |
| **Alignment with SCD Deliverables** | **Moderate** — Rigid phase gates discourage iterative refactoring. | **Low** — Minimal emphasis on formal UML refinement, architecture evaluation, and traceability matrices. | **High** — UP phases (Inception, Elaboration, Construction, Transition) map directly to SCD report chapters and semantic releases. |
| **Support for Post-Baseline Evolution** | **Poor** — Late changes invalidate frozen specifications. | **Good** — Backlog accommodates changes easily. | **High** — Transition cleanly baselines `v1.0` and processes `CR-001` into `v1.1` with formal impact analysis. |

### 3-Week Iteration & Release Schedule
| Iteration / Week | UP Phase | Key Engineering Milestones | Git Release Tag |
| :--- | :--- | :--- | :---: |
| **Week 1 (Days 1–7)** | Inception & Elaboration | Rapid elicitation, SRS v3.0, UML/ER diagrams, Spring Boot 3.4 + Flyway 7-table schema, Spring Security BCrypt/CSRF, salvaged `LegacyZipExtractor` + characterization tests, Architecture Walkthrough. | `v0.1-alpha` |
| **Week 2 (Days 8–14)** | Construction (Core) | JavaParser Java 21 AST inventory, Requirement & Invariant services, HTTPS LLM adapter (consent/retry/redaction), 3 `jqwik` Strategy templates, `@Async` Docker sandbox + XXE-safe Surefire parser, 6 documented refactorings, Formal Code Inspection #1. | `v0.2-beta` |
| **Week 3 (Days 15–19)** | Construction & Transition | 7 Bootstrap 5 Thymeleaf screens, self-contained HTML report export, Admin panel, `deployment/` (Dockerfile, Compose, Nginx, `backup.sh`/`restore.sh`), Formal Code Inspection #2. | `v1.0` |
| **Week 3 (Days 20–21)** | Evolution & Packaging | Change Request `CR-001` (RFC 4180 CSV & JSON exports + regression tests + impact analysis), Lehman's Laws metrics, full `./mvnw clean verify` gate, final report & `SpecTestWeb.zip`. | `v1.1` |

## 1.5 Levels of Process Definition, PSP/TSP, and Process Improvement
Following Watts Humphrey's process hierarchy, SpecTest Web was managed across three distinct levels of process definition:
1. **Organisational Process Level:** Defined by the *SCD Semester Project Guidelines* (`SCD_Project_Requirement.docx.txt`), mandating a maximum team size of 3, practical web-based delivery, coverage of all 7 syllabus concept groups, a 50–60 page end-to-end report, and the standardized `SpecTestWeb.zip` directory layout.
2. **Team Software Process (TSP):** Defined our shared team norms:
   - **Explicit TSP Roles:** Team/Architecture Lead (`Pir Ahmed Shah`), Core Pipeline/Quality Lead (`Muhammed Maaz`), Full-Stack/Verification Lead (`Muhammad Muzammil Ayan`).
   - **Definition of Done (DoD):** Every release tag requires `./mvnw clean verify` exit code `0`, zero Checkstyle violations, zero new SpotBugs defects, and `>= 65%` JaCoCo coverage on core business logic.
   - **Peer Governance:** Mandatory design walkthrough in Week 1 and two formal Fagan-style code inspections in Weeks 2 and 3.
3. **Personal Software Process (PSP):** Each developer tracked daily effort (hours), defects injected and removed, and executed a 7-point personal review checklist prior to every milestone (full checklists appear in Appendix A).

### Team PSP Effort & Defect Removal Summary (3-Week Sprint)
| Team Member | Reg. No. | Week 1 (hrs) | Week 2 (hrs) | Week 3 (hrs) | Total Effort (hrs) | Defects Removed (Personal / Inspection) |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| Pir Ahmed Shah | `24P-3000` | 14.5 | 16.0 | 15.5 | **46.0** | 2 (`DEF-002`, `DEF-004`) |
| Muhammed Maaz | `24P-3032` | 14.0 | 16.5 | 14.5 | **45.0** | 2 (`DEF-003`, `INS1-04`) |
| Muhammad Muzammil Ayan | `24-3044` | 13.5 | 15.5 | 16.0 | **45.0** | 1 (`DEF-005`) + `DEF-001` verification |
| **Team Total** | — | **42.0** | **48.0** | **46.0** | **136.0** | **5 Tracked Defects (100% Resolved)** |

### Weekly Retrospectives & Measurable Process Improvement
- **Week 1 Retrospective (`v0.1-alpha`):** We discovered two latent issues early: (1) a placeholder BCrypt hash in `V2__seed_demo_data.sql` (`DEF-001`), and (2) an unchecked `Path.getParent()` call in the salvaged `LegacyZipExtractor` (`DEF-002`). **Improvement Action Applied in Week 2:** Enabled `spotbugs-maven-plugin` and `maven-checkstyle-plugin` inside the `verify` lifecycle phase and added an explicit null-safety guard item to all three PSP checklists.
- **Week 2 Retrospective (`v0.2-beta`):** Adding the `open-in-view: false` JPA configuration initially caused SpotBugs `RV_RETURN_VALUE_IGNORED_NO_SIDE_EFFECT` warnings when priming lazy getters (`DEF-004`). **Improvement Action Applied in Week 3:** Standardized on `@Transactional(readOnly = true)` + `Hibernate.initialize(...)` across all service and reporting classes, eliminating all lazy-loading warnings in `v1.0` and `v1.1`.
- **Week 3 Retrospective (`v1.0` → `v1.1`):** Checkstyle caught one 145-character line in `HtmlReportService` (`DEF-005`), fixed immediately. `CR-001` (CSV/JSON export) was delivered with **zero** post-commit defects, demonstrating measurable improvement from Week 1 to Week 3.

## 1.6 Tools and Technology Stack
| Category | Technology / Tool | Version | Purpose in SpecTest Web |
| :--- | :--- | :--- | :--- |
| **Runtime & Build** | OpenJDK 21 LTS, Maven Wrapper (`mvnw`) | JDK 21 / Maven 3.9.9 | Portable compilation (`--release 21`) and reproducible builds without host Maven installation |
| **Application Framework** | Spring Boot (Web, Thymeleaf, Security, Validation, Data JPA) | 3.4.2 | Modular Monolith web MVC, BCrypt auth, CSRF, bean validation, ORM repositories |
| **Database & Migrations** | PostgreSQL 16, Flyway, H2 (PostgreSQL mode) | PG 16 / Flyway 10 / H2 2.3 | Production persistence, versioned SQL migrations (`V1`–`V3`), fast in-memory integration tests |
| **Static Analysis & PBT** | JavaParser Symbol Solver, `jqwik`, JUnit 5, Mockito | 3.26.2 / 1.9.2 / 5.11 | Java 21 AST method discovery, property-based test generation, unit/MockMvc testing |
| **Code Quality & CI** | Checkstyle, SpotBugs, JaCoCo, GitHub Actions | 3.6.0 / 4.8.6.6 / 0.8.12 | Automated style enforcement, static bug detection, coverage reporting, CI verification |
| **Deployment & Sandbox** | Docker Engine, Docker Compose v2, Nginx Alpine, Bash | Docker 24+ / Nginx Alpine | Isolated non-root test execution (`--network=none`), HTTPS reverse proxy, SHA-256 backups |

---

# Chapter 2: Requirements

## 2.1 Rapid Elicitation Methodology
To establish a grounded, realistic baseline within Days 1–2 of the 3-week schedule, the team executed four rapid elicitation activities:
1. **Peer Developer Interviews (3 Java Students):** Interviewees confirmed that while they understood JUnit 5 assertions, they rarely wrote `jqwik` tests because setting up `@ForAll` constraints and edge-case ranges was tedious. They strongly preferred a browser workflow where requirements stay visibly linked to test outcomes.
2. **PBT & Security Literature Review:** Reviewed `jqwik` annotation constraints (`@IntRange`, `@LongRange`, `@DoubleRange`, `@StringLength`, `@AlphaChars`) and OWASP guidelines for Zip-Slip path traversal, XXE injection in XML parsers, and Docker container hardening (`--network=none`, `--cap-drop=ALL`, non-root UID).
3. **Instructor Scope Confirmation:** Confirmed that compressing the 14-week vision into 7 pages, 7 database tables, 3 property templates, and a Modular Monolith with `@Async` Docker execution satisfied 100% of SCD syllabus requirements.
4. **Prototyping Risk Spikes:** Validated Flyway + H2 PostgreSQL compatibility mode and `LegacyZipExtractor` Zip-Slip blocking during Inception so requirements were grounded in verifiable technical constraints.

## 2.2 Domain Model (7 Core Entities)
SpecTest Web's domain model is normalized to Third Normal Form (3NF) across 7 core entities (`app_user`, `workspace`, `requirement`, `invariant`, `generated_test`, `test_run`, and `test_result`). Every generated test and execution result maintains full foreign-key traceability back to its originating invariant, requirement, workspace snapshot hash, and owning user.

```mermaid
erDiagram
    APP_USER ||--o{ WORKSPACE : owns
    APP_USER ||--o{ INVARIANT : reviews
    WORKSPACE ||--o{ REQUIREMENT : contains
    WORKSPACE ||--o{ TEST_RUN : executes
    REQUIREMENT ||--o{ INVARIANT : defines
    INVARIANT ||--o{ GENERATED_TEST : materializes
    TEST_RUN ||--o{ TEST_RESULT : captures
    INVARIANT ||--o{ TEST_RESULT : links

    APP_USER {
        bigint user_id PK
        varchar email UK
        varchar display_name
        varchar password_hash
        varchar role
        boolean active
        timestamp created_at
    }
    WORKSPACE {
        bigint workspace_id PK
        bigint owner_id FK
        varchar name
        varchar root_path
        varchar source_hash
        varchar state
        boolean shared_demo
        timestamp created_at
    }
    REQUIREMENT {
        bigint req_id PK
        bigint workspace_id FK
        varchar external_key
        varchar title
        text statement
        varchar target_class
        varchar target_method
        timestamp created_at
    }
    INVARIANT {
        bigint inv_id PK
        bigint req_id FK
        varchar property_type
        text config_json
        text rationale
        varchar status
        bigint reviewed_by FK
        timestamp created_at
    }
    GENERATED_TEST {
        bigint gen_id PK
        bigint inv_id FK
        varchar relative_path
        varchar template_version
        varchar compile_status
        timestamp created_at
    }
    TEST_RUN {
        bigint run_id PK
        bigint workspace_id FK
        varchar run_type
        int sample_count
        varchar status
        timestamp started_at
        timestamp completed_at
    }
    TEST_RESULT {
        bigint result_id PK
        bigint run_id FK
        bigint inv_id FK
        varchar test_name
        varchar outcome
        bigint duration_ms
        text failure_message
    }
```

## 2.3 Detailed Use Case Specifications (`UC-01` to `UC-08`)

### UC-01: Register & Sign In
- **Actor:** Unauthenticated User / Admin
- **Preconditions:** Application is running; user has a valid email address.
- **Main Flow:** (1) User navigates to `/register`, enters email, display name, and password (`>= 10` characters). (2) `UserService.registerUser` validates inputs, checks email uniqueness, hashes the password with `BCryptPasswordEncoder(10)`, and persists the `AppUser` with role `USER`. (3) User signs in at `/login`; Spring Security establishes an authenticated session and redirects to `/dashboard`.
- **Exception Flows:** Password `< 10` chars or duplicate email returns a safe inline `ValidationException` message; disabled accounts (`active = false`) are rejected by `CustomUserDetailsService`.

### UC-02: Import Single-Module Java 21 Maven Project
- **Actor:** Authenticated `USER` or `ADMIN`
- **Preconditions:** User is signed in and has a single-module Java 21 Maven project ZIP (`<= 25 MB`).
- **Main Flow:** (1) User enters workspace name and uploads `.zip` on `/dashboard`. (2) `SafeZipImportService` validates size (`<= 25 MB`), computes the SHA-256 hash, delegates extraction to `LegacyZipExtractor` (blocking Zip-Slip `../`, `> 2,000` entries, or `> 100 MB` extracted), and locates `pom.xml`. (3) `JavaAstInventoryService` parses `src/main/java` with JavaParser (Java 21 language level) and marks workspace `PARSED`.
- **Exception Flows:** Malicious Zip-Slip entry, missing `pom.xml`, or oversized archive aborts import with a safe validation error; Java syntax errors mark workspace `ERROR` and report the offending file and line number without crashing.

### UC-03: Manage Functional Requirements
- **Actor:** Workspace Owner or `ADMIN`
- **Preconditions:** Workspace exists and is owned by the user (non-owners of Shared Demo have read-only access).
- **Main Flow:** (1) User selects an eligible public method from the AST inventory on `/workspaces/{id}` and enters a title and statement. (2) `RequirementService` assigns the next non-reused sequential key (`REQ-001`, `REQ-002`, ...) and persists the requirement. (3) User may edit or delete requirements on `/requirements/{reqId}`.

### UC-04: Propose or Author Candidate Invariants
- **Actor:** Workspace Owner (`USER` / `ADMIN`), Optional External LLM API
- **Main Flow (LLM Path):** (1) On `/requirements/{reqId}`, the UI renders the exact outbound JSON consent preview (`externalKey`, `title`, `statement`, `targetClass`, `methodSignature`). (2) User checks `consentConfirmed` and submits. (3) `LlmProposalOrchestrator` invokes `OpenAiCompatibleLlmAdapter` (HTTPS only, 45s timeout, up to 2 retries, strict JSON schema validation). Valid templates save as `DRAFT`; unsupported templates save as `MANUAL_ONLY`.
- **Alternate Flow (Offline / Fallback):** If `SPECTEST_LLM_API_KEY` is blank or the LLM times out/returns invalid JSON, the system displays a safe fallback notice and the user creates invariants directly via the Manual Invariant form.

### UC-05: Human-in-the-Loop Invariant Review
- **Actor:** Workspace Owner or `ADMIN`
- **Main Flow:** User inspects each `DRAFT` invariant's `propertyType`, `configJson`, and `rationale`, and clicks **Approve** (`APPROVED`) or **Reject** (`REJECTED`). `InvariantService.reviewInvariant` records `reviewedBy` and prevents non-executable `MANUAL_ONLY` invariants from entering code generation.

### UC-06: Generate `jqwik` Tests & Execute in Docker Sandbox
- **Actor:** Workspace Owner (`USER` / `ADMIN`), Docker Engine
- **Main Flow:** (1) User opens `/workspaces/{id}/runs`, selects `BASELINE` or `GENERATED` and `sampleCount` (`10`–`500`, default `100`), and clicks **Trigger Run**. (2) For `GENERATED` runs, `TestGenerationService` invokes the matching `PropertyTemplateStrategy` for every `APPROVED` invariant and writes generated `.java` test files into a separate staging directory so `<workspaceRoot>` remains immutable. (3) `TestRunService` persists the `TestRun` (`QUEUED`) and dispatches `SandboxAsyncRunner.executeRunAsync(runId)` on the bounded 2-thread `@Async` pool. (4) `DockerSandboxFacade` copies the snapshot to a temporary sandbox directory, overlays staged tests, runs `docker run --rm --network=none --user 1000:1000 --cap-drop=ALL --cpus=1 --memory=1g ... mvn -B test` with a 60s timeout, and parses `target/surefire-reports/TEST-*.xml` via `SurefireXmlParser`.

### UC-07: View Results & Export Verification Reports
- **Actor:** Accessible Workspace User (`USER` / `ADMIN`)
- **Main Flow:** User opens `/runs/{runId}` to inspect summary counters (`PASSED`, `FAILED`, `ERROR`, `SKIPPED`, `TIMED_OUT`) and per-test failure messages/counterexamples, and downloads the self-contained HTML report (`v1.0`), RFC 4180 CSV (`v1.1` `CR-001`), or structured JSON (`v1.1` `CR-001`).

### UC-08: Administer Users & Verify Backups
- **Actor:** `ADMIN`
- **Main Flow:** Admin opens `/admin` to enable/disable user accounts (blocked from disabling their own active admin account), inspect LLM endpoint/model/configured-boolean status (never displaying the API key), and verify backup/restore readiness.

## 2.4 Functional Requirements (`FR-01` to `FR-13`)
| ID | Functional Requirement Specification | Priority | Verification |
| :--- | :--- | :---: | :---: |
| **FR-01** | **Accounts & Authentication:** Users shall register, sign in, and sign out; passwords `>= 10` characters stored with BCrypt strength 10; seeded demo accounts verified by `V3__fix_demo_passwords.sql`. | MUST | Automated Test |
| **FR-02** | **Role-Based Access Control:** Enforce `USER` and `ADMIN` roles; private workspaces accessible only to owner or `ADMIN`; shared demo workspace readable by all users but non-mutable by non-owners. | MUST | Automated Test |
| **FR-03** | **Safe Maven ZIP Import:** Upload single-module Java 21 Maven ZIP (`<= 25 MB`, `<= 100 MB` extracted, `<= 2,000` entries); block Zip-Slip traversal; validate `pom.xml`; compute and persist SHA-256 hash. | MUST | Automated Test |
| **FR-04** | **Java 21 AST Inventory:** Parse `src/main/java` using JavaParser (Java 21) to list public classes and eligible public methods (primitives `int`, `long`, `double`, `boolean` and `String`); report syntax errors with file/line gracefully. | MUST | Automated Test |
| **FR-05** | **Requirement CRUD:** Create, edit, and delete functional requirements with non-reused sequential keys (`REQ-001`, `REQ-002`, ...) bound to a target class and method signature. | MUST | Automated Test |
| **FR-06** | **Optional HTTPS LLM Proposal with Consent:** Display exact outbound JSON payload for explicit user confirmation (`consentConfirmed=true`) prior to calling HTTPS LLM API; enforce 45s timeout, 2 retries, strict JSON schema, and automatic manual fallback. | MUST | Automated Test |
| **FR-07** | **Manual Invariant & Human Review:** Support offline manual invariant creation and explicit human review transitions (`DRAFT` → `APPROVED` / `REJECTED` / `MANUAL_ONLY`) with `reviewed_by` audit link. | MUST | Automated Test |
| **FR-08** | **Deterministic `jqwik` Generation:** Generate compilable JUnit 5 / `jqwik` tests for the 3 supported templates (`NON_NULL_RETURN`, `NUMERIC_RANGE`, `EXCEPTION_ON_INVALID_INPUT`) with configurable `sampleCount` (`10`–`500`, default `100`); exclude `MANUAL_ONLY`. | MUST | Automated Test |
| **FR-09** | **Immutable Snapshot Staging:** Stage generated test files outside `<workspaceRoot>` so baseline snapshots remain immutable and verifiable against `source_hash`. | MUST | Automated Test |
| **FR-10** | **Isolated Docker Sandbox Execution:** Execute `BASELINE` and `GENERATED` Maven test runs asynchronously (`@Async`, max 2 threads) inside ephemeral Docker containers (`--network=none`, `--user 1000:1000`, `--cap-drop=ALL`, 1 CPU, 1 GB RAM, 60s timeout). | MUST | Test / Inspection |
| **FR-11** | **XXE-Safe Surefire Parsing & History:** Parse `TEST-*.xml` with `disallow-doctype-decl=true`, classify outcomes (`PASSED`, `FAILED`, `ERROR`, `SKIPPED`, `TIMED_OUT`), and persist execution history in PostgreSQL. | MUST | Automated Test |
| **FR-12** | **Self-Contained HTML Report Export (`v1.0`):** Export an XSS-escaped, self-contained HTML5 report containing workspace SHA-256 hash, requirements, approved invariants, and test results. | MUST | Test / Demo |
| **FR-13** | **CSV/JSON Export (`CR-001`, `v1.1`) & Admin/Backup:** Export run results as RFC 4180 CSV and structured JSON; provide Admin user management and SHA-256 verified `backup.sh` / `restore.sh` scripts. | SHOULD / MUST | Test / Demo |

## 2.5 Non-Functional Requirements (`NFR-01` to `NFR-06`)
| ID | Quality Category | Measurable Target & Enforcement Mechanism |
| :--- | :--- | :--- |
| **NFR-01** | **Sandbox Security** | Zero host execution of uploaded code. `DockerCommandBuilder` builds `List<String>` argument arrays (never `sh -c`) with `--network=none`, `--user 1000:1000`, `--cap-drop=ALL`, `--cpus=1`, `--memory=1g`, and 60s timeout. |
| **NFR-02** | **Secret Isolation** | `SPECTEST_LLM_API_KEY` read solely from environment variable; redacted from all logs/exceptions; never persisted in PostgreSQL, rendered in Thymeleaf views, or written to reports. |
| **NFR-03** | **Web Security** | HTTPS TLS 1.2/1.3 via Nginx, BCrypt(10) password hashing, Spring Security CSRF tokens on all POST forms, parameterized JPA queries, Thymeleaf + `HtmlUtils.htmlEscape` XSS encoding. |
| **NFR-04** | **Reliability & Fault Tolerance** | `@Transactional` DB writes, `open-in-view: false`, `GlobalExceptionHandler` hiding raw stack traces (`server.error.include-stacktrace: never`), XXE-hardened XML parsing, LLM 45s timeout + 2 retries + manual fallback. |
| **NFR-05** | **Performance & Concurrency** | ZIP import and AST scan complete in `<= 30s` on reference fixtures; bounded `@Async` thread pool (max 2 concurrent sandbox runs) prevents host CPU/RAM exhaustion. |
| **NFR-06** | **Maintainability & Quality Gates** | 10-package Modular Monolith, 0 Checkstyle violations, 0 non-`EI` SpotBugs defects, `>= 65%` JaCoCo coverage on core business logic (achieved **82.21% instruction / 81.57% line**). |

## 2.6 Requirements Traceability Matrix
| Req ID | Use Case | Primary Implementing Classes | Verifying Automated Test Suite(s) |
| :--- | :--- | :--- | :--- |
| **FR-01** | UC-01 | `SecurityConfig`, `CustomUserDetailsService`, `UserService`, `AuthController`, `V3__fix_demo_passwords.sql` | `UserServiceTest`, `AuthControllerTest` |
| **FR-02** | UC-01, UC-08 | `SecurityConfig`, `WorkspaceService`, `AdminController`, `GlobalExceptionHandler` | `WorkspaceServiceTest`, `AdminControllerTest`, `WorkspaceFlowIntegrationTest`, `TestRunControllerTest` |
| **FR-03** | UC-02 | `LegacyZipExtractor`, `SafeZipImportService` | `LegacyZipExtractorCharacterizationTest`, `SafeZipImportServiceTest`, `WorkspaceServiceTest` |
| **FR-04** | UC-02 | `JavaAstInventoryService` | `JavaAstInventoryServiceTest`, `WorkspaceServiceTest` |
| **FR-05** | UC-03 | `RequirementService`, `WorkspaceController`, `RequirementController` | `RequirementServiceTest`, `WorkspaceFlowIntegrationTest` |
| **FR-06** | UC-04 | `LlmClient`, `OpenAiCompatibleLlmAdapter`, `JdkLlmHttpTransport`, `LlmProposalOrchestrator` | `OpenAiCompatibleLlmAdapterTest`, `WorkspaceFlowIntegrationTest` |
| **FR-07** | UC-04, UC-05 | `InvariantService`, `RequirementController` | `InvariantServiceTest`, `WorkspaceFlowIntegrationTest` |
| **FR-08** | UC-06 | `PropertyTemplateStrategy`, `AbstractPropertyStrategy`, 3 concrete strategies, `TestGenerationService` | `PropertyTemplateStrategyTest`, `TestGenerationServiceTest` |
| **FR-09** | UC-06 | `TestGenerationService`, `DockerSandboxFacade` | `TestGenerationServiceTest`, `DockerSandboxFacadeTest` |
| **FR-10** | UC-06 | `AsyncExecutionConfig`, `SandboxAsyncRunner`, `DockerCommandBuilder`, `DockerSandboxFacade`, `TestRunService` | `DockerSandboxFacadeTest`, `TestRunServiceTest` |
| **FR-11** | UC-06, UC-07 | `SurefireXmlParser`, `TestRunService` | `SurefireXmlParserTest`, `TestRunServiceTest` |
| **FR-12** | UC-07 | `HtmlReportService`, `TestRunController` | `HtmlReportServiceTest`, `WorkspaceFlowIntegrationTest` |
| **FR-13** | UC-07, UC-08 | `CsvReportService`, `JsonReportService`, `TestRunController`, `AdminController`, `backup.sh`, `restore.sh` | `CsvReportServiceTest`, `JsonReportServiceTest`, `TestRunControllerTest`, `bash -n` |

---

# Chapter 3: Design

## 3.1 Object-Oriented Design Principles & Patterns
To keep a 7,671-LOC Spring Boot application clean, testable without live external services, and easy to evolve for `CR-001`, we applied SOLID principles and four well-defined design patterns:

1. **Strategy Pattern (`com.spectest.web.generation`):**
   - *Problem:* Each property template (`NON_NULL_RETURN`, `NUMERIC_RANGE`, `EXCEPTION_ON_INVALID_INPUT`) requires distinct JSON configuration validation rules and `jqwik` assertion generation, while sharing common Java class/package/import rendering.
   - *Design:* `PropertyTemplateStrategy` defines `supportedType()`, `validateConfig(String, MethodSignature)`, and `generateTestClassSource(GeneratedTestContext)`. `AbstractPropertyStrategy` holds the shared rendering pipeline (`renderPropertyTestClass`, `buildTargetCall`, `formatValidParam`), and three concrete subclasses implement template-specific assertions. Adding a fourth template requires zero changes to `TestGenerationService` (Open/Closed Principle).
2. **Adapter Pattern (`com.spectest.web.ai`):**
   - *Problem:* External LLM providers expose vendor-specific HTTP JSON schemas and exhibit network timeouts and rate limits.
   - *Design:* Domain code depends solely on the `LlmClient` interface (`isConfigured`, `buildConsentPreview`, `proposeInvariants`). `OpenAiCompatibleLlmAdapter` translates between `ConsentPreview` / `LlmProposal` records and OpenAI Chat Completions JSON over an injectable `LlmHttpTransport` seam (`JdkLlmHttpTransport`), enabling 100% deterministic offline unit tests.
3. **Facade Pattern (`com.spectest.web.execution`):**
   - *Problem:* Running an untrusted Maven project safely requires copying the read-only snapshot, overlaying staged generated tests, assembling a hardened Docker CLI command, enforcing a 60-second wall-clock timeout, parsing Surefire XML files, and cleaning up temporary directories.
   - *Design:* `DockerSandboxFacade` exposes a single coarse-grained method `executeInSandbox(Workspace, RunType)` that orchestrates `DockerCommandBuilder`, `ProcessExecutor`, and `SurefireXmlParser`, shielding `SandboxAsyncRunner` and `TestRunService` from low-level OS/Docker mechanics.
4. **Repository Pattern (`com.spectest.web.persistence`):**
   - *Design:* Seven Spring Data JPA repository interfaces decouple domain services from PostgreSQL/H2 SQL dialects while keeping queries parameterized and type-safe.

## 3.2 UML Class Diagram
```mermaid
classDiagram
    class AppUser {
        +Long id
        +String email
        +String displayName
        +Role role
        +boolean active
    }
    class Workspace {
        +Long id
        +String name
        +String rootPath
        +String sourceHash
        +State state
        +boolean sharedDemo
    }
    class Requirement {
        +Long id
        +String externalKey
        +String title
        +String statement
        +String targetClass
        +String targetMethod
    }
    class Invariant {
        +Long id
        +PropertyType propertyType
        +String configJson
        +String rationale
        +Status status
    }
    class TestRun {
        +Long id
        +RunType runType
        +int sampleCount
        +Status status
    }
    class TestResult {
        +Long id
        +String testName
        +Outcome outcome
        +long durationMs
    }

    class LlmClient {
        <<interface>>
        +isConfigured() boolean
        +buildConsentPreview(Requirement, String) ConsentPreview
        +proposeInvariants(ConsentPreview) List~LlmProposal~
    }
    class OpenAiCompatibleLlmAdapter {
        -int timeoutSeconds
        -int maxRetries
        +proposeInvariants(ConsentPreview) List~LlmProposal~
    }
    class PropertyTemplateStrategy {
        <<interface>>
        +supportedType() PropertyType
        +validateConfig(String, MethodSignature) void
        +generateTestClassSource(GeneratedTestContext) String
    }
    class AbstractPropertyStrategy {
        <<abstract>>
        #renderPropertyTestClass(...) String
    }
    class NonNullReturnStrategy
    class NumericRangeStrategy
    class ExceptionOnInvalidInputStrategy
    class DockerSandboxFacade {
        +executeInSandbox(Workspace, RunType) SandboxOutcome
    }

    AppUser "1" --> "*" Workspace : owns
    Workspace "1" --> "*" Requirement : contains
    Requirement "1" --> "*" Invariant : specifies
    Workspace "1" --> "*" TestRun : executes
    TestRun "1" --> "*" TestResult : records
    LlmClient <|.. OpenAiCompatibleLlmAdapter
    PropertyTemplateStrategy <|.. AbstractPropertyStrategy
    AbstractPropertyStrategy <|-- NonNullReturnStrategy
    AbstractPropertyStrategy <|-- NumericRangeStrategy
    AbstractPropertyStrategy <|-- ExceptionOnInvalidInputStrategy
```

## 3.3 UML Sequence Diagram: LLM Proposal, Human Review & Sandboxed Execution
```mermaid
sequenceDiagram
    actor Dev as Developer
    participant Ctrl as RequirementController / TestRunController
    participant Orch as LlmProposalOrchestrator
    participant LLM as OpenAiCompatibleLlmAdapter
    participant InvSvc as InvariantService
    participant RunSvc as TestRunService
    participant GenSvc as TestGenerationService
    participant Async as SandboxAsyncRunner
    participant Sandbox as DockerSandboxFacade
    participant XML as SurefireXmlParser

    Dev->>Ctrl: POST /invariants/llm-propose (consentConfirmed=true)
    Ctrl->>Orch: proposeAndSave(reqId, sig, true)
    Orch->>LLM: proposeInvariants(consentPreview)
    alt LLM HTTPS Success
        LLM-->>Orch: List<LlmProposal>
        Orch->>InvSvc: saveLlmProposal(...) -> DRAFT / MANUAL_ONLY
    else LLM Unconfigured / Timeout / Invalid JSON
        LLM-->>Orch: throws LlmIntegrationException
        Orch-->>Ctrl: fallbackToManual=true (safe message)
    end

    Dev->>Ctrl: POST /invariants/{id}/review (APPROVED)
    Ctrl->>InvSvc: reviewInvariant(id, APPROVED)

    Dev->>Ctrl: POST /workspaces/{id}/runs (GENERATED, sampleCount=100)
    Ctrl->>RunSvc: triggerRun(...)
    RunSvc->>GenSvc: generateForWorkspace(...)
    GenSvc-->>RunSvc: List<GeneratedTest> (staged outside snapshot)
    RunSvc->>Async: executeRunAsync(runId)
    RunSvc-->>Ctrl: redirect /runs/{runId} (QUEUED)

    Async->>Sandbox: executeInSandbox(workspace, GENERATED)
    Sandbox->>Sandbox: copy snapshot + overlay staged tests + docker run --network=none
    Sandbox->>XML: parseReports(target/surefire-reports)
    XML-->>Sandbox: List<ParsedTestResult>
    Sandbox-->>Async: SandboxOutcome(COMPLETED)
    Async->>Async: persist TestResult rows & update TestRun
```

## 3.4 UML Activity Diagram: End-to-End Verification Workflow
```mermaid
flowchart TD
    Start([Developer Signs In]) --> Upload[Upload Single-Module Maven ZIP]
    Upload --> ValidateZip{Valid ZIP, No Zip-Slip, pom.xml present?}
    ValidateZip -- No --> ErrZip[Show Safe Validation Error] --> Upload
    ValidateZip -- Yes --> ParseAst[JavaParser Java 21 AST Scan]
    ParseAst --> AstOk{Syntax Valid?}
    AstOk -- No --> StateErr[Mark Workspace ERROR + Show File/Line]
    AstOk -- Yes --> CreateReq[Create Requirement Linked to Target Method]
    CreateReq --> Mode{Choose Invariant Authoring Path}
    Mode -- Manual --> ManualInv[Create Manual Invariant]
    Mode -- LLM --> Consent{Explicit User Consent Confirmed?}
    Consent -- No --> RejectConsent[Reject Request]
    Consent -- Yes --> CallLlm[HTTPS Call to LLM Adapter]
    CallLlm --> LlmOk{Valid Proposals?}
    LlmOk -- No --> ManualInv
    LlmOk -- Yes --> Review[Human-in-the-Loop Review: Approve / Reject]
    ManualInv --> Review
    Review --> TriggerRun[Queue BASELINE or GENERATED Sandbox Run]
    TriggerRun --> Docker[Run mvn test inside Isolated Docker Container]
    Docker --> ParseXml[XXE-Safe Surefire XML Parse]
    ParseXml --> Export[View Outcomes & Export HTML / CSV / JSON Report]
    Export --> End([Done])
```

## 3.5 Supported Property-Based Test Templates
| Template ID (`PropertyType`) | Behavioral Semantics | Supported Parameter Types | Generated `jqwik` Assertion |
| :--- | :--- | :--- | :--- |
| **`NON_NULL_RETURN`** | Target method never returns `null` for valid generated inputs. | `int`, `long`, `double`, `boolean`, `String` | `Assertions.assertNotNull(targetCall);` |
| **`NUMERIC_RANGE`** | Numeric return value lies within inclusive bounds `[min, max]`. | `int`, `long`, `double` (bounded `@IntRange`/`@LongRange`/`@DoubleRange`) | `Assertions.assertTrue(res >= min && res <= max);` |
| **`EXCEPTION_ON_INVALID_INPUT`** | Target method throws an allowlisted exception class on invalid generated inputs (e.g., negative integers or blank strings). | Invalid ranges targeting `targetParamIndex` or `targetParamName` | `Assertions.assertThrows(ExpectedEx.class, () -> targetCall);` |
| **`MANUAL_ONLY`** | Non-executable specification captured for human documentation only. | Any | Excluded from `TestGenerationService` |

## 3.6 UI Wireframes and 7-Screen Design Specification
Every screen uses responsive Bootstrap 5 layouts backed by a shared Thymeleaf fragment (`layout.html`) and local `app.css` fallback so pages remain clean even offline:
1. **Authentication Screens (`/login` and `/register`):** Centered card with email, display name (register), password (`>= 10` chars), hidden Spring Security CSRF token, and clean alert banners (`?error`, `?logout`, `?registered`).
2. **Dashboard (`/dashboard`):** Two-column responsive grid. Left panel lists accessible workspaces (`name`, truncated SHA-256 `sourceHash`, `state` badge, `Shared Demo`/`Private` badge, Open and Runs buttons); right panel provides the multipart ZIP upload form (`<= 25 MB`).
3. **Workspace Detail (`/workspaces/{id}`):** Top metadata header (`sourceHash`, `state`, `Test Runs`, `Rescan AST`, `Delete`); left panel renders discovered Java 21 public classes and eligible method signatures; right panel lists numbered requirements (`REQ-001`, ...) and the Add Requirement form.
4. **Requirement Detail (`/requirements/{reqId}`):** Left column shows requirement details, inline edit/delete controls, and the **AI Invariant Proposal Consent Panel** rendering the exact outbound JSON preview with a mandatory `consentConfirmed` checkbox; right column lists invariants with status badges (`DRAFT`, `APPROVED`, `REJECTED`, `MANUAL_ONLY`), Approve/Reject/Delete buttons, and the Manual Invariant authoring form.
5. **Test Runs (`/workspaces/{id}/runs`):** Left card triggers `BASELINE` or `GENERATED` sandbox runs with configurable `sampleCount` (`10`–`500`, default `100`); right table displays execution history with color-coded status badges and meta-refresh polling while runs are `QUEUED` or `RUNNING`.
6. **Run Detail (`/runs/{runId}`):** Header bar with run metadata, status badge, and export controls (**Download HTML Report**, **Download CSV**, **Download JSON**); 5-card outcome summary (`Passed`, `Failed`, `Error`, `Skipped`, `Timed Out`); detailed per-test results table linking counterexample failure messages to invariant IDs.
7. **Admin Panel (`/admin`):** Top cards display LLM endpoint, model, and boolean configured status (never exposing `SPECTEST_LLM_API_KEY`) plus backup/restore verification guidance; bottom table manages all users (`role`, `active` badge, enable/disable toggle with self-deactivation guard).

## 3.7 OO Design Refinement Toward Code (Analysis → Implementation)
During Construction, our initial analysis classes were systematically refined to eliminate coupling, improve testability, and satisfy static analysis gates:
- **Refinement 1 (Transport Seam in `ai`):** Analysis initially placed `java.net.http.HttpClient` calls directly inside `OpenAiCompatibleLlmAdapter`. During implementation we extracted `LlmHttpTransport` (`JdkLlmHttpTransport`), enabling pure Mockito unit tests for 45s timeouts, 2x retry backoff, and secret redaction without external network traffic.
- **Refinement 2 (Process Seam & Command Builder in `execution`):** Analysis combined process spawning and Docker argument construction inside `DockerSandboxFacade`. We refined this into `ProcessExecutor` (`SystemProcessExecutor`) + `DockerCommandBuilder` + `DockerSandboxFacade`, allowing unit tests to assert exact `--network=none`, `--cap-drop=ALL`, and timeout handling without requiring a host Docker daemon.
- **Refinement 3 (Abstract Strategy Base in `generation`):** Analysis modeled three independent strategy classes. During Refactor #4 (`4c90db1`), we introduced `AbstractPropertyStrategy` via Pull Up Method to eliminate ~120 lines of duplicated `jqwik` source scaffolding.
- **Refinement 4 (Explicit Transaction Boundaries in `service` & `reporting`):** With `spring.jpa.open-in-view: false`, controllers cannot trigger lazy SQL queries during Thymeleaf rendering. We refined read methods in `WorkspaceService`, `TestRunService`, `HtmlReportService`, `CsvReportService`, and `JsonReportService` to use `@Transactional(readOnly = true)` with explicit `Hibernate.initialize(...)`.

---
# Chapter 4: Architecture

## 4.1 Architectural Drivers & Quality Attribute Scenarios
SpecTest Web's architecture is driven by five competing quality attributes weighted to reflect our 3-week delivery constraint and security-critical domain:
1. **3-Week Feasibility & Effort (Weight: 30%):** A 3-student team must build, test, inspect, and deploy the complete system within 21 days without spending half the schedule on distributed messaging or inter-service contracts.
2. **Sandbox & Application Security (Weight: 25%):** Uploaded student/third-party Java projects are untrusted code. Host execution is strictly prohibited; secrets must remain isolated; web endpoints must enforce CSRF, BCrypt, RBAC, and XXE protection.
3. **Modifiability for `CR-001` & Future Templates (Weight: 15%):** Post-baseline Change Request `CR-001` (adding CSV and JSON exports) and future property templates must be addable without modifying core persistence or execution engines.
4. **Testability (Weight: 15%):** Core business logic must achieve `>= 65%` JaCoCo coverage and run deterministically via `./mvnw clean verify` on any CI runner without live OpenAI keys, PostgreSQL servers, or host Docker daemons.
5. **Deployability (Weight: 15%):** The entire production stack must launch cleanly with a single `docker compose up -d --build` command behind Nginx TLS.

## 4.2 Candidate Architecture Evaluation
We evaluated three candidate architectures before committing to our final baseline:
- **Candidate A — Simple Layered Monolith:** Flat `controller -> service -> repository` layout running `mvn test` directly in a host subprocess. Fast to build, but fails Sandbox Security (`2/5`) and couples reporting/generation logic tightly (`2/5` modifiability).
- **Candidate B — Modular Monolith + `@Async` Docker Sandbox (Chosen):** Single Spring Boot 3.4 deployable organized into 10 strict feature/layer packages (`presentation`, `security`, `service`, `importer`, `parser`, `ai`, `generation`, `execution`, `reporting`, `persistence`), using a bounded 2-thread `@Async("sandboxTaskExecutor")` pool that delegates untrusted Maven builds to ephemeral `--network=none` Docker containers.
- **Candidate C — Microservices + Separate Sandbox Worker + Message Broker:** Separate web app, sandbox worker service, RabbitMQ/Kafka broker, and shared object storage. Strongest process isolation (`5/5`), but infeasible for 3 students in 3 weeks (`1/5` feasibility, `2/5` deployability).

| Quality Attribute | Weight | Candidate A: Simple Layered Monolith | Candidate B: Modular Monolith + `@Async` Docker (Chosen) | Candidate C: Microservices / Separate Worker |
| :--- | :---: | :---: | :---: | :---: |
| **3-Week Feasibility & Effort** | 30 | 5 (150) | **4 (120)** | 1 (30) |
| **Sandbox & Application Security** | 25 | 2 (50) | **4 (100)** | 5 (125) |
| **Modifiability (`CR-001`, Templates)** | 15 | 2 (30) | **4 (60)** | 5 (75) |
| **Testability (Offline CI)** | 15 | 3 (45) | **4 (60)** | 4 (60) |
| **Deployability (1 Compose Stack)** | 15 | 5 (75) | **5 (75)** | 2 (30) |
| **Weighted Total (Max 500)** | **100** | **350** | **415 (Selected)** | **320** |

## 4.3 Modular Monolith Component Architecture
```mermaid
flowchart LR
    UI["Thymeleaf + Bootstrap 5 (7 Screens)"] --> CTRL["presentation (MVC Controllers)"]
    CTRL --> SEC["security (BCrypt, RBAC, CSRF)"]
    CTRL --> SVC["service (Domain Rules & Validation)"]
    SVC --> IMP["importer (Salvaged ZIP + SHA-256)"]
    SVC --> AST["parser (JavaParser Java 21 AST)"]
    SVC --> AI["ai (Adapter: HTTPS LLM + Retry)"]
    SVC --> GEN["generation (Strategy: 3 jqwik Templates)"]
    SVC --> EXEC["execution (Facade: @Async Docker + Surefire)"]
    SVC --> REP["reporting (HTML v1.0 / CSV+JSON v1.1)"]
    SVC --> PERS["persistence (7 JPA Entities & Repos)"]
    PERS --> DB[("PostgreSQL 16 (Flyway V1-V3)")]
    EXEC --> DOCK["Docker Sandbox (--network=none, non-root)"]
```

### Package Dependency Rules
1. `presentation` depends only on `service`, `ai` (orchestrator/preview), `execution` (`TestRunService`), and `reporting`. Controllers never call JPA repositories or `ProcessBuilder` directly.
2. `generation`, `importer`, `parser`, and `reporting` have zero dependencies on `presentation` or `security`, allowing pure unit testing.
3. `execution` isolates all Docker CLI invocation behind `ProcessExecutor` and all XML parsing behind `SurefireXmlParser`.

## 4.4 Production Deployment Architecture
```mermaid
flowchart LR
    Browser[Developer Browser HTTPS :443] --> Nginx[Nginx Alpine Reverse Proxy TLS 1.2/1.3]
    Nginx -->|HTTP :8080| App[SpecTest Web Container Eclipse Temurin 21 JRE]
    App -->|JDBC :5432| PG[(PostgreSQL 16 Container)]
    App -->|Docker Socket| Sandbox[Ephemeral Maven 3.9.9 / JDK 21 Sandbox --network=none --cap-drop=ALL]
    App -->|HTTPS :443 Optional| LLM[External OpenAI-Compatible LLM API]
    App --- Vol[(spectest_workspaces Volume)]
    PG --- PgVol[(spectest_pgdata Volume)]
```

---

# Chapter 5: Implementation

## 5.1 Complete Package & Module Structure
As of release `v1.1`, `source/src/main/java/com/spectest/web/` contains **65 main Java files** organized cleanly across 10 packages (plus **20 test classes** in `source/src/test/java/` and **10 Thymeleaf templates** in `source/src/main/resources/templates/`):

| Package (`com.spectest.web.*`) | Key Classes | Architectural Responsibility |
| :--- | :--- | :--- |
| `security` | `SecurityConfig`, `CustomUserDetailsService` | Spring Security 6 filter chain, BCrypt(10), CSRF, `USER`/`ADMIN` authorization |
| `importer` | `LegacyZipExtractor`, `SafeZipImportService` | Salvaged ZIP extraction with Zip-Slip, entry-count & zip-bomb caps, `pom.xml` check, SHA-256 |
| `parser` | `JavaAstInventoryService` | JavaParser Java 21 scanning of `src/main/java` for public classes & eligible primitive/`String` methods |
| `service` | `UserService`, `WorkspaceService`, `RequirementService`, `InvariantService`, `SpecTestException` hierarchy | Business rules, workspace isolation (`getAccessibleWorkspace` vs `getOwnedOrAdminWorkspace`), input validation |
| `ai` | `LlmClient`, `OpenAiCompatibleLlmAdapter`, `JdkLlmHttpTransport`, `LlmProposalOrchestrator` | Consent preview JSON builder, HTTPS-only LLM calls, 45s timeout, 2 retries, schema validation, manual fallback |
| `generation` | `PropertyTemplateStrategy`, `AbstractPropertyStrategy`, `NonNullReturnStrategy`, `NumericRangeStrategy`, `ExceptionOnInvalidInputStrategy`, `TestGenerationService` | Deterministic `jqwik` test class generation for `APPROVED` invariants into separate staging directory |
| `execution` | `AsyncExecutionConfig`, `ProcessExecutor`, `DockerCommandBuilder`, `DockerSandboxFacade`, `SurefireXmlParser`, `SandboxAsyncRunner`, `TestRunService` | Bounded 2-thread `@Async` orchestration, hardened Docker CLI invocation, 60s timeout, XXE-safe XML parsing |
| `reporting` | `HtmlReportService`, `CsvReportService`, `JsonReportService` | Self-contained escaped HTML5 report (`v1.0`), RFC 4180 CSV & structured JSON exports (`v1.1` `CR-001`) |
| `persistence` | 7 JPA Entities + 7 Spring Data JPA Repositories | Normalized 7-table PostgreSQL persistence with `open-in-view: false` |
| `presentation` | `AuthController`, `DashboardController`, `WorkspaceController`, `RequirementController`, `TestRunController`, `AdminController`, `CurrentUserHelper`, `GlobalExceptionHandler` | Thin Spring MVC controllers mapping HTTP routes to Bootstrap 5 Thymeleaf views and file downloads |

## 5.2 Coding Standards & Static Analysis Gates
Every commit is validated by `source/checkstyle.xml` and `spotbugs-maven-plugin` during `./mvnw clean verify`:
- **Checkstyle Rules:** UTF-8 encoding, no tab characters (`FileTabCharacter`), maximum line length of 140 characters (`LineLength`), zero unused or redundant imports (`UnusedImports`, `RedundantImport`), mandatory braces on all control blocks (`NeedBraces`), no empty blocks (`EmptyBlock`), `EqualsHashCode`, and boolean simplification (`SimplifyBooleanExpression`, `SimplifyBooleanReturn`). Result at `v1.1`: **0 violations**.
- **SpotBugs Gate:** Runs at `Medium` threshold during `verify`. All null-dereference and ignored-return-value defects (`LegacyZipExtractor.java:50`, `UserService.java:77`, lazy-getter priming calls) were eliminated prior to release. Result at `v1.1`: **0 non-`EI` defects**.

## 5.3 Key Module Implementation Highlights

### 5.3.1 Hardened Docker CLI Builder (`DockerCommandBuilder.java`)
To guarantee **NFR-01 (Zero Host Execution & No Shell Injection)**, `DockerCommandBuilder` constructs an immutable `List<String>` argument array passed directly to `ProcessBuilder`—never invoking `sh -c`:

```java
public List<String> buildDockerRunCommand(Path sandboxDir) {
    String hostMount = sandboxDir.toAbsolutePath().normalize() + ":/workspace:rw";
    return List.of(
        "docker", "run", "--rm",
        "--network=none",
        "--user", "1000:1000",
        "--cap-drop=ALL",
        "--cpus=" + cpuLimit,
        "--memory=" + memoryLimit,
        "-v", hostMount,
        "-w", "/workspace",
        dockerImage,
        "mvn", "-B", "test"
    );
}
```

### 5.3.2 XXE-Hardened Surefire XML Parser (`SurefireXmlParser.java`)
Because `TEST-*.xml` reports are produced by untrusted Maven builds inside the sandbox, `SurefireXmlParser` disables all external DTDs, `DOCTYPE` declarations, XInclude, and entity expansion before classifying each `<testcase>` into `PASSED`, `FAILED`, `ERROR`, `SKIPPED`, or `TIMED_OUT`:

```java
DocumentBuilder createSecureDocumentBuilder() throws ParserConfigurationException {
    DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
    dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    dbf.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
    dbf.setXIncludeAware(false);
    dbf.setExpandEntityReferences(false);
    return dbf.newDocumentBuilder();
}
```

### 5.3.3 Optional HTTPS LLM Adapter with Consent Preview & Secret Redaction
`OpenAiCompatibleLlmAdapter` enforces strict privacy and resilience guarantees:
- **Consent Transparency:** `buildConsentPreview(Requirement, String)` serializes *only* the requirement key, title, statement, target class, and method signature into pretty-printed JSON displayed in the browser before submission.
- **HTTPS Enforcement & Bounded Retries:** `parseHttpsEndpoint` rejects non-`https://` URLs; `proposeInvariants` uses a 45-second timeout and up to 2 retries on transient I/O or 5xx responses.
- **Automatic Secret Redaction:** Any error message logged or returned to `LlmProposalOrchestrator` scrubs `SPECTEST_LLM_API_KEY`, and `AdminController` exposes only the boolean `llmConfigured` flag—never the key itself.

### 5.3.4 Deterministic `jqwik` Strategy Base (`AbstractPropertyStrategy.java`)
`AbstractPropertyStrategy` centralizes safe Java identifier sanitization, `@Property(tries = N)` annotation rendering, and parameter range formatting (`@IntRange`, `@LongRange`, `@DoubleRange`, `@StringLength`) across all three strategies:

```java
protected String buildTargetCall(JavaAstInventoryService.MethodSignature method) {
    String fqcn = method.className();
    String simpleClass = fqcn.contains(".") ? fqcn.substring(fqcn.lastIndexOf('.') + 1) : fqcn;
    String args = buildArgumentList(method.parameters().size());
    return method.isStatic()
        ? simpleClass + "." + method.methodName() + "(" + args + ")"
        : "new " + simpleClass + "()." + method.methodName() + "(" + args + ")";
}
```

### 5.3.5 RFC 4180 CSV Exporter (`CsvReportService.java` — `CR-001`)
Added in `v1.1`, `CsvReportService` runs inside `@Transactional(readOnly = true)` with `Hibernate.initialize(run.getWorkspace())` and strictly quotes fields containing commas, double quotes, CR, or LF:

```java
String escapeCsv(String raw) {
    if (raw == null) {
        return "";
    }
    boolean needsQuotes = raw.indexOf(',') >= 0
        || raw.indexOf('"') >= 0
        || raw.indexOf('\n') >= 0
        || raw.indexOf('\r') >= 0;
    if (!needsQuotes) {
        return raw;
    }
    return '"' + raw.replace("\"", "\"\"") + '"';
}
```

## 5.4 Defensive Input Validation, Exception Hierarchy & Fault Tolerance
Every public service entry point validates caller inputs before touching the filesystem, database, or external processes:

| Exception Class | HTTP Status (`GlobalExceptionHandler`) | Trigger Conditions & Fault-Tolerance Behaviour |
| :--- | :---: | :--- |
| `ValidationException` | `400 Bad Request` / Flash Error | Password `< 10` chars, duplicate email, empty/oversized ZIP (`> 25 MB`), Zip-Slip `../`, `> 2,000` entries, `> 100 MB` extracted, missing `pom.xml`, invalid `sampleCount` outside `[10, 500]`, malformed `config_json`, unconfirmed LLM consent. |
| `ResourceAccessException` / `AccessDeniedException` | `403 Forbidden` | Non-owner attempting to view/mutate/export a private workspace or mutate the read-only Shared Demo workspace; `USER` accessing `/admin/**`. |
| `LlmIntegrationException` | Handled by `LlmProposalOrchestrator` | Missing `SPECTEST_LLM_API_KEY`, non-HTTPS endpoint, 45s timeout after 2 retries, or invalid LLM JSON schema → gracefully sets `fallbackToManual = true` with safe guidance banner. |
| `SandboxExecutionException` | Handled by `SandboxAsyncRunner` | Docker process timeout (`> 60s` → `TIMED_OUT`), non-zero exit code (`FAILED`), or malformed/XXE Surefire XML → cleanly updates `TestRun` status in PostgreSQL without crashing the worker thread. |

---

# Chapter 6: Refactoring, Legacy Code and Evolution

## 6.1 Salvaging Legacy Code & Characterization Testing
To fulfill the SCD legacy code and salvaging requirement authentically, we salvaged a minimal pre-2018 Java 8 ZIP extraction utility (`LegacyZipExtractor.java`, adapted from an MIT-licensed teaching snippet) that originally extracted archive entries in a single monolithic loop without Zip-Slip path traversal checks, entry-count caps, or zip-bomb byte caps.

Following Michael Feathers' *Working Effectively with Legacy Code* methodology:
1. **Step 1 — Write Characterization Tests First (`LegacyZipExtractorCharacterizationTest`):** Locked down the baseline behavior for valid nested Maven archives (`pom.xml`, `src/A.java`) before altering internal structure.
2. **Step 2 — Add Security & Boundary Fault Tests:** Added tests asserting that `../evil.txt` throws `ValidationException` (Zip-Slip), `> maxEntries` throws `ValidationException`, and `> maxExtractedBytes` throws `ValidationException` (zip bomb).
3. **Step 3 — Refactor Safely Under Test Protection:** Applied Refactor #1 (`7e1ab72`) to resolve SpotBugs `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` on `resolvedPath.getParent()` while keeping all 4 characterization and fault tests green.

## 6.2 Six Documented Refactorings (Phase 2: `v0.1-alpha` → `v0.2-beta`)
Six distinct, behavior-preserving refactoring commits were recorded in Git prior to tagging `v0.2-beta`:

| # | Git Commit | Target File(s) | Refactoring Technique | Quality & Maintainability Impact |
| :---: | :---: | :--- | :--- | :--- |
| **#1** | `7e1ab72` | `LegacyZipExtractor.java` | **Extract Method + Null Guard** (`extractSingleEntry`, `ensureParentDirectory`) | Eliminated SpotBugs `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` at line 50; reduced cyclomatic complexity of `extract()`. |
| **#2** | `51378a2` | `SafeZipImportService.java` | **Extract Method** (`validateRawArchive`, `slugifyWorkspaceName`) + traversal guard | Separated raw upload validation and filesystem slug sanitization from SHA-256 hashing and extraction orchestration. |
| **#3** | `07b6dbb` | `JavaAstInventoryService.java` | **Extract Method** (`isEligibleClass`, `isEligibleMethod`, `toMethodSignature`, `normalizeTypeName`) | Reduced nesting depth inside `scanProject` from 6 levels to 2 and isolated Java 21 type normalization rules. |
| **#4** | `4c90db1` | `AbstractPropertyStrategy.java` + 3 strategy classes | **Pull Up Method** (`parseObject`, `renderPropertyTestClass`, `buildTargetCall`, `formatValidParam`) | Eliminated ~120 lines of duplicated `jqwik` test class boilerplate across `NonNullReturnStrategy`, `NumericRangeStrategy`, and `ExceptionOnInvalidInputStrategy`. |
| **#5** | `b947bab` | `DockerCommandBuilder.java`, `DockerSandboxFacade.java` | **Extract Class + Extract Method** (`DockerCommandBuilder`, `prepareSandboxCopy`) | Decoupled hardened Docker CLI array assembly from process execution and temporary workspace staging. |
| **#6** | `55bb7b0` | `SurefireXmlParser.java` | **Extract Method** (`createSecureDocumentBuilder`, `classifyTestCase`) | Isolated XXE-hardened DOM factory setup from `<testcase>` outcome classification (`PASSED`/`FAILED`/`ERROR`/`SKIPPED`/`TIMED_OUT`). |

### Representative Before / After Code Comparison (Refactor #1 — `7e1ab72`)
**Before (`v0.1-alpha`, SpotBugs flagged unchecked `getParent()`):**
```java
if (entry.isDirectory()) {
    Files.createDirectories(resolvedPath);
} else {
    Files.createDirectories(resolvedPath.getParent()); // SpotBugs NP_NULL_ON_SOME_PATH
    totalBytes = copyBounded(zis, resolvedPath, buffer, totalBytes);
}
```

**After (`7e1ab72`, Null-Safe Guard & Extracted Helper):**
```java
private long extractSingleEntry(ZipInputStream zis, ZipEntry entry,
        Path normalizedRoot, byte[] buffer, long currentTotal) throws IOException {
    Path resolvedPath = resolveSafeTarget(normalizedRoot, entry.getName());
    if (entry.isDirectory()) {
        Files.createDirectories(resolvedPath);
        return currentTotal;
    }
    ensureParentDirectory(resolvedPath);
    return copyBounded(zis, resolvedPath, buffer, currentTotal);
}

private void ensureParentDirectory(Path targetFile) throws IOException {
    Path parent = targetFile.getParent();
    if (parent != null) {
        Files.createDirectories(parent);
    }
}
```

## 6.3 Software Evolution: Change Request `CR-001` (`v1.0` → `v1.1`)
After baselining and tagging `v1.0`, the team executed a formal post-baseline **Perfective Maintenance** change request (`reviews/CR-001_Impact_Analysis.md`):
- **Change Request ID:** `CR-001`
- **Requirement:** Add RFC 4180 CSV (`GET /runs/{runId}/report.csv`) and structured JSON (`GET /runs/{runId}/report.json`) export capabilities for test run results directly on `run-detail.html`.
- **Impact Analysis:**
  - *Added:* `CsvReportService`, `JsonReportService`, `CsvReportServiceTest`, `JsonReportServiceTest`, `TestRunControllerTest`.
  - *Modified:* `TestRunController` (2 download endpoints with `Content-Disposition` and UTF-8 headers) and `run-detail.html` (2 download buttons).
  - *Unchanged (Zero Ripple Effect):* Database schema (`V1`–`V3`), JPA entities, `DockerSandboxFacade`, `JavaAstInventoryService`, `HtmlReportService`.
- **Risk Mitigation:** Both exporters delegate authorization to `TestRunService.getRun` / `getResults` (returning HTTP `403` for non-owners of private workspaces) and execute within `@Transactional(readOnly = true)` to avoid `LazyInitializationException`.

## 6.4 Release Evolution Metrics & Lehman's Laws Analysis
Measured directly from Git release tags across `source/src/`:

| Release Tag | Commit | Total Commits | Source Files | Main Java Files | Test Java Files | Total LOC (`.java/.html/.sql/.css/.yml`) | Milestone |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **`v0.1-alpha`** | `0959229` | 1 | 29 | 23 | 2 | **1,430** | Phase 1: Schema, security, salvaged ZIP importer |
| **`v0.2-beta`** | `2cc9b17` | 9 | 72 | 54 | 13 | **5,181** | Phase 2: AST, LLM, `jqwik`, Docker sandbox + 6 refactorings |
| **`v1.0`** | `7e2f6eb` | 10 | 96 | 63 | 17 | **7,174** | Phase 3: 7 Thymeleaf pages, HTML report, admin, deployment |
| **`v1.1`** | `e326f88` | 11 | 101 | 65 | 20 | **7,671** | Phase 4: `CR-001` CSV & JSON exports + regression tests |

### Observed Lehman's Laws of Software Evolution (6 Laws Analyzed)
1. **Law I — Continuing Change:** SpecTest Web had to adapt continuously across four tagged releases (`v0.1-alpha` → `v1.1`) to remain useful to developers—progressing from raw ZIP ingestion to AST/LLM/`jqwik`/Docker verification, a full browser UI, and finally machine-readable CSV/JSON exports (`CR-001`).
2. **Law II — Increasing Complexity:** Growing from `1,430` to `5,181` LOC in `v0.2-beta` introduced structural complexity across template generation, Docker staging, and XML parsing. Complexity was actively counteracted through 6 explicit refactorings (`7e1ab72`–`55bb7b0`).
3. **Law III — Self Regulation:** Weekly UP iteration boundaries and automated quality gates (Checkstyle, SpotBugs, JaCoCo, Surefire) regulated release cadence and prevented unverified feature accumulation.
4. **Law VI — Continuing Growth:** Functional capability expanded monotonically from 2 test suites (`v0.1-alpha`) to 13 (`v0.2-beta`), 17 (`v1.0`), and 20 (`v1.1`), adding 7 UI screens, 3 property templates, and 3 report formats without breaking earlier contracts.
5. **Law VII — Declining Quality (Unless Rigorously Maintained):** Latent issues such as the Phase 1 demo seed password mismatch (`DEF-001`) and salvaged legacy null-parent bug (`DEF-002`) demonstrated how quality degrades if unmaintained. `V3__fix_demo_passwords.sql`, SpotBugs gating, and `CR-001` regression tests kept quality high (`82.21%` core instruction coverage).
6. **Law VIII — Feedback System:** Feedback loops from formal inspections (`INS1`, `INS2`), SpotBugs/Checkstyle diagnostics, and `CR-001` impact analysis directly shaped architectural refinements in subsequent releases.

---
# Chapter 7: Testing and Reviews

## 7.1 Test Plan & Multi-Layer Verification Strategy
Our verification strategy combines four complementary test layers executed via a single reproducible Maven command (`JAVA_HOME=/usr/lib/jvm/java-1.21.0-openjdk-amd64 ./mvnw clean verify`):
1. **Characterization Tests:** Lock down salvaged `LegacyZipExtractor` behavior prior to refactoring.
2. **Unit & Boundary Tests:** Validate domain rules (`UserService`, `WorkspaceService`, `RequirementService`, `InvariantService`), Java 21 AST scanning (`JavaAstInventoryService`), all 3 `jqwik` strategies (`PropertyTemplateStrategyTest`), and HTML/CSV/JSON report formatting.
3. **Fault-Tolerance & Security Tests:** Explicitly inject Zip-Slip (`../evil.txt`), zip-bomb byte/entry overflows, malformed Java syntax, LLM timeouts/500s/secret leaks/missing consent, XXE `DOCTYPE` XML payloads, and Docker 60s timeouts/non-zero exits.
4. **End-to-End MockMvc Integration Tests:** Boot the full Spring Boot 3.4 context against H2 in PostgreSQL compatibility mode with Flyway migrations `V1`–`V3`, verifying BCrypt login, CSRF enforcement, `/admin/**` RBAC, private workspace `403` isolation, and full workspace-to-report user flows using mocked `ProcessExecutor` and `LlmClient`.

## 7.2 Complete Automated Test Suite Results (20 Suites, 45/45 Passing)
| # | Test Suite Class | Category | Tests Run | Failures / Errors | Elapsed |
| :---: | :--- | :--- | :---: | :---: | :---: |
| 1 | `LegacyZipExtractorCharacterizationTest` | Characterization + Fault | 4 | 0 / 0 | 0.010 s |
| 2 | `SafeZipImportServiceTest` | Unit + Security | 4 | 0 / 0 | 0.013 s |
| 3 | `UserServiceTest` | Integration (DB/BCrypt) | 4 | 0 / 0 | 0.279 s |
| 4 | `OpenAiCompatibleLlmAdapterTest` | Unit + Fault (Retry/Redact) | 4 | 0 / 0 | 1.053 s |
| 5 | `JavaAstInventoryServiceTest` | Unit + Fault (Syntax) | 3 | 0 / 0 | 0.542 s |
| 6 | `PropertyTemplateStrategyTest` | Unit (3 `jqwik` Strategies) | 3 | 0 / 0 | 0.019 s |
| 7 | `SurefireXmlParserTest` | Unit + Security (XXE) | 3 | 0 / 0 | 0.164 s |
| 8 | `WorkspaceServiceTest` | Integration (RBAC/Import) | 3 | 0 / 0 | 11.18 s |
| 9 | `DockerSandboxFacadeTest` | Unit + Fault (Timeout/CLI) | 2 | 0 / 0 | 0.072 s |
| 10 | `InvariantServiceTest` | Integration (Review Flow) | 2 | 0 / 0 | 0.081 s |
| 11 | `RequirementServiceTest` | Integration (Sequential Keys) | 2 | 0 / 0 | 0.138 s |
| 12 | `AuthControllerTest` | MockMvc (Login/CSRF) | 2 | 0 / 0 | 2.317 s |
| 13 | `TestRunServiceTest` | Integration (`@Async`/Run) | 2 | 0 / 0 | 2.978 s |
| 14 | `TestGenerationServiceTest` | Unit (Staging Isolation) | 1 | 0 / 0 | 0.072 s |
| 15 | `HtmlReportServiceTest` | Unit + Security (XSS) | 1 | 0 / 0 | 0.003 s |
| 16 | `CsvReportServiceTest` | Unit (`CR-001` RFC 4180) | 1 | 0 / 0 | 0.003 s |
| 17 | `JsonReportServiceTest` | Unit (`CR-001` Schema) | 1 | 0 / 0 | 0.015 s |
| 18 | `AdminControllerTest` | MockMvc (RBAC/Secret) | 1 | 0 / 0 | 0.072 s |
| 19 | `TestRunControllerTest` | MockMvc (`CR-001` Downloads) | 1 | 0 / 0 | 0.408 s |
| 20 | `WorkspaceFlowIntegrationTest` | End-to-End MockMvc Flow | 1 | 0 / 0 | 4.127 s |
| — | **Total (20 Suites)** | — | **45** | **0 / 0** | **PASSED** |

## 7.3 Per-Package JaCoCo Code Coverage Breakdown
Measured directly from `tests/reports/jacoco/jacoco.csv` produced during `./mvnw clean verify`:

| Package (`com.spectest.web.*`) | Instruction Coverage | Line Coverage | Method Coverage | Gate Status (`>= 65%`) |
| :--- | :---: | :---: | :---: | :---: |
| `com.spectest.web.reporting` | 961 / 995 (**96.6%**) | 185 / 189 (**97.9%**) | 24 / 26 (**92.3%**) | Exceeds |
| `com.spectest.web.persistence` | 539 / 569 (**94.7%**) | 167 / 177 (**94.4%**) | 94 / 104 (**90.4%**) | Exceeds |
| `com.spectest.web.security` | 117 / 125 (**93.6%**) | 27 / 27 (**100.0%**) | 8 / 9 (**88.9%**) | Exceeds |
| `com.spectest.web.importer` | 388 / 425 (**91.3%**) | 80 / 89 (**89.9%**) | 16 / 16 (**100.0%**) | Exceeds |
| `com.spectest.web.parser` | 467 / 529 (**88.3%**) | 86 / 95 (**90.5%**) | 21 / 21 (**100.0%**) | Exceeds |
| `com.spectest.web.execution` | 1,176 / 1,464 (**80.3%**) | 241 / 313 (**77.0%**) | 41 / 49 (**83.7%**) | Exceeds |
| `com.spectest.web.ai` | 700 / 874 (**80.1%**) | 138 / 180 (**76.7%**) | 19 / 20 (**95.0%**) | Exceeds |
| `com.spectest.web.generation` | 1,265 / 1,604 (**78.9%**) | 253 / 324 (**78.1%**) | 42 / 42 (**100.0%**) | Exceeds |
| `com.spectest.web.service` | 936 / 1,277 (**73.3%**) | 221 / 286 (**77.3%**) | 37 / 61 (**60.7%**) | Exceeds |
| `com.spectest.web.presentation` | 859 / 1,393 (**61.7%**) | 178 / 289 (**61.6%**) | 32 / 46 (**69.6%**) | Controller layer |
| **Core Business Logic Aggregate** | **82.21%** | **81.57%** | — | **PASSED (`>= 65%`)** |
| **Overall Project Aggregate** | **80.01%** | — | — | **PASSED (`>= 65%`)** |

## 7.4 Peer Reviews: Architecture Walkthrough & Two Formal Code Inspections

### 7.4.1 Architecture Design Walkthrough (Week 1)
- **Participants:** Pir Ahmed Shah (`24P-3000`), Muhammed Maaz (`24P-3032`), Muhammad Muzammil Ayan (`24-3044`).
- **Scope:** Reviewed the 10-package Modular Monolith boundaries, 7-table schema, Adapter/Strategy/Facade/Repository seams, `open-in-view: false` transaction policy, and 7 UI wireframes.
- **Outcome:** Approved for Construction with explicit seams (`LlmHttpTransport`, `ProcessExecutor`) mandated for offline testability.

### 7.4.2 Formal Code Inspection #1 — Core Pipeline (`v0.2-beta`)
- **Roles:** Moderator/Reader: Pir Ahmed Shah (`24P-3000`); Author/Inspector: Muhammed Maaz (`24P-3032`); Scribe/Inspector: Muhammad Muzammil Ayan (`24-3044`).
- **Findings & Resolutions:**
  - `INS1-01` (Major, `LegacyZipExtractor.java:50`): SpotBugs flagged `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` → Resolved in Refactor #1 (`7e1ab72`).
  - `INS1-02` (Major, `SurefireXmlParser.java:56`): Non-Xerces DTD feature URI caused `ParserConfigurationException` → Fixed to `http://apache.org/xml/features/nonvalidating/load-external-dtd`.
  - `INS1-03` (Minor, Services): SpotBugs flagged unused return values on lazy getter priming → Replaced with `Hibernate.initialize(...)`.
  - `INS1-04` (Minor, `generation/*Strategy.java`): Duplicated `jqwik` scaffolding → Consolidated via Pull Up Method into `AbstractPropertyStrategy` (`4c90db1`).
  - `INS1-05` (Minor, `DockerSandboxFacade.java`): Mixed CLI assembly and staging → Extracted `DockerCommandBuilder` (`b947bab`).

### 7.4.3 Formal Code Inspection #2 — Security, UI, Reporting & Deployment (`v1.0` & `v1.1`)
- **Roles:** Moderator/Reader: Muhammad Muzammil Ayan (`24-3044`); Author/Inspector: Pir Ahmed Shah (`24P-3000`); Scribe/Inspector: Muhammed Maaz (`24P-3032`).
- **Findings & Resolutions:**
  - `INS2-01` (Major, `V2__seed_demo_data.sql`): Demo BCrypt hash mismatch → Added `V3__fix_demo_passwords.sql` without modifying immutable `V1`/`V2` migrations.
  - `INS2-02` (Minor, `HtmlReportService.java:115`): Checkstyle 145-char line length → Wrapped string cleanly (`0` violations).
  - `INS2-03` (Minor, `GlobalExceptionHandler.java`): Mapped `AccessDeniedException` explicitly to HTTP `403`.
  - `INS2-04` (Info, `AdminController.java` & `admin.html`): Verified `SPECTEST_LLM_API_KEY` is never exposed to view models.

## 7.5 Consolidated Defect Summary Log (`DEF-001` – `DEF-005`)
| Defect ID | Phase Found | Component / File | Root Cause | Resolution & Verification |
| :---: | :---: | :--- | :--- | :--- |
| **DEF-001** | Phase 1 → 2 | `V2__seed_demo_data.sql` | Placeholder BCrypt hash did not match `AdminPass123!` / `DemoUser123!`. | Added `V3__fix_demo_passwords.sql`; verified in `UserServiceTest` & `AuthControllerTest`. |
| **DEF-002** | Phase 1 → 2 | `LegacyZipExtractor.java:50` | Unchecked `Path.getParent()` passed to `Files.createDirectories`. | Extracted null-safe `ensureParentDirectory(Path)` in `7e1ab72`. |
| **DEF-003** | Phase 2 | `SurefireXmlParser.java:56` | Incorrect Xerces feature URI for `load-external-dtd`. | Corrected Apache Xerces URI; verified in `SurefireXmlParserTest`. |
| **DEF-004** | Phase 2 | Domain & Execution Services | Unused return value on lazy getter priming (`RV_RETURN_VALUE_IGNORED`). | Replaced with `Hibernate.initialize(...)` inside `@Transactional`. |
| **DEF-005** | Phase 3 | `HtmlReportService.java:115` | 145-character HTML table header exceeded 140-char Checkstyle limit. | Wrapped string literal; Checkstyle reports `0` violations. |

---

# Chapter 8: Configuration, Release and Deployment

## 8.1 Software Configuration Management & Release History
SpecTest Web uses Git with atomic commits, semantic release tags, and a GitHub Actions CI workflow (`source/.github/workflows/ci.yml`) that runs `./mvnw clean verify` on every push and pull request.

```mermaid
flowchart LR
    C1["0959229 (v0.1-alpha) Phase 1 Baseline"] --> C2["3980197 Phase 2 Core Pipeline"]
    C2 --> R1["7e1ab72..55bb7b0 6 Refactoring Commits"]
    R1 --> C3["2cc9b17 (v0.2-beta) Core Verified"]
    C3 --> C4["7e2f6eb (v1.0) UI, HTML Report & Deploy"]
    C4 --> C5["e326f88 (v1.1) CR-001 CSV & JSON Exports"]
    C5 --> C6["5edddf7 Phase 5 SCD Artefacts & Packaging"]
```

### Semantic Release Notes & Maintenance Classification
| Release Tag | Commit | Maintenance Type | Key Changes Included |
| :---: | :---: | :--- | :--- |
| **`v0.1-alpha`** | `0959229` | Initial Baseline | Spring Boot 3.4 scaffold, `mvnw`, Flyway `V1`–`V2`, Spring Security, salvaged `LegacyZipExtractor` + characterization tests. |
| **`v0.2-beta`** | `2cc9b17` | Adaptive / Preventive | JavaParser AST inventory, LLM adapter, 3 `jqwik` strategies, `@Async` Docker sandbox, XXE-safe Surefire parser, `V3` password fix (Corrective), and 6 refactorings (Preventive). |
| **`v1.0`** | `7e2f6eb` | Production Baseline | 7 Bootstrap 5 Thymeleaf screens, self-contained HTML report, Admin panel, Dockerfile, Docker Compose, Nginx TLS, `backup.sh`/`restore.sh`. |
| **`v1.1`** | `e326f88` | **Perfective (`CR-001`)** | RFC 4180 CSV & structured JSON test run exports, UI download buttons, regression tests, and `CR-001_Impact_Analysis.md`. |

## 8.2 Containerized Deployment (`docker-compose.yml` & Nginx TLS)
The production stack in `deployment/` orchestrates three services (`postgres`, `app`, `nginx`) with persistent volumes (`spectest_pgdata`, `spectest_workspaces`, `spectest_certs`, `spectest_acme`), health checks, non-root execution, and TLS 1.2/1.3 termination on port `443`:

```yaml
services:
  postgres:
    image: postgres:16-alpine
    container_name: spectest-postgres
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${SPECTEST_DB_USER:-spectest} -d ${SPECTEST_DB_NAME:-spectest}"]
  app:
    build:
      context: ..
      dockerfile: deployment/Dockerfile
    depends_on:
      postgres:
        condition: service_healthy
    volumes:
      - spectest_workspaces:/app/data/workspaces
      - /var/run/docker.sock:/var/run/docker.sock
  nginx:
    image: nginx:alpine
    ports: ["80:80", "443:443"]
```

## 8.3 Automated Backup & Checksummed Restore (`backup.sh` / `restore.sh`)
Both scripts pass `bash -n` syntax validation, run with `set -euo pipefail`, and verify SHA-256 checksums (`SHA256SUMS`) before restoring PostgreSQL (`pg_dump`/`pg_restore`) and the `spectest_workspaces` volume:

```bash
# Backup (deployment/backup.sh)
docker exec "${DB_CONTAINER}" pg_dump -U "${DB_USER}" -d "${DB_NAME}" -F c -f /tmp/spectest.dump
docker cp "${DB_CONTAINER}:/tmp/spectest.dump" "${TARGET_DIR}/spectest.dump"
docker run --rm -v "${WORKSPACES_VOLUME}:/source:ro" -v "$(cd "${TARGET_DIR}" && pwd):/backup" \
  alpine:3.20 tar -czf /backup/workspaces.tar.gz -C /source .
(cd "${TARGET_DIR}" && sha256sum spectest.dump workspaces.tar.gz > SHA256SUMS)
```

## 8.4 Distribution Package (`SpecTestWeb.zip`)
The final submission archive `SpecTestWeb.zip` conforms to the exact directory layout required by the SCD Semester Project Guidelines (`report/`, `source/`, `database/`, `diagrams/`, `tests/`, `deployment/`, `reviews/`, and `README.txt`) and passed `unzip -t` integrity verification.

---

# Chapter 9: Conclusion

## 9.1 Summary of Engineering Achievements
SpecTest Web (Lean 3-Week MVP) demonstrates that a 3-student team following a disciplined, architecture-centric Iterative Unified Process can design, build, refactor, inspect, verify, and package a realistic, security-hardened Java 21 web application within 21 days:
- **100% SRS v3.0 Compliance:** Delivered all 13 functional requirements (`FR-01`–`FR-13`), 6 non-functional requirements (`NFR-01`–`NFR-06`), 7 database tables, 7 Bootstrap 5 UI screens, and 3 deterministic `jqwik` property templates.
- **Verified Quality Gates:** `45/45` automated tests passing across 20 suites, `0` Checkstyle violations, `0` non-`EI` SpotBugs defects, and **82.21% instruction / 81.57% line coverage** across core business logic (`80.01%` overall).
- **Complete SCD Course Coverage:** Authentically demonstrated PSP/TSP logs, UML refinement, weighted architecture evaluation (`415/500`), legacy code salvaging (`LegacyZipExtractor`) + 6 documented refactorings, Change Request `CR-001` (`v1.1`) + 6 Lehman's Laws, 1 walkthrough + 2 formal inspections, and SHA-256 checksummed backup/restore scripts.

## 9.2 Known Limitations & Future Work
1. **Single-Module Maven Scope:** Multi-module Maven builds and Gradle projects were intentionally deferred to meet the 3-week schedule.
2. **Primitive & `String` Signatures:** Custom domain POJO arbitraries (`@Provide`) are marked `MANUAL_ONLY` in the MVP and represent the top candidate for `v2.0`.
3. **In-Sandbox JaCoCo & Live Streaming:** Parsing JaCoCo XML coverage from sandboxed user projects and streaming live Maven output over WebSockets are planned for future iterations.

---

# References and Appendices

## References
1. JUnit 5 & `jqwik` Property-Based Testing User Guide — `https://jqwik.net/docs/current/user-guide.html`
2. Spring Boot 3.4 & Spring Security 6 Reference Documentation — `https://docs.spring.io/spring-boot/`
3. JavaParser Library & Symbol Solver Documentation — `https://javaparser.org/`
4. Michael C. Feathers, *Working Effectively with Legacy Code*, Prentice Hall, 2004.
5. Martin Fowler, *Refactoring: Improving the Design of Existing Code* (2nd ed.), Addison-Wesley, 2018.
6. Watts S. Humphrey, *PSP: A Self-Improvement Process for Software Engineers*, Addison-Wesley, 2005.
7. M. M. Lehman, *Laws of Software Evolution Revisited*, EWSPT 1996.
8. OWASP Cheat Sheet Series (XML External Entity Prevention, Path Traversal / Zip-Slip, Docker Security).

---

## Appendix A: Personal Software Process (PSP) Review Checklists

### A.1 Pir Ahmed Shah (`24P-3000`) — Importer, AST, Services & Security
| # | Checklist Item | Status | Evidence |
| :---: | :--- | :---: | :--- |
| 1 | All public methods validate null/blank/out-of-range inputs with `ValidationException`. | Pass | `SafeZipImportService`, `WorkspaceService`, `RequirementService`, `InvariantService` |
| 2 | Zip-Slip traversal, entry-count caps, and zip-bomb byte caps enforced. | Pass | `LegacyZipExtractor` + `LegacyZipExtractorCharacterizationTest` |
| 3 | SpotBugs null-dereference (`LegacyZipExtractor.java:50`) resolved safely. | Pass | Refactor #1 (`7e1ab72`) |
| 4 | Shared demo workspace cannot be mutated by non-owner users. | Pass | `WorkspaceServiceTest`, `WorkspaceFlowIntegrationTest` |
| 5 | `open-in-view: false` respected via `@Transactional(readOnly = true)` + `Hibernate.initialize`. | Pass | Zero `LazyInitializationException` across all suites |
| 6 | BCrypt(10) demo hashes verified via `V3__fix_demo_passwords.sql`. | Pass | `UserServiceTest`, `AuthControllerTest` |
| 7 | Checkstyle (`<= 140` chars, braces, clean imports) reports 0 violations. | Pass | `maven-checkstyle-plugin` |

### A.2 Muhammed Maaz (`24P-3032`) — LLM Adapter, `jqwik` Strategies & Docker Sandbox
| # | Checklist Item | Status | Evidence |
| :---: | :--- | :---: | :--- |
| 1 | `OpenAiCompatibleLlmAdapter` enforces `https://`, 45s timeout, 2 retries, JSON schema. | Pass | `OpenAiCompatibleLlmAdapterTest` |
| 2 | `SPECTEST_LLM_API_KEY` redacted from logs, exceptions, UI, and reports. | Pass | `OpenAiCompatibleLlmAdapterTest`, `AdminControllerTest` |
| 3 | Explicit `consentConfirmed=true` enforced before outbound LLM call. | Pass | `LlmProposalOrchestrator` |
| 4 | Only `APPROVED` non-`MANUAL_ONLY` invariants generate tests; staged outside `<workspaceRoot>`. | Pass | `TestGenerationServiceTest` |
| 5 | `ExceptionOnInvalidInputStrategy` validates allowlisted exception classes. | Pass | `PropertyTemplateStrategyTest` |
| 6 | Docker CLI uses argument arrays (`--network=none`, `--user 1000:1000`, `--cap-drop=ALL`). | Pass | `DockerSandboxFacadeTest` |
| 7 | `SurefireXmlParser` blocks XXE (`disallow-doctype-decl=true`). | Pass | `SurefireXmlParserTest` |

### A.3 Muhammad Muzammil Ayan (`24-3044`) — UI, Reporting, Deployment & `CR-001`
| # | Checklist Item | Status | Evidence |
| :---: | :--- | :---: | :--- |
| 1 | All 7 Bootstrap 5 Thymeleaf screens render cleanly with local `app.css` fallback. | Pass | `AuthControllerTest`, `AdminControllerTest`, `WorkspaceFlowIntegrationTest` |
| 2 | CSRF tokens present on all POST forms; tokenless POSTs return `403`. | Pass | `AuthControllerTest` |
| 3 | `GlobalExceptionHandler` hides raw stack traces (`include-stacktrace: never`). | Pass | `application.yml`, `GlobalExceptionHandler` |
| 4 | `HtmlReportService` escapes dynamic text via `HtmlUtils.htmlEscape`. | Pass | XSS test in `HtmlReportServiceTest` |
| 5 | `CsvReportService` (RFC 4180) and `JsonReportService` verified for `CR-001`. | Pass | `CsvReportServiceTest`, `JsonReportServiceTest`, `TestRunControllerTest` |
| 6 | `backup.sh` and `restore.sh` pass `bash -n` and verify `SHA256SUMS`. | Pass | `bash -n` exit `0` |
| 7 | `CR-001_Impact_Analysis.md` documents scope, risk, and regression tests. | Pass | `reviews/CR-001_Impact_Analysis.md` |

---

## Appendix B: Flyway SQL Schema (`V1__init_schema.sql`)
```sql
CREATE TABLE app_user (
    user_id       BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    display_name  VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('USER', 'ADMIN')),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE workspace (
    workspace_id  BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    owner_id      BIGINT       NOT NULL REFERENCES app_user(user_id) ON DELETE CASCADE,
    name          VARCHAR(150) NOT NULL,
    root_path     VARCHAR(500) NOT NULL,
    source_hash   VARCHAR(64)  NOT NULL,
    state         VARCHAR(30)  NOT NULL CHECK (state IN ('CREATED', 'IMPORTED', 'PARSED', 'ERROR')),
    shared_demo   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE requirement (
    req_id        BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    workspace_id  BIGINT       NOT NULL REFERENCES workspace(workspace_id) ON DELETE CASCADE,
    external_key  VARCHAR(30)  NOT NULL,
    title         VARCHAR(200) NOT NULL,
    statement     TEXT         NOT NULL,
    target_class  VARCHAR(255) NOT NULL,
    target_method VARCHAR(255) NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_req_workspace_key UNIQUE (workspace_id, external_key)
);

CREATE TABLE invariant (
    inv_id        BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    req_id        BIGINT       NOT NULL REFERENCES requirement(req_id) ON DELETE CASCADE,
    property_type VARCHAR(40)  NOT NULL CHECK (property_type IN (
                      'NON_NULL_RETURN', 'NUMERIC_RANGE', 'EXCEPTION_ON_INVALID_INPUT', 'MANUAL_ONLY')),
    config_json   TEXT         NOT NULL,
    rationale     TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL CHECK (status IN ('DRAFT', 'APPROVED', 'REJECTED', 'MANUAL_ONLY')),
    reviewed_by   BIGINT       REFERENCES app_user(user_id) ON DELETE SET NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE generated_test (
    gen_id           BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    inv_id           BIGINT       NOT NULL REFERENCES invariant(inv_id) ON DELETE CASCADE,
    relative_path    VARCHAR(500) NOT NULL,
    template_version VARCHAR(20)  NOT NULL,
    compile_status   VARCHAR(20)  NOT NULL CHECK (compile_status IN ('GENERATED', 'COMPILED', 'FAILED')),
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE test_run (
    run_id        BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    workspace_id  BIGINT       NOT NULL REFERENCES workspace(workspace_id) ON DELETE CASCADE,
    run_type      VARCHAR(20)  NOT NULL CHECK (run_type IN ('BASELINE', 'GENERATED')),
    sample_count  INT          NOT NULL DEFAULT 100 CHECK (sample_count >= 10 AND sample_count <= 500),
    status        VARCHAR(20)  NOT NULL CHECK (status IN ('QUEUED', 'RUNNING', 'COMPLETED', 'FAILED', 'TIMED_OUT')),
    started_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at  TIMESTAMP
);

CREATE TABLE test_result (
    result_id       BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    run_id          BIGINT       NOT NULL REFERENCES test_run(run_id) ON DELETE CASCADE,
    inv_id          BIGINT       REFERENCES invariant(inv_id) ON DELETE SET NULL,
    test_name       VARCHAR(300) NOT NULL,
    outcome         VARCHAR(20)  NOT NULL CHECK (outcome IN ('PASSED', 'FAILED', 'ERROR', 'SKIPPED', 'TIMED_OUT')),
    duration_ms     BIGINT       NOT NULL DEFAULT 0,
    failure_message TEXT
);
```

---

## Appendix C: User Manual & Quick-Start Guide
1. **Run Locally (Verification Suite):**
   ```bash
   cd source
   JAVA_HOME=/usr/lib/jvm/java-1.21.0-openjdk-amd64 ./mvnw clean verify
   ```
2. **Run with Production Docker Stack:**
   ```bash
   cd deployment
   docker compose up -d --build
   ```
3. **Seeded Demo Accounts:**
   - **Administrator:** `admin@spectest.local` / `AdminPass123!`
   - **Developer:** `demo@spectest.local` / `DemoUser123!`
4. **End-to-End Walkthrough:** Sign in → Upload a single-module Java 21 Maven `.zip` on `/dashboard` → Inspect discovered public methods on `/workspaces/{id}` → Create a requirement (`REQ-001`) → Author a manual invariant or confirm the LLM consent preview → Click **Approve** → Trigger a `GENERATED` run on `/workspaces/{id}/runs` → Download HTML, CSV, or JSON reports on `/runs/{runId}`.

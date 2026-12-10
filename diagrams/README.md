# SpecTest Web — Architecture & Design Diagrams

This directory contains Mermaid (`.mmd`) architectural models and UI wireframes aligned with SRS v3.0 (`SCD-SRS-SPECTEST-001`) and the implemented Spring Boot 3.4 / Java 21 codebase (`v1.1`).

| Artefact | File | Scope |
|---|---|---|
| UML Class Diagram | `uml_class_diagram.mmd` | Domain entities, Adapter (`LlmClient`), Strategy (`PropertyTemplateStrategy`), and Facade (`DockerSandboxFacade`) |
| UML Sequence Diagram | `uml_sequence_diagram.mmd` | End-to-end invariant proposal (with consent), approval, jqwik generation, and Docker sandbox execution |
| UML Activity Diagram | `uml_activity_diagram.mmd` | Developer workflow from Maven ZIP import to report export (HTML/CSV/JSON) |
| Entity-Relationship Diagram | `er_diagram.mmd` | 7-table PostgreSQL schema (`V1__init_schema.sql`) |
| Deployment Diagram | `deployment_diagram.mmd` | Nginx TLS proxy, Spring Boot app container, PostgreSQL 16, and ephemeral Docker sandbox |
| UI Wireframes | `ui_wireframes.md` | All 7 functional Bootstrap 5 Thymeleaf screens |

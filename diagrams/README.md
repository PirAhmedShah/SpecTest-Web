# SpecTest Web — Architecture & Design Diagrams

This directory contains Mermaid (`.mmd`) architectural models, their rendered `.svg` and `.png` outputs in [`rendered/`](rendered/), and UI wireframes aligned with SRS v3.0 (`SCD-SRS-SPECTEST-001`) and the implemented Spring Boot 3.4 / Java 21 codebase (`v1.1`).

| Artefact | Source | Rendered | Scope |
|---|---|---|---|
| UML Class Diagram | [uml_class_diagram.mmd](uml_class_diagram.mmd) | [SVG](rendered/uml_class_diagram.svg) · [PNG](rendered/uml_class_diagram.png) | Domain entities, Adapter (`LlmClient`), Strategy (`PropertyTemplateStrategy`), and Facade (`DockerSandboxFacade`) |
| UML Sequence Diagram | [uml_sequence_diagram.mmd](uml_sequence_diagram.mmd) | [SVG](rendered/uml_sequence_diagram.svg) · [PNG](rendered/uml_sequence_diagram.png) | End-to-end invariant proposal (with consent), approval, jqwik generation, and Docker sandbox execution |
| UML Activity Diagram | [uml_activity_diagram.mmd](uml_activity_diagram.mmd) | [SVG](rendered/uml_activity_diagram.svg) · [PNG](rendered/uml_activity_diagram.png) | Developer workflow from Maven ZIP import to report export (HTML/CSV/JSON) |
| Entity-Relationship Diagram | [er_diagram.mmd](er_diagram.mmd) | [SVG](rendered/er_diagram.svg) · [PNG](rendered/er_diagram.png) | 7-table PostgreSQL schema (`V1__init_schema.sql`) |
| Deployment Diagram | [deployment_diagram.mmd](deployment_diagram.mmd) | [SVG](rendered/deployment_diagram.svg) · [PNG](rendered/deployment_diagram.png) | Nginx TLS proxy, Spring Boot app container, PostgreSQL 16, and ephemeral Docker sandbox |
| UI Wireframes | [ui_wireframes.md](ui_wireframes.md) | — | All 7 functional Bootstrap 5 Thymeleaf screens |

---

## Rendered Previews

### Deployment Diagram
![Deployment Diagram](rendered/deployment_diagram.svg)

### Entity-Relationship Diagram
![Entity-Relationship Diagram](rendered/er_diagram.svg)

### UML Class Diagram
![UML Class Diagram](rendered/uml_class_diagram.svg)

### UML Sequence Diagram
![UML Sequence Diagram](rendered/uml_sequence_diagram.svg)

### UML Activity Diagram
![UML Activity Diagram](rendered/uml_activity_diagram.svg)

---

## Re-rendering Diagrams

Requires `@mermaid-js/mermaid-cli` (`mmdc`):

```bash
for f in diagrams/*.mmd; do
  base=$(basename "$f" .mmd)
  mmdc -i "$f" -o "diagrams/rendered/${base}.svg" -b white
  mmdc -i "$f" -o "diagrams/rendered/${base}.png" -b white -s 2
done
```

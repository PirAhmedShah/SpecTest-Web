# SpecTest Web — Python + Selenium E2E Test Suite

End-to-end browser test suite (12 tests) exercising all 7 Thymeleaf screens, authentication, RBAC, Zip-Slip blocking, Maven ZIP upload + JavaParser AST inventory, requirement CRUD, LLM consent preview & manual fallback, human-in-the-loop invariant review, Docker sandbox runs, HTML/CSV/JSON exports (`CR-001`), and Admin controls against the live Docker Compose stack (`https://localhost`).

## Prerequisites
- Running SpecTest Web stack (`cd deployment && docker compose up -d --build`)
- Python 3.10+
- Google Chrome / Chromium (Selenium Manager automatically resolves ChromeDriver)

## First-Time Setup
```bash
cd e2e
python3 -m venv .venv
./.venv/bin/pip install -r requirements.txt
```

## Running the Suite
```bash
cd e2e
./.venv/bin/pytest -v
```

## Configuration
- `SPECTEST_BASE_URL` — Base URL of the running application (default: `https://localhost`)

# SpecTest Web — Database Schema & Flyway Migrations

## 1. Overview
SpecTest Web uses PostgreSQL 16 in production (and H2 in PostgreSQL compatibility mode for automated verification) with Flyway managing all DDL and seed migrations under `source/src/main/resources/db/migration/`.

## 2. Migration Order
1. **`V1__init_schema.sql`**: Creates the 7 core relational tables (`app_user`, `workspace`, `requirement`, `invariant`, `generated_test`, `test_run`, `test_result`) along with foreign keys, check constraints, unique constraints (`uq_req_workspace_key`), and performance indexes.
2. **`V2__seed_demo_data.sql`**: Inserts the initial `admin@spectest.local` (`ADMIN`) and `demo@spectest.local` (`USER`) accounts, the read-only shared demo workspace (`Shared Demo Calculator Project`), and sample requirement `REQ-001`.
3. **`V3__fix_demo_passwords.sql`**: Updates `password_hash` for `admin@spectest.local` (`AdminPass123!`) and `demo@spectest.local` (`DemoUser123!`) to verified BCrypt strength-10 hashes while keeping `V1` and `V2` immutable.

## 3. Core Tables (7 Entities)
| Table | Primary Key | Key Relationships & Constraints |
|---|---|---|
| `app_user` | `user_id` | Unique `email`, `role IN ('USER','ADMIN')`, `active` flag |
| `workspace` | `workspace_id` | FK `owner_id -> app_user`, `source_hash` (SHA-256), `state`, `shared_demo` |
| `requirement` | `req_id` | FK `workspace_id -> workspace`, unique `(workspace_id, external_key)` |
| `invariant` | `inv_id` | FK `req_id -> requirement`, FK `reviewed_by -> app_user`, `property_type`, `status` |
| `generated_test` | `gen_id` | FK `inv_id -> invariant`, `relative_path`, `template_version`, `compile_status` |
| `test_run` | `run_id` | FK `workspace_id -> workspace`, `run_type IN ('BASELINE','GENERATED')`, `sample_count (10..500)`, `status` |
| `test_result` | `result_id` | FK `run_id -> test_run`, nullable FK `inv_id -> invariant`, `outcome`, `duration_ms` |

## 4. Seeded Demo Credentials
- **Admin**: `admin@spectest.local` / `AdminPass123!`
- **Developer**: `demo@spectest.local` / `DemoUser123!`

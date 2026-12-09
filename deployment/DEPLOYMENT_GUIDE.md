# SpecTest Web Deployment Guide

## 1. Prerequisites
- Docker Engine 24+ and Docker Compose v2 (`docker compose`)
- Domain name pointed at your Linux host for Let's Encrypt TLS certificates (or self-signed certificate for staging)
- Pre-pulled sandbox image on host: `docker pull maven:3.9.9-eclipse-temurin-21`

## 2. Required Environment Variables
Create `.env` alongside `deployment/docker-compose.yml`:
```bash
SPECTEST_DB_NAME=spectest
SPECTEST_DB_USER=spectest
SPECTEST_DB_PASSWORD=<strong-random-password>
SPECTEST_LLM_ENDPOINT=https://api.openai.com/v1/chat/completions
SPECTEST_LLM_MODEL=gpt-4o-mini
SPECTEST_LLM_API_KEY=
SPECTEST_SANDBOX_IMAGE=maven:3.9.9-eclipse-temurin-21
```
> Security note: Leave `SPECTEST_LLM_API_KEY` blank to run strictly in offline/manual invariant mode. Never commit `.env` or API keys to Git.

## 3. Starting the Production Stack
```bash
cd deployment
docker compose up -d --build
```
Nginx terminates HTTPS on port `443` (TLS 1.2/1.3, HTTP->HTTPS redirect on port `80`, 26 MB upload limit) and proxies traffic to the non-root `spectest-app` container on port `8080`.

## 4. Backup & Restore
```bash
chmod +x deployment/backup.sh deployment/restore.sh
./deployment/backup.sh ./backups
./deployment/restore.sh ./backups/<timestamp>
```
Both scripts verify SHA-256 checksums (`SHA256SUMS`) before restoring PostgreSQL (`pg_dump`/`pg_restore`) and the `spectest_workspaces` volume.

## 5. Seeded Demo Accounts
- Admin: `admin@spectest.local` / `AdminPass123!`
- Developer: `demo@spectest.local` / `DemoUser123!`
Change seeded passwords immediately after first login in production.

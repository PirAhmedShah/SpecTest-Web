#!/usr/bin/env bash
set -euo pipefail

BACKUP_DIR="${1:-./backups}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
TARGET_DIR="${BACKUP_DIR}/${TIMESTAMP}"
DB_CONTAINER="${SPECTEST_PG_CONTAINER:-spectest-postgres}"
DB_USER="${SPECTEST_DB_USER:-spectest}"
DB_NAME="${SPECTEST_DB_NAME:-spectest}"
WORKSPACES_VOLUME="${SPECTEST_WORKSPACES_VOLUME:-deployment_spectest_workspaces}"

mkdir -p "${TARGET_DIR}"

echo "[SpecTest Backup] Dumping PostgreSQL database '${DB_NAME}'..."
docker exec "${DB_CONTAINER}" pg_dump -U "${DB_USER}" -d "${DB_NAME}" -F c -f /tmp/spectest.dump
docker cp "${DB_CONTAINER}:/tmp/spectest.dump" "${TARGET_DIR}/spectest.dump"
docker exec "${DB_CONTAINER}" rm -f /tmp/spectest.dump

echo "[SpecTest Backup] Archiving workspaces volume '${WORKSPACES_VOLUME}'..."
docker run --rm \
  -v "${WORKSPACES_VOLUME}:/source:ro" \
  -v "$(cd "${TARGET_DIR}" && pwd):/backup" \
  alpine:3.20 tar -czf /backup/workspaces.tar.gz -C /source .

echo "[SpecTest Backup] Generating SHA-256 checksums..."
(
  cd "${TARGET_DIR}"
  sha256sum spectest.dump workspaces.tar.gz > SHA256SUMS
)

echo "[SpecTest Backup] Completed successfully at ${TARGET_DIR}"

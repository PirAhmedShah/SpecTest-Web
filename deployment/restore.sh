#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 1 ]]; then
  echo "Usage: $0 <backup-timestamp-directory>" >&2
  exit 1
fi

BACKUP_DIR="$1"
DB_CONTAINER="${SPECTEST_PG_CONTAINER:-spectest-postgres}"
DB_USER="${SPECTEST_DB_USER:-spectest}"
DB_NAME="${SPECTEST_DB_NAME:-spectest}"
WORKSPACES_VOLUME="${SPECTEST_WORKSPACES_VOLUME:-deployment_spectest_workspaces}"

if [[ ! -d "${BACKUP_DIR}" ]]; then
  echo "[SpecTest Restore] Backup directory not found: ${BACKUP_DIR}" >&2
  exit 1
fi

echo "[SpecTest Restore] Verifying SHA-256 checksums..."
(
  cd "${BACKUP_DIR}"
  sha256sum -c SHA256SUMS
)

echo "[SpecTest Restore] Restoring PostgreSQL database '${DB_NAME}'..."
docker cp "${BACKUP_DIR}/spectest.dump" "${DB_CONTAINER}:/tmp/spectest_restore.dump"
docker exec "${DB_CONTAINER}" pg_restore -U "${DB_USER}" -d "${DB_NAME}" --clean --if-exists /tmp/spectest_restore.dump
docker exec "${DB_CONTAINER}" rm -f /tmp/spectest_restore.dump

echo "[SpecTest Restore] Restoring workspaces volume '${WORKSPACES_VOLUME}'..."
docker run --rm \
  -v "${WORKSPACES_VOLUME}:/target" \
  -v "$(cd "${BACKUP_DIR}" && pwd):/backup:ro" \
  alpine:3.20 sh -c "rm -rf /target/* && tar -xzf /backup/workspaces.tar.gz -C /target"

echo "[SpecTest Restore] Completed successfully from ${BACKUP_DIR}"

#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CERT_DIR="${ROOT_DIR}/certs"
KEYSTORE_PASSWORD="${TLS_KEYSTORE_PASSWORD:-changeit}"
DAYS_VALID="${TLS_CERT_DAYS:-3650}"

CERT_FILE="${CERT_DIR}/localhost.crt"
KEY_FILE="${CERT_DIR}/localhost.key"
PKCS12_FILE="${CERT_DIR}/backend-keystore.p12"

mkdir -p "${CERT_DIR}"

if ! command -v openssl >/dev/null 2>&1; then
  echo "openssl is required but not installed." >&2
  exit 1
fi

echo "Generating self-signed local TLS certificate in ${CERT_DIR}..."

openssl req \
  -x509 \
  -newkey rsa:2048 \
  -sha256 \
  -nodes \
  -days "${DAYS_VALID}" \
  -keyout "${KEY_FILE}" \
  -out "${CERT_FILE}" \
  -subj "/CN=localhost" \
  -addext "subjectAltName=DNS:localhost,IP:127.0.0.1"

openssl pkcs12 \
  -export \
  -in "${CERT_FILE}" \
  -inkey "${KEY_FILE}" \
  -out "${PKCS12_FILE}" \
  -name "localhost" \
  -passout "pass:${KEYSTORE_PASSWORD}"

chmod 600 "${KEY_FILE}" "${PKCS12_FILE}"

echo "Created:"
echo "  - ${CERT_FILE}"
echo "  - ${KEY_FILE}"
echo "  - ${PKCS12_FILE}"
echo ""
echo "Use TLS_KEYSTORE_PASSWORD=${KEYSTORE_PASSWORD} when starting backend with local-tls profile."

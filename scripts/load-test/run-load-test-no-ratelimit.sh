#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
BACKEND_DIR="${ROOT_DIR}/backend"
LOG_DIR="${ROOT_DIR}/backend/logs/load-tests"

PORT="${LOAD_TEST_PORT:-18080}"
LEVELS="${LOAD_TEST_LEVELS:-2000,5000,10000}"
DURATION="${LOAD_TEST_DURATION_SEC:-30}"
WARMUP="${LOAD_TEST_WARMUP_SEC:-5}"
COOLDOWN="${LOAD_TEST_COOLDOWN_MS:-1000}"

BACKEND_LOG="${LOG_DIR}/backend-no-ratelimit-${PORT}.log"

mkdir -p "${LOG_DIR}"

if ss -ltn "( sport = :${PORT} )" 2>/dev/null | grep -q ":${PORT}"; then
  echo "Port ${PORT} is already in use. Set LOAD_TEST_PORT to a free port and retry." >&2
  exit 1
fi

cleanup() {
  if [[ -n "${BACKEND_PID:-}" ]] && kill -0 "${BACKEND_PID}" 2>/dev/null; then
    kill -TERM -- "-${BACKEND_PID}" >/dev/null 2>&1 || true
    sleep 2
    kill -KILL -- "-${BACKEND_PID}" >/dev/null 2>&1 || true
    wait "${BACKEND_PID}" >/dev/null 2>&1 || true
  fi
}

trap cleanup EXIT INT TERM

echo "Starting temporary backend on port ${PORT} with ratelimit.enabled=false ..."
setsid bash -c "cd \"${BACKEND_DIR}\" && ./mvnw spring-boot:run -Dspring-boot.run.arguments=\"--server.port=${PORT} --ratelimit.enabled=false\" >\"${BACKEND_LOG}\" 2>&1" &
BACKEND_PID=$!

echo "Waiting for backend readiness ..."
for _ in $(seq 1 120); do
  if curl -fsS "http://localhost:${PORT}/api/products" >/dev/null 2>&1; then
    echo "Backend is ready at http://localhost:${PORT}"
    break
  fi
  sleep 1

done

if ! curl -fsS "http://localhost:${PORT}/api/products" >/dev/null 2>&1; then
  echo "Backend did not become ready in time. Last log lines:" >&2
  tail -n 80 "${BACKEND_LOG}" >&2 || true
  exit 1
fi

node "${ROOT_DIR}/scripts/load-test/run-load-test.mjs" \
  --base-url "http://localhost:${PORT}" \
  --levels "${LEVELS}" \
  --duration "${DURATION}" \
  --warmup "${WARMUP}" \
  --cooldown "${COOLDOWN}" \
  "$@"

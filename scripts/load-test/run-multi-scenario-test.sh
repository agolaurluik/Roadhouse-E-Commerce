#!/bin/bash
set -euo pipefail

# Multi-Scenario Load Test Wrapper
# Runs the comprehensive load test with realistic user journeys

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
BACKEND_DIR="${ROOT_DIR}/backend"

# Check if backend is running
if ! curl -fsS "http://localhost:8080/api/products" >/dev/null 2>&1; then
  echo "Error: Backend is not running on http://localhost:8080"
  echo "Please start the backend with: npm run build:backend && npm run start:backend"
  exit 1
fi

echo "Starting multi-scenario load test..."
echo ""

# Run realistic journey by default, or use provided argument
SCENARIOS="${1:-realistic-journey}"
LEVELS="${LOAD_TEST_LEVELS:-20,50,100,150,200}"
DURATION="${LOAD_TEST_DURATION_SEC:-30}"

node "${ROOT_DIR}/scripts/load-test/multi-scenario-load-test.mjs" \
  --base-url "http://localhost:8080" \
  --scenarios "${SCENARIOS}" \
  --levels "${LEVELS}" \
  --duration "${DURATION}" \
  --warmup 5 \
  --goal-p90-ms 2000 \
  --goal-min-concurrency 50 \
  --goal-min-throughput 10 \
  --goal-min-success-rate 98 \
  --goal-max-error-rate 5 \
  "$@"

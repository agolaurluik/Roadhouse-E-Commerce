#!/usr/bin/env bash

# JMeter Test Runner
# Executes all test plans and generates results with KPI validation

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$(dirname "$SCRIPT_DIR")")"
JMETER_DIR="${PROJECT_ROOT}/jmeter"
TEST_PLANS_DIR="${JMETER_DIR}/test-plans"
RESULTS_DIR="${JMETER_DIR}/results"
JMETER_HOME="${JMETER_DIR}/jmeter-5.6.3"
JMETER_BIN="${JMETER_HOME}/bin/jmeter"

# Configuration
TARGET_HOST="${TARGET_HOST:-localhost}"
TARGET_PORT="${TARGET_PORT:-8080}"
BACKEND_STARTUP_WAIT="${BACKEND_STARTUP_WAIT:-10}"
JMETER_TIMEOUT="${JMETER_TIMEOUT:-1800}"  # 30 minutes
ALLOW_RATELIMIT="${ALLOW_RATELIMIT:-false}"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Helper functions
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Check prerequisites
check_prerequisites() {
    log_info "Checking prerequisites..."
    
    # Check JMeter installation
    if [ ! -f "$JMETER_BIN" ]; then
        log_error "JMeter not found at $JMETER_BIN"
        log_info "Please run: bash ${SCRIPT_DIR}/setup-jmeter.sh"
        exit 1
    fi
    
    # Check Java
    if ! command -v java &> /dev/null; then
        log_error "Java is not installed"
        exit 1
    fi
    
    # Check test plans exist
    if [ ! -d "$TEST_PLANS_DIR" ]; then
        log_error "Test plans directory not found: $TEST_PLANS_DIR"
        exit 1
    fi
    
    # Create results directory
    mkdir -p "$RESULTS_DIR"
    
    log_success "Prerequisites check passed"
}

# Check if backend is running
check_backend() {
    log_info "Checking if backend is running at http://${TARGET_HOST}:${TARGET_PORT}..."
    
    for i in {1..10}; do
        if curl -s -f "http://${TARGET_HOST}:${TARGET_PORT}/api/products" > /dev/null 2>&1; then
            log_success "Backend is ready"
            return 0
        fi
        log_info "Waiting for backend... ($i/10)"
        sleep 2
    done
    
    log_error "Backend is not ready at http://${TARGET_HOST}:${TARGET_PORT}"
    log_warn "Make sure the backend is running before starting load tests"
    return 1
}

enforce_no_ratelimit() {
    if [[ "${ALLOW_RATELIMIT,,}" == "true" || "${ALLOW_RATELIMIT}" == "1" ]]; then
        log_warn "ALLOW_RATELIMIT is enabled - proceeding even if rate limiting headers are present"
        return 0
    fi

    local headers
    headers=$(curl -s -D - -o /dev/null "http://${TARGET_HOST}:${TARGET_PORT}/api/products" || true)

    if echo "$headers" | grep -qi '^X-RateLimit-Limit:'; then
        log_error "Rate limiting appears ENABLED on target endpoint (X-RateLimit-Limit header detected)."
        log_error "For valid load tests, start backend with ratelimit.enabled=false."
        log_error "Override only if intentional: ALLOW_RATELIMIT=true bash $0 ..."
        return 1
    fi

    log_success "Rate limiting check passed (no X-RateLimit-Limit header)"
    return 0
}

# Run a single JMeter test plan
run_test_plan() {
    local test_plan=$1
    local test_name=$(basename "$test_plan" .jmx)
    local timestamp=$(date +%Y%m%d_%H%M%S)
    local results_csv="${RESULTS_DIR}/${test_name}_${timestamp}.csv"
    local results_json="${RESULTS_DIR}/${test_name}_${timestamp}.json"
    local report_md="${RESULTS_DIR}/${test_name}_${timestamp}_report.md"
    
    log_info "Running test plan: $test_name"
    log_info "Results will be saved to:"
    log_info "  CSV: $results_csv"
    log_info "  Report: $report_md"
    
    # Run JMeter in non-GUI mode
    set +e
    timeout "$JMETER_TIMEOUT" "$JMETER_BIN" \
        -n \
        -t "$test_plan" \
        -l "$results_csv" \
        -j "${RESULTS_DIR}/${test_name}_${timestamp}.log" \
        -Jjmeter.save.saveservice.timestamp_format=ms \
        -Jjmeter.save.saveservice.default_delimiter=, \
        2>&1 | tee "${RESULTS_DIR}/${test_name}_${timestamp}_run.log"
    local jmeter_exit=${PIPESTATUS[0]}
    set -e

    if [ $jmeter_exit -eq 124 ]; then
        log_error "JMeter test timed out after ${JMETER_TIMEOUT} seconds"
        return 1
    elif [ $jmeter_exit -ne 0 ]; then
        log_error "JMeter test failed with exit code $jmeter_exit"
        return 1
    fi
    
    # Analyze results
    log_info "Analyzing results for $test_name..."
    if command -v python3 &> /dev/null; then
        if python3 "${SCRIPT_DIR}/analyze-jmeter-results.py" "$results_csv" "$report_md"; then
            log_success "Test $test_name PASSED all KPIs"
        else
            log_warn "Test $test_name did NOT pass all KPIs. See report: $report_md"
        fi
        
        # Display report
        echo ""
        cat "$report_md"
        echo ""
    else
        log_warn "Python3 not found, skipping automatic result analysis"
    fi
    
    return 0
}

# Main execution
main() {
    log_info "=========================================="
    log_info "JMeter Load Test Suite"
    log_info "=========================================="
    log_info "Target: http://${TARGET_HOST}:${TARGET_PORT}"
    log_info "Test Plans Directory: $TEST_PLANS_DIR"
    log_info "Results Directory: $RESULTS_DIR"
    log_info ""
    
    # Parse arguments
    TEST_FILTER="${1:-}"
    
    # Check prerequisites
    check_prerequisites
    
    # Check backend
    if ! check_backend; then
        log_error "Make sure backend is running before starting tests"
        exit 1
    fi

    if ! enforce_no_ratelimit; then
        exit 1
    fi
    
    # Find test plans to run
    local test_plans=()
    if [ -z "$TEST_FILTER" ]; then
        # Run all test plans in numeric order
        while IFS= read -r -d '' file; do
            test_plans+=("$file")
        done < <(find "$TEST_PLANS_DIR" -name "*.jmx" -print0 | sort -z)
    else
        # Run matching test plans
        while IFS= read -r -d '' file; do
            test_plans+=("$file")
        done < <(find "$TEST_PLANS_DIR" -name "*${TEST_FILTER}*.jmx" -print0 | sort -z)
    fi
    
    if [ ${#test_plans[@]} -eq 0 ]; then
        log_error "No test plans found matching: ${TEST_FILTER:-all}"
        exit 1
    fi
    
    log_info "Found ${#test_plans[@]} test plan(s):"
    for plan in "${test_plans[@]}"; do
        log_info "  - $(basename "$plan")"
    done
    echo ""
    
    # Run each test plan
    local passed=0
    local failed=0
    local total=${#test_plans[@]}
    
    for test_plan in "${test_plans[@]}"; do
        if run_test_plan "$test_plan"; then
            ((passed+=1))
        else
            ((failed+=1))
        fi
        echo ""
    done
    
    # Summary
    log_info "=========================================="
    log_info "Test Suite Summary"
    log_info "=========================================="
    log_info "Total Tests: $total"
    log_success "Passed: $passed"
    if [ $failed -gt 0 ]; then
        log_error "Failed: $failed"
    fi
    log_info "Results Directory: $RESULTS_DIR"
    log_info ""
    
    if [ $failed -eq 0 ]; then
        log_success "All tests completed successfully!"
        exit 0
    else
        log_error "$failed test(s) failed"
        exit 1
    fi
}

# Show usage
show_usage() {
    cat << EOF
Usage: bash $0 [OPTIONS] [test_filter]

Run JMeter load tests and validate KPIs

Options:
  -h, --help              Show this help message
  -t, --target-host HOST  Backend host (default: localhost)
  -p, --target-port PORT  Backend port (default: 8080)

Environment variables:
    ALLOW_RATELIMIT=true    Allow tests even when rate-limit headers are detected

Arguments:
  test_filter            Optional filter to run specific tests (e.g., "baseline" to run 01-baseline-*)

Examples:
  bash $0                                    # Run all tests
  bash $0 baseline                          # Run baseline tests only
  bash $0 -t mybackend.com -p 8443 ramp-up # Run ramp-up tests against mybackend.com:8443

EOF
}

# Parse command line arguments
TEST_FILTER=""
while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--help)
            show_usage
            exit 0
            ;;
        -t|--target-host)
            TARGET_HOST="$2"
            shift 2
            ;;
        -p|--target-port)
            TARGET_PORT="$2"
            shift 2
            ;;
        *)
            TEST_FILTER="$1"
            shift
            ;;
    esac
done

# Run main
main "$TEST_FILTER"

# JMeter Load Testing Guide

This directory contains Apache JMeter configuration and scripts for comprehensive load testing of the Roadhouse Strings platform with KPI validation.

## Overview

The JMeter load testing framework validates 5 key performance indicators (KPIs):

1. **Response Time (p90):** 90% of requests complete within **2 seconds**
2. **Concurrent Users:** Platform supports at least **50 concurrent users** without degradation
3. **Throughput:** Minimum **10 transactions per second** during peak load
4. **Success Rate:** **98%** of transactions complete successfully
5. **Error Rate:** Less than **5%** error rate during load tests

## Directory Structure

```
jmeter/
├── jmeter-5.6.3/          # JMeter installation directory (created by setup script)
├── test-plans/            # JMeter test scenario files (.jmx)
│   ├── 01-baseline-load-test.jmx      # 50 concurrent users for 5 minutes
│   ├── 02-ramp-up-load-test.jmx       # 1→100 users over 5 min, 3 min steady state
│   ├── 03-spike-load-test.jmx         # 50→150→50 users (spike testing)
│   └── 04-stress-test.jmx             # 1→200 users over 10 min (stress/breaking point)
├── scripts/
│   ├── setup-jmeter.sh                # Installation automation
│   ├── run-jmeter-tests.sh            # Test execution runner
│   └── analyze-jmeter-results.py      # KPI validator & report generator
└── results/               # Test results & reports (CSV, JSON, Markdown)
```

## Prerequisites

### System Requirements
- Java 8 or higher (`java -version`)
- Bash shell
- Python 3.6+ (for result analysis)
- curl (for backend health checks)
- ~500MB disk space (for JMeter installation + results)

### Backend Requirements
- Backend API running at `http://localhost:8080` (or configured target)
- `/api/products` endpoint accessible and returning valid responses
- Rate limiting **disabled** for accurate load test measurements

## Quick Start

### 1. Install JMeter

```bash
bash jmeter/scripts/setup-jmeter.sh
```

This downloads Apache JMeter 5.6.3 and extracts it to `jmeter/jmeter-5.6.3/`.

**Verify installation:**
```bash
jmeter/jmeter-5.6.3/bin/jmeter --version
```

### 2. Start Backend (with rate limiting disabled)

```bash
# Recommended: start backend manually with rate limiting disabled
cd backend
./mvnw spring-boot:run -Dspring-boot.run.arguments="--ratelimit.enabled=false"
```

The backend should be running at `http://localhost:8080`.

If you start backend on a different port (example: `18080`):

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.arguments="--server.port=18080 --ratelimit.enabled=false"
bash jmeter/scripts/run-jmeter-tests.sh -p 18080
```

### 3. Run Load Tests

**Run all test plans:**
```bash
bash jmeter/scripts/run-jmeter-tests.sh
```

**Run specific test plan:**
```bash
bash jmeter/scripts/run-jmeter-tests.sh baseline       # 01-baseline-load-test.jmx
bash jmeter/scripts/run-jmeter-tests.sh ramp-up       # 02-ramp-up-load-test.jmx
bash jmeter/scripts/run-jmeter-tests.sh spike         # 03-spike-load-test.jmx
bash jmeter/scripts/run-jmeter-tests.sh stress        # 04-stress-test.jmx
```

**Run against different backend:**
```bash
bash jmeter/scripts/run-jmeter-tests.sh -t myhost.com -p 8443 baseline
```

By default, `run-jmeter-tests.sh` enforces rate limiting to be disabled and exits if `X-RateLimit-Limit` headers are detected. Override only intentionally:

```bash
ALLOW_RATELIMIT=true bash jmeter/scripts/run-jmeter-tests.sh baseline
```

### 4. View Results

Results are generated in `jmeter/results/` with timestamps:

- `test-name_TIMESTAMP.csv` - Raw JMeter results (all samples)
- `test-name_TIMESTAMP_report.md` - KPI validation report (human-readable)
- `test-name_TIMESTAMP_run.log` - JMeter execution log

**Example report viewing:**
```bash
cat jmeter/results/01-baseline-load-test_20240115_103045_report.md
```

## Test Scenarios

### Scenario 1: Baseline Load Test (01-baseline-load-test.jmx)

**Purpose:** Validate platform stability at normal concurrent user levels

**Configuration:**
- **Concurrent Users:** 50
- **Ramp-Up:** 30 seconds (1 user per 0.6s)
- **Duration:** 5 minutes steady state
- **Think Time:** 100ms between requests

**Validates:**
- ✅ KPI 1: 90% requests ≤ 2 seconds (p90)
- ✅ KPI 2: 50 concurrent users without degradation
- ✅ KPI 4: 98% success rate
- ✅ KPI 5: < 5% error rate

**Success Criteria:**
- p90 response time ≤ 2000ms
- Success rate ≥ 98%
- Error rate < 5%

---

### Scenario 2: Ramp-Up Load Test (02-ramp-up-load-test.jmx)

**Purpose:** Gradually increase load and measure throughput at peak

**Configuration:**
- **Phase 1 (Ramp-Up):** 1→100 users over 5 minutes
- **Phase 2 (Steady State):** 100 users for 3 minutes
- **Think Time:** 50ms between requests

**Validates:**
- ✅ KPI 3: ≥ 10 transactions per second throughput
- ✅ KPI 4: 98% success rate at peak load
- ✅ KPI 5: < 5% error rate at peak load

**Success Criteria:**
- Throughput ≥ 10 tx/s during steady state
- Success rate ≥ 98% overall
- Error rate < 5%

---

### Scenario 3: Spike Load Test (03-spike-load-test.jmx)

**Purpose:** Identify system behavior under sudden traffic spikes

**Configuration:**
- **Phase 1 (Normal):** 50 users for 2 minutes
- **Phase 2 (Spike):** 50→150 users (10s ramp-up) × 2 minutes
- **Phase 3 (Recovery):** 150→50 users (30s ramp-down) × 2 minutes
- **Think Time:** 50ms between requests

**Validates:**
- ✅ KPI 4: Recovery and success rate maintenance
- ✅ KPI 5: Error rate stability under spike conditions

**Success Criteria:**
- Success rate remains ≥ 98% even during spike
- Error rate stays < 5%
- No cascading failures during spike

---

### Scenario 4: Stress Test (04-stress-test.jmx)

**Purpose:** Identify system breaking point and maximum capacity

**Configuration:**
- **Phase 1 (Ramp-Up):** 1→200 users over 10 minutes
- **Phase 2 (Hold):** 200 users for 5 minutes
- **Think Time:** 30ms between requests (aggressive load)

**Validates:**
- System breaking point (where error rate exceeds 5%)
- Response time degradation beyond 200 users
- Recovery capacity

**Success Criteria:**
- Identifies clear breaking point
- Measures maximum throughput capacity
- Error rate degradation pattern documented

---

## KPI Metrics Explained

### KPI 1: Response Time (p90 ≤ 2000ms)

**What:** 90% of all requests complete within 2 seconds

**Calculation:**
```
p90 = 90th percentile of all response times
Example: 1000 requests, sorted by time
  = request at position 900 (sorted)
```

**Why it matters:** Defines user experience - responses faster than 2s feel instantaneous

**In Report:**
```markdown
| p90 | 1850 |  # milliseconds
```

---

### KPI 2: Concurrent Users ≥ 50

**What:** Platform maintains performance with 50 users simultaneously requesting

**Key Metrics:**
- p95 response time < 5 seconds (degradation threshold)
- No cascading errors as users ramp up
- Consistent throughput across phases

**Why it matters:** Establishes known capacity baseline for scaling decisions

**In Report:**
```markdown
P95 Response Time: 2100ms
Max Response Time: 8500ms
Status: ACCEPTABLE (below degradation threshold)
```

---

### KPI 3: Throughput ≥ 10 tx/s

**What:** System processes minimum 10 transactions per second

**Calculation:**
```
TPS = Total Successful Transactions / Test Duration (seconds)
Example: 3000 successful requests / 300 seconds = 10 tx/s
```

**Why it matters:** Ensures platform meets business throughput requirements

**In Report:**
```markdown
Test Duration: 480 seconds
Successful: 5200 transactions
Actual TPS: 10.83 transactions/second
```

---

### KPI 4: Success Rate ≥ 98%

**What:** 98% or more of all requests complete successfully (HTTP 2xx)

**Calculation:**
```
Success % = Successful Requests / Total Requests × 100
Example: 9800 / 10000 = 98%
```

**Why it matters:** Establishes acceptable reliability SLA - 2% failure allows for retries

**In Report:**
```markdown
Total: 10000 samples
Successful: 9800
Failed: 200
Success Rate: 98.00% ✅ PASS
```

---

### KPI 5: Error Rate < 5%

**What:** Less than 5% of transactions fail (HTTP ≥ 4xx, timeouts, connection errors)

**Calculation:**
```
Error % = Failed Requests / Total Requests × 100
Example: 400 / 10000 = 4% ✅ PASS
```

**Why it matters:** Different from success rate - tracks actual failures vs. client errors (4xx)

**In Report:**
```markdown
Total: 10000 samples
Failed: 400
Error Rate: 4.00% ✅ PASS
```

---

## Result Analysis

### Automatic KPI Validation

The `analyze-jmeter-results.py` script automatically:

1. **Parses CSV results** - Reads JMeter raw output
2. **Calculates percentiles** - min, p50, p75, p90, p95, p99, max
3. **Validates KPIs** - Checks each metric against thresholds
4. **Generates report** - Creates human-readable markdown report

### Sample Report Output

```markdown
# JMeter Load Test Report
**Generated:** 2024-01-15T10:30:45
**Results File:** 01-baseline-load-test_20240115_103045.csv

## Summary Statistics
- **Total Samples:** 15,000
- **Successful:** 14,700
- **Failed:** 300
- **Test Duration:** 330.5 seconds

## Response Time Percentiles (ms)
| Metric   | Value (ms) |
|----------|-----------|
| p90      | 1850       |
| p95      | 2100       |
| p99      | 3200       |

## KPI Validation Results

### KPI 1: 90% of requests within 2 seconds ✅ PASS
- **Objective:** 2000ms for p90
- **Actual:** 1850ms (p90)
- **Status:** PASSED

### KPI 2: Supports at least 50 concurrent users ✅ PASS
- **P95 Response Time:** 2100ms
- **Status:** ACCEPTABLE

### KPI 3: Throughput of at least 10 transactions per second ✅ PASS
- **Objective:** ≥10 transactions/second
- **Actual:** 12.45 transactions/second

### KPI 4: 98% transaction success rate ✅ PASS
- **Objective:** ≥98% success rate
- **Actual:** 98.00% (14700/15000)

### KPI 5: Error rate less than 5% ✅ PASS
- **Objective:** <5% error rate
- **Actual:** 2.00% (300/15000)

## Overall Result
**KPIs Passed:** 5/5
**Status:** ✅ ALL KPIs PASSED
```

## Manual JMeter GUI Usage

Run JMeter in GUI mode for test plan editing:

```bash
jmeter/jmeter-5.6.3/bin/jmeter -t jmeter/test-plans/01-baseline-load-test.jmx
```

## Troubleshooting

### Backend connection refused

```
ERROR: Connection refused when trying to reach http://localhost:8080
```

**Solution:**
```bash
# Check if backend is running
curl -v http://localhost:8080/api/products

# If not, start backend
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=test
```

### Rate limiting errors (HTTP 429)

```
Response Codes: 429: 5000
```

**Solution:**
- Ensure backend is started with test profile that disables rate limiting
- Verify `backend/src/test/resources/application-test.properties` has `ratelimit.enabled=false`

### JMeter out of memory

```
Exception in thread "main" java.lang.OutOfMemoryError
```

**Solution:**
```bash
# Increase JMeter heap size
export HEAP="-Xmx2g -Xms1g"
bash jmeter/scripts/run-jmeter-tests.sh
```

### Python analysis fails

```
Error: Python3 not found, skipping automatic result analysis
```

**Solution:**
```bash
# Install Python 3
sudo apt-get install python3  # Ubuntu/Debian
brew install python3          # macOS

# Or manually analyze
python3 jmeter/scripts/analyze-jmeter-results.py \
    jmeter/results/test-name_TIMESTAMP.csv \
    jmeter/results/test-name_TIMESTAMP_report.md
```

## Performance Tuning

### Improve JMeter Performance

```bash
# Increase JMeter memory
export HEAP="-Xmx4g -Xms2g"

# Disable GUI elements
export JMETER_LANGUAGE="en"

# Run tests
bash jmeter/scripts/run-jmeter-tests.sh
```

### Improve Backend Performance (if needed)

Before running stress tests:
```bash
# Increase backend thread pool
export SERVER_TOMCAT_THREADS_MAX=200
export SERVER_TOMCAT_THREADS_MIN=50

cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=test
```

## Integration with CI/CD

### GitHub Actions Example

```yaml
- name: Run JMeter Load Tests
  run: |
    bash jmeter/scripts/setup-jmeter.sh
    bash jmeter/scripts/run-jmeter-tests.sh baseline

- name: Upload Results
  if: always()
  uses: actions/upload-artifact@v3
  with:
    name: jmeter-results
    path: jmeter/results/
```

## Next Steps

1. **Establish Baseline:** Run 01-baseline-load-test.jmx to establish starting point
2. **Validate KPIs:** Ensure all 5 KPIs pass
3. **Performance Optimization:** If KPIs fail, identify bottlenecks and optimize
4. **Continuous Monitoring:** Run tests regularly to track performance over time
5. **Scaling Tests:** Adjust scenarios as platform grows (e.g., increase user counts for 02-ramp-up)

## References

- [Apache JMeter Documentation](https://jmeter.apache.org/usermanual/)
- [JMeter Best Practices](https://jmeter.apache.org/usermanual/best-practices.html)
- [Response Time Analysis](https://jmeter.apache.org/usermanual/component_reference.html#Response_Assertion)

## Support

For issues with load testing:

1. Check backend is running with rate limiting disabled
2. Review JMeter execution log: `jmeter/results/test-name_TIMESTAMP.log`
3. Check analysis report: `jmeter/results/test-name_TIMESTAMP_report.md`
4. See Troubleshooting section above

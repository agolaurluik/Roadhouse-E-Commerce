# Load Testing Guide

This guide explains how to use the multi-scenario load testing suite to identify maximum concurrent users and measure transaction throughput for your e-commerce application.

## What Gets Tested?

The load testing suite tests **three realistic user scenarios**:

### 1. **Guest Checkout Flow**
- Browse products
- Add an item to cart
- Get shipping options
- Complete checkout as a guest user

**Purpose:** Measures the capacity for new customers to complete purchases without creating an account.

### 2. **Browse Only**
- Browse categories
- List products
- View product details
- Search products

**Purpose:** Measures the baseline capacity for customers browsing the catalog.

### 3. **Authenticated Purchase**
- Register/Login to account
- Get user profile
- Browse products
- Add to cart
- Get checkout shipping options
- Complete checkout

**Purpose:** Measures the capacity for existing customers completing full purchase cycles.

## Key Metrics Reported

For each scenario, the load test generates:

1. **Maximum Concurrent Users Before Response Time Exceeds 5 Seconds**
   - The highest concurrency level where p95 response time ≤ 5000ms
   - This is your recommended maximum capacity per scenario

2. **Transaction Throughput**
   - Successful transactions per second at maximum capacity
   - Peak throughput across all tested levels

3. **Performance Breakdown**
   - Error rates
   - Response time percentiles (p50, p95, p99, max)
   - Failures at each concurrency level

## Getting Started

### Prerequisites

- Backend running on `http://localhost:8080` (or specify with `--base-url`)
- Node.js 18+ (for fetch support)
- Test data with at least one product in the database

### Quick Start

1. **Start the backend:**
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

2. **Run all scenarios:**
   ```bash
   cd /path/to/roadhousestrings
   ./scripts/load-test/run-multi-scenario-test.sh
   ```

3. **Wait for results** (typically 5-10 minutes for all scenarios)

4. **View reports** in `backend/logs/load-tests/`:
   - `multi-scenario-load-test-*.md` - Human-readable report
   - `multi-scenario-load-test-*.json` - Machine-readable data

## Advanced Usage

### Run Specific Scenarios

```bash
# Test only guest checkout
node scripts/load-test/multi-scenario-load-test.mjs --scenarios guest-checkout

# Test only browse and authenticated purchase
node scripts/load-test/multi-scenario-load-test.mjs --scenarios browse,authenticated-purchase
```

### Customize Concurrency Levels

```bash
# Test with lower levels (faster feedback)
node scripts/load-test/multi-scenario-load-test.mjs --levels 5,10,20,50

# Test with higher levels (more thorough)
node scripts/load-test/multi-scenario-load-test.mjs --levels 10,25,50,100,150,200
```

### Adjust Test Duration

```bash
# Shorter duration per level (faster test, less data)
node scripts/load-test/multi-scenario-load-test.mjs --duration 15

# Longer duration per level (more stable results)
node scripts/load-test/multi-scenario-load-test.mjs --duration 60
```

### Custom HTTPS Endpoint

```bash
# Test with HTTPS (self-signed certs)
node scripts/load-test/multi-scenario-load-test.mjs \
  --base-url https://localhost:8443 \
  --insecure
```

### Disable Rate Limiting Checks

```bash
# If backend has rate limiting enabled and you want to test anyway
node scripts/load-test/multi-scenario-load-test.mjs --allow-rate-limit
```

## Complete Command Reference

```bash
node scripts/load-test/multi-scenario-load-test.mjs [OPTIONS]

OPTIONS
  --base-url URL              Base URL of API server
                              (default: http://localhost:8080)

  --scenarios NAMES           Comma-separated scenarios:
                              - guest-checkout
                              - browse
                              - authenticated-purchase
                              (default: all three)

  --duration SECONDS          How long to test each concurrency level
                              (default: 30 seconds)

  --warmup SECONDS            Warmup duration before tests start
                              (default: 5 seconds)

  --levels N,N,N              Concurrency levels to test
                              (default: 5,10,20,40,60,80,100)

  --threshold MS              p95 latency threshold in milliseconds
                              (default: 5000 ms = 5 seconds)

  --timeout MS                Request timeout in milliseconds
                              (default: 10000 ms)

  --output-dir PATH           Where to save reports
                              (default: backend/logs/load-tests)

  --insecure                  Disable TLS certificate validation
                              (use for self-signed certs)

  --allow-rate-limit          Don't stop if rate limiting detected

  --help                      Show help message
```

## Understanding the Report

### Example Summary Table

```
| Scenario                | Max Users (5s) | Throughput @ Max | Peak Throughput | Error Rate |
|------------------------|---------------:|----------------:|--------------:|----------:|
| Guest Checkout Flow    |             40 |            45.20| 48.15         |      0.00% |
| Browse Only            |             80 |           156.30|162.45         |      0.00% |
| Authenticated Purchase |             20 |            18.50| 22.10         |      2.15% |
```

**Interpretation:**
- Guest checkout maxes out at 40 concurrent users (p95 latency = 5000ms)
- At 40 concurrent users, the system processes 45.20 transactions per second
- Browse-only has higher capacity (80 users) and throughput (156+ tx/s)
- Authenticated purchase is the bottleneck due to auth/registration overhead

### Detailed Results Table

```
| Concurrency | Total | Success | Failures | Error % | Avg (ms) | p95 (ms) | p99 (ms) | Max (ms) | Throughput | Status |
|------------|-------|---------|----------|---------|----------|----------|----------|----------|------------|--------|
| 5          | 150   | 150     | 0        | 0.00%   | 335.2    | 412.5    | 451.3    | 512.1    | 150.25    | ✓ PASS |
| 10         | 298   | 298     | 0        | 0.00%   | 668.1    | 798.3    | 892.1    | 934.2    | 148.75    | ✓ PASS |
| 20         | 587   | 580     | 7        | 1.19%   | 1650.2   | 2145.3   | 2412.1   | 2934.2   | 145.80    | ✓ PASS |
| 40         | 1102  | 1095    | 7        | 0.64%   | 3412.5   | 5002.1   | 5412.1   | 5834.5   | 45.20     | ✓ PASS |
| 60         | 1245  | 1180    | 65       | 5.22%   | 4521.3   | 6234.2   | 6945.1   | 7234.5   | 42.10     | ✗ FAIL |
```

**How to Read:**
- **p95 (ms)**: 95% of requests completed within this time
  - When p95 > threshold (5000ms), status is FAIL
  - Last PASS = max concurrent users at acceptable latency
- **Error %**: Percentage of failed transactions
  - As concurrency increases, error rate typically increases
- **Throughput**: Transactions per second
  - May slightly decrease at higher concurrency due to resource contention

## Performance Tuning Tips

If your maximum concurrency is lower than expected:

1. **Check Database Performance**
   - Monitor slow queries during load test
   - Ensure proper indexing on frequently queried columns

2. **Check Request/Response Sizes**
   - Minimize JSON payload sizes
   - Use pagination for large result sets

3. **Check Resource Utilization**
   - Monitor CPU, Memory, Disk I/O during test
   - Ensure database connections are pooled efficiently

4. **Review Scenario Complexity**
   - Authenticated purchase is most complex (more API calls)
   - Guest checkout is simpler but requires cart/inventory management
   - Browse-only has lowest overhead

5. **Scale Infrastructure**
   - Add more backend instances
   - Upgrade database resources
   - Use caching for frequently accessed data

## Continuous Monitoring

Recommend running this load test:
- **Before each release** to catch performance regressions
- **After infrastructure changes** to validate improvements
- **Periodically** to establish performance baselines

Track metrics over time to identify trends:

```bash
# Run monthly tests and compare
for month in jan feb mar apr; do
  ./scripts/load-test/run-multi-scenario-test.sh > reports/${month}-report.txt
done
```

## Troubleshooting

### "Target is not reachable" error

**Problem:** Backend is not running or URL is wrong

**Solution:**
```bash
# Check if backend is running
curl http://localhost:8080/api/products

# If not, start backend
cd backend && ./mvnw spring-boot:run
```

### Tests complete but mostly fail

**Problem:** Application logic issues in scenarios

**Solution:**
1. Check backend logs for error messages
2. Run individual API calls manually:
   ```bash
   # Test guest checkout manually
   curl -X GET http://localhost:8080/api/products
   ```
3. Verify test data exists (at least one product)

### Very low throughput

**Problem:** Scenarios may be too resource-intensive

**Solution:**
1. Reduce concurrency levels: `--levels 5,10,15,20`
2. Reduce duration: `--duration 15`
3. Run one scenario at a time to isolate bottleneck

### High error rate at low concurrency

**Problem:** Backend issues or missing resources

**Solution:**
1. Restart backend and database
2. Check disk space and memory
3. Review application logs for errors

## Integration with CI/CD

You can integrate load testing into your CI/CD pipeline:

```yaml
# Example GitHub Actions
- name: Run Load Test
  run: |
    cd /app
    npm run build:backend
    npm run start:backend &
    sleep 10
    node scripts/load-test/multi-scenario-load-test.mjs \
      --duration 20 \
      --levels 10,20,40
    
- name: Check Results
  run: |
    # Parse JSON results and fail if max users below threshold
    node -e "
      const report = require('./backend/logs/load-tests/multi-scenario-load-test-*.json');
      if (report.reports[0].summary.maxConcurrentUsersBeforeThreshold < 20) {
        console.error('Performance regression detected!');
        process.exit(1);
      }
    "
```

## Questions?

Refer to `scripts/load-test/multi-scenario-load-test.mjs` source code for implementation details or use `--help` for command options.

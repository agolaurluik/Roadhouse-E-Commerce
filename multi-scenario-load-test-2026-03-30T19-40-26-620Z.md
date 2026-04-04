# Multi-Scenario Load Test Report

Generated at: 2026-03-30T19:40:26.621Z

## Executive Summary

This report covers 1 realistic user scenarios and validates each run against SLA goals.

| Scenario | Overall | Max Users Passing Goals | Throughput @ Max (tx/s) | Peak Throughput (tx/s) |
| --- | ---: | ---: | ---: | ---: |
| Realistic User Journey | PASS | 100 | 74.32 | 75.28 |

---

## Scenario: Realistic User Journey

**Description:** Start guest session, browse products, and complete purchase in a loop

### Key Results

- **Overall SLA result:** PASS
- **Maximum concurrent users meeting all goals:** 100
- **Transaction throughput at max concurrency:** 74.32 tx/s
- **Peak transaction throughput:** 75.28 tx/s (at 50 concurrent users)
- **First concurrency level failing any goal:** 150
- **Maximum concurrent users before p90 exceeds 5000 ms:** 250
- **First concurrency level breaching 5000 ms p90:** 300

### SLA Goals

- p90 latency <= 2000 ms
- p90 latency <= 5000 ms (max response threshold for early stop)
- concurrency >= 50
- throughput >= 10 tx/s
- success rate >= 98%
- error rate < 5%

### Results by Concurrency

| Concurrency | Total | Success | Failures | Success % | Error % | Avg (ms) | p90 (ms) | p95 (ms) | p99 (ms) | Max (ms) | Throughput (tx/s) | Top Failure | Status |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| 50 | 778 | 778 | 0 | 100.00% | 0.00% | 657.8 | 744.8 | 773.2 | 838.9 | 943.3 | 75.28 | - | ✓ PASS |
| 100 | 787 | 787 | 0 | 100.00% | 0.00% | 1331.2 | 1489.2 | 1563.9 | 1784.5 | 2037.5 | 74.32 | - | ✓ PASS |
| 150 | 750 | 750 | 0 | 100.00% | 0.00% | 2085.7 | 2390.5 | 2496.2 | 2875.4 | 3408.3 | 71.03 | - | ✗ FAIL |
| 200 | 789 | 789 | 0 | 100.00% | 0.00% | 2841.5 | 3233.9 | 3447.9 | 3906.2 | 4766.6 | 69.33 | - | ✗ FAIL |
| 250 | 749 | 745 | 4 | 99.47% | 0.53% | 3672.5 | 4259.5 | 4618.5 | 5183.8 | 5893.4 | 66.66 | Checkout reserve failed: 400 | ✗ FAIL |
| 300 | 855 | 842 | 13 | 98.48% | 1.52% | 4398.1 | 5097.6 | 5395.3 | 6085.7 | 7246.7 | 64.86 | Checkout reserve failed: 400 | ✗ FAIL |

---


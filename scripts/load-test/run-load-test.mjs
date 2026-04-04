#!/usr/bin/env node

import fs from "node:fs/promises";
import path from "node:path";
import process from "node:process";
import { performance } from "node:perf_hooks";

const defaultConfig = {
  baseUrl: process.env.LOAD_TEST_BASE_URL ?? "http://localhost:8080",
  endpoint: process.env.LOAD_TEST_ENDPOINT ?? "/api/products",
  method: (process.env.LOAD_TEST_METHOD ?? "GET").toUpperCase(),
  durationSec: parsePositiveInt(process.env.LOAD_TEST_DURATION_SEC, 30, "LOAD_TEST_DURATION_SEC"),
  warmupSec: parsePositiveInt(process.env.LOAD_TEST_WARMUP_SEC, 5, "LOAD_TEST_WARMUP_SEC"),
  requestTimeoutMs: parsePositiveInt(process.env.LOAD_TEST_TIMEOUT_MS, 10000, "LOAD_TEST_TIMEOUT_MS"),
  cooldownMs: parsePositiveInt(process.env.LOAD_TEST_COOLDOWN_MS, 1000, "LOAD_TEST_COOLDOWN_MS"),
  latencyThresholdMs: parsePositiveInt(process.env.LOAD_TEST_LATENCY_THRESHOLD_MS, 5000, "LOAD_TEST_LATENCY_THRESHOLD_MS"),
  concurrencyLevels: parseConcurrencyLevels(process.env.LOAD_TEST_LEVELS ?? "10,20,40,60,80,100,150"),
  outputDir: process.env.LOAD_TEST_OUTPUT_DIR ?? "backend/logs/load-tests",
  headers: parseHeaders(process.env.LOAD_TEST_HEADERS),
  insecureTls: parseBoolean(process.env.LOAD_TEST_INSECURE, false),
  allowRateLimit: parseBoolean(process.env.LOAD_TEST_ALLOW_RATELIMIT, false),
  body: process.env.LOAD_TEST_BODY
};

const cliArgs = parseArgs(process.argv.slice(2));

if (cliArgs.help || cliArgs.h) {
  printHelp();
  process.exit(0);
}

const config = resolveConfig(defaultConfig, cliArgs);
const targetUrl = new URL(config.endpoint, config.baseUrl).toString();

if (config.insecureTls && targetUrl.startsWith("https://")) {
  process.env.NODE_TLS_REJECT_UNAUTHORIZED = "0";
  console.warn("⚠️ TLS certificate validation disabled for this run.");
}

console.log("Load test configuration:");
console.log(`- Target URL: ${targetUrl}`);
console.log(`- Method: ${config.method}`);
console.log(`- Duration per level: ${config.durationSec}s`);
console.log(`- Warmup: ${config.warmupSec}s`);
console.log(`- Concurrency levels: ${config.concurrencyLevels.join(", ")}`);
console.log(`- Response-time threshold: ${config.latencyThresholdMs}ms (p95)`);

await ensureFetchSupported();
const readiness = await ensureTargetReachable(targetUrl, config);

if (!config.allowRateLimit && readiness.rateLimitDetected) {
  throw new Error(
    "Rate limiting appears enabled on target endpoint (x-ratelimit-limit header detected). " +
      "Load tests are configured to require ratelimit.enabled=false. " +
      "Start backend with --ratelimit.enabled=false or use --allow-rate-limit to override."
  );
}

if (config.warmupSec > 0) {
  await runWarmup(targetUrl, config);
}

const results = [];

for (const concurrency of config.concurrencyLevels) {
  console.log(`\nRunning level: ${concurrency} concurrent users ...`);
  const result = await runLevel(targetUrl, concurrency, config);
  results.push(result);

  console.log(
    `Completed ${concurrency} users | p95=${formatMetric(result.p95LatencyMs, 1)}ms | throughput=${result.successThroughputRps.toFixed(2)} tx/s`
  );

  if (config.cooldownMs > 0) {
    await sleep(config.cooldownMs);
  }
}

const report = buildReport(targetUrl, config, results);
const timestamp = new Date().toISOString().replace(/[:.]/g, "-");
const outputDir = path.resolve(config.outputDir);
const markdownPath = path.join(outputDir, `load-test-report-${timestamp}.md`);
const jsonPath = path.join(outputDir, `load-test-report-${timestamp}.json`);

await fs.mkdir(outputDir, { recursive: true });
await fs.writeFile(markdownPath, renderMarkdownReport(report), "utf8");
await fs.writeFile(jsonPath, JSON.stringify(report, null, 2), "utf8");

console.log("\nLoad testing finished.");
console.log(`- Markdown report: ${markdownPath}`);
console.log(`- JSON report: ${jsonPath}`);

function parseArgs(args) {
  const parsed = {};

  for (let index = 0; index < args.length; index += 1) {
    const token = args[index];
    if (!token.startsWith("--")) {
      continue;
    }

    const trimmed = token.slice(2);
    const splitIndex = trimmed.indexOf("=");

    if (splitIndex !== -1) {
      const key = trimmed.slice(0, splitIndex);
      const value = trimmed.slice(splitIndex + 1);
      parsed[key] = value;
      continue;
    }

    const nextToken = args[index + 1];
    if (nextToken && !nextToken.startsWith("--")) {
      parsed[trimmed] = nextToken;
      index += 1;
    } else {
      parsed[trimmed] = true;
    }
  }

  return parsed;
}

function resolveConfig(base, args) {
  const resolved = { ...base };

  if (args["base-url"]) {
    resolved.baseUrl = args["base-url"];
  }
  if (args.endpoint) {
    resolved.endpoint = args.endpoint;
  }
  if (args.method) {
    resolved.method = String(args.method).toUpperCase();
  }
  if (args.duration) {
    resolved.durationSec = parsePositiveInt(args.duration, resolved.durationSec, "--duration");
  }
  if (args.warmup) {
    resolved.warmupSec = parsePositiveInt(args.warmup, resolved.warmupSec, "--warmup");
  }
  if (args.timeout) {
    resolved.requestTimeoutMs = parsePositiveInt(args.timeout, resolved.requestTimeoutMs, "--timeout");
  }
  if (args.cooldown) {
    resolved.cooldownMs = parsePositiveInt(args.cooldown, resolved.cooldownMs, "--cooldown");
  }
  if (args.threshold) {
    resolved.latencyThresholdMs = parsePositiveInt(args.threshold, resolved.latencyThresholdMs, "--threshold");
  }
  if (args.levels) {
    resolved.concurrencyLevels = parseConcurrencyLevels(args.levels);
  }
  if (args["output-dir"]) {
    resolved.outputDir = args["output-dir"];
  }
  if (args.headers) {
    resolved.headers = parseHeaders(args.headers);
  }
  if (args.body !== undefined) {
    resolved.body = String(args.body);
  }
  if (args.insecure !== undefined) {
    resolved.insecureTls = parseBoolean(args.insecure, true);
  }
  if (args["allow-rate-limit"] !== undefined) {
    resolved.allowRateLimit = parseBoolean(args["allow-rate-limit"], true);
  }

  return resolved;
}

function parsePositiveInt(value, fallback, label) {
  if (value === undefined || value === null || value === "") {
    return fallback;
  }

  const parsed = Number.parseInt(String(value), 10);
  if (!Number.isFinite(parsed) || parsed <= 0) {
    throw new Error(`${label} must be a positive integer. Received: ${value}`);
  }

  return parsed;
}

function parseConcurrencyLevels(value) {
  if (!value) {
    throw new Error("Concurrency levels must not be empty.");
  }

  const levels = String(value)
    .split(",")
    .map((entry) => entry.trim())
    .filter(Boolean)
    .map((entry) => parsePositiveInt(entry, null, "Concurrency level"));

  if (levels.length === 0) {
    throw new Error("At least one concurrency level is required.");
  }

  return [...new Set(levels)].sort((left, right) => left - right);
}

function parseBoolean(value, fallback) {
  if (value === undefined || value === null || value === "") {
    return fallback;
  }

  const normalized = String(value).trim().toLowerCase();
  if (["1", "true", "yes", "on"].includes(normalized)) {
    return true;
  }
  if (["0", "false", "no", "off"].includes(normalized)) {
    return false;
  }

  return fallback;
}

function parseHeaders(value) {
  if (!value) {
    return { Accept: "application/json" };
  }

  let parsed;
  try {
    parsed = JSON.parse(String(value));
  } catch {
    throw new Error("Headers must be valid JSON, for example '{\"Accept\":\"application/json\"}'.");
  }

  if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
    throw new Error("Headers must be a JSON object.");
  }

  return Object.entries(parsed).reduce((accumulator, [key, headerValue]) => {
    accumulator[String(key)] = String(headerValue);
    return accumulator;
  }, {});
}

async function ensureFetchSupported() {
  if (typeof fetch === "function") {
    return;
  }

  throw new Error("Global fetch is not available. Use Node.js 18+ to run this script.");
}

async function ensureTargetReachable(targetUrl, config) {
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), config.requestTimeoutMs);

  try {
    const response = await fetch(targetUrl, {
      method: config.method,
      headers: config.headers,
      body: allowRequestBody(config.method) ? config.body : undefined,
      signal: controller.signal
    });
    await response.arrayBuffer();
    return {
      rateLimitDetected:
        response.headers.has("x-ratelimit-limit") ||
        response.headers.has("x-ratelimit-remaining") ||
        response.status === 429
    };
  } catch (error) {
    throw new Error(`Target is not reachable (${targetUrl}). ${error?.message ?? error}`);
  } finally {
    clearTimeout(timeoutId);
  }
}

async function runWarmup(targetUrl, config) {
  console.log(`\nWarmup for ${config.warmupSec}s ...`);

  const deadline = Date.now() + config.warmupSec * 1000;
  while (Date.now() < deadline) {
    const controller = new AbortController();
    const timeoutId = setTimeout(() => controller.abort(), config.requestTimeoutMs);
    try {
      const response = await fetch(targetUrl, {
        method: config.method,
        headers: config.headers,
        body: allowRequestBody(config.method) ? config.body : undefined,
        signal: controller.signal
      });
      await response.arrayBuffer();
    } catch {
      // Ignore warmup failures
    } finally {
      clearTimeout(timeoutId);
    }
  }
}

async function runLevel(targetUrl, concurrency, config) {
  const startedAt = performance.now();
  const stopAt = startedAt + config.durationSec * 1000;

  let successCount = 0;
  let failureCount = 0;
  let timeoutCount = 0;
  let rateLimitedCount = 0;
  let latencySumMs = 0;
  let maxLatencyMs = 0;
  const successfulLatencies = [];

  async function worker() {
    while (performance.now() < stopAt) {
      const requestStartedAt = performance.now();
      const controller = new AbortController();
      let timeoutTriggered = false;
      const timeoutId = setTimeout(() => {
        timeoutTriggered = true;
        controller.abort();
      }, config.requestTimeoutMs);

      let succeeded = false;

      try {
        const response = await fetch(targetUrl, {
          method: config.method,
          headers: config.headers,
          body: allowRequestBody(config.method) ? config.body : undefined,
          signal: controller.signal
        });
        succeeded = response.ok;
        if (response.status === 429) {
          rateLimitedCount += 1;
        }
        await response.arrayBuffer();
      } catch {
        if (timeoutTriggered) {
          timeoutCount += 1;
        }
      } finally {
        clearTimeout(timeoutId);
      }

      const latency = performance.now() - requestStartedAt;
      if (latency > maxLatencyMs) {
        maxLatencyMs = latency;
      }

      if (succeeded) {
        successCount += 1;
        successfulLatencies.push(latency);
        latencySumMs += latency;
      } else {
        failureCount += 1;
      }
    }
  }

  const workers = Array.from({ length: concurrency }, () => worker());
  await Promise.all(workers);

  const elapsedSec = (performance.now() - startedAt) / 1000;
  const totalRequests = successCount + failureCount;
  const sortedSuccessfulLatencies = [...successfulLatencies].sort((left, right) => left - right);
  const errorRatePct = totalRequests === 0 ? 0 : (failureCount / totalRequests) * 100;

  return {
    concurrency,
    elapsedSec,
    totalRequests,
    successCount,
    failureCount,
    timeoutCount,
    rateLimitedCount,
    errorRatePct,
    throughputRps: elapsedSec === 0 ? 0 : totalRequests / elapsedSec,
    successThroughputRps: elapsedSec === 0 ? 0 : successCount / elapsedSec,
    avgLatencyMs: successCount === 0 ? null : latencySumMs / successCount,
    p50LatencyMs: successCount === 0 ? null : percentile(sortedSuccessfulLatencies, 50),
    p95LatencyMs: successCount === 0 ? null : percentile(sortedSuccessfulLatencies, 95),
    p99LatencyMs: successCount === 0 ? null : percentile(sortedSuccessfulLatencies, 99),
    maxLatencyMs
  };
}

function percentile(sortedValues, percentileValue) {
  if (sortedValues.length === 0) {
    return 0;
  }
  if (sortedValues.length === 1) {
    return sortedValues[0];
  }

  const rank = (percentileValue / 100) * (sortedValues.length - 1);
  const lowerIndex = Math.floor(rank);
  const upperIndex = Math.ceil(rank);

  if (lowerIndex === upperIndex) {
    return sortedValues[lowerIndex];
  }

  const weight = rank - lowerIndex;
  return sortedValues[lowerIndex] + (sortedValues[upperIndex] - sortedValues[lowerIndex]) * weight;
}

function buildReport(targetUrl, config, results) {
  const threshold = config.latencyThresholdMs;
  const firstBreach = results.find((item) => item.p95LatencyMs === null || item.p95LatencyMs > threshold) ?? null;
  const passingLevels = results.filter((item) => item.p95LatencyMs !== null && item.p95LatencyMs <= threshold);
  const maxSafeLevel = passingLevels.length > 0 ? passingLevels[passingLevels.length - 1] : null;
  const totalRateLimitedResponses = results.reduce(
    (current, item) => current + item.rateLimitedCount,
    0
  );

  let peakThroughput = null;
  for (const item of results) {
    if (!peakThroughput || item.successThroughputRps > peakThroughput.successThroughputRps) {
      peakThroughput = item;
    }
  }

  const augmentedResults = results.map((item) => ({
    ...item,
    meetsLatencyThreshold: item.p95LatencyMs !== null && item.p95LatencyMs <= threshold
  }));

  return {
    generatedAt: new Date().toISOString(),
    targetUrl,
    method: config.method,
    threshold: {
      metric: "p95LatencyMs",
      limitMs: threshold
    },
    config: {
      durationSec: config.durationSec,
      warmupSec: config.warmupSec,
      requestTimeoutMs: config.requestTimeoutMs,
      cooldownMs: config.cooldownMs,
      concurrencyLevels: config.concurrencyLevels,
      outputDir: path.resolve(config.outputDir)
    },
    summary: {
      maxConcurrentUsersBeforeThreshold: maxSafeLevel?.concurrency ?? 0,
      throughputAtMaxConcurrentUsersTxPerSec: maxSafeLevel?.successThroughputRps ?? 0,
      firstConcurrencyExceedingThreshold: firstBreach?.concurrency ?? null,
      peakThroughputTxPerSec: peakThroughput?.successThroughputRps ?? 0,
      peakThroughputAtConcurrency: peakThroughput?.concurrency ?? null,
      totalRateLimitedResponses
    },
    results: augmentedResults
  };
}

function renderMarkdownReport(report) {
  const summary = report.summary;
  const thresholdSeconds = report.threshold.limitMs / 1000;
  const firstBreach =
    summary.firstConcurrencyExceedingThreshold === null
      ? "Not reached in tested levels"
      : String(summary.firstConcurrencyExceedingThreshold);

  const tableRows = report.results
    .map((result) => {
      const thresholdStatus = result.meetsLatencyThreshold ? "PASS" : "FAIL";
      return `| ${result.concurrency} | ${result.totalRequests} | ${result.successCount} | ${result.failureCount} | ${result.rateLimitedCount} | ${result.errorRatePct.toFixed(2)}% | ${formatMetric(result.avgLatencyMs, 1)} | ${formatMetric(result.p95LatencyMs, 1)} | ${formatMetric(result.p99LatencyMs, 1)} | ${formatMetric(result.maxLatencyMs, 1)} | ${result.throughputRps.toFixed(2)} | ${result.successThroughputRps.toFixed(2)} | ${thresholdStatus} |`;
    })
    .join("\n");

  return `# Load Test Report

Generated at: ${report.generatedAt}

## Target

- URL: ${report.targetUrl}
- Method: ${report.method}
- Threshold: p95 latency <= ${report.threshold.limitMs} ms
- Duration per level: ${report.config.durationSec}s

## Key Results

- Maximum concurrent users before response time exceeds ${thresholdSeconds} seconds (p95): **${summary.maxConcurrentUsersBeforeThreshold}**
- Transaction throughput at that concurrency: **${summary.throughputAtMaxConcurrentUsersTxPerSec.toFixed(2)} tx/s**
- Peak transaction throughput: **${summary.peakThroughputTxPerSec.toFixed(2)} tx/s** at **${summary.peakThroughputAtConcurrency ?? "N/A"}** concurrent users
- First concurrency level exceeding threshold: **${firstBreach}**
- HTTP 429 responses observed: **${summary.totalRateLimitedResponses}**

## Results by Concurrency

| Concurrent Users | Total Requests | Success | Failures | HTTP 429 | Error Rate | Avg Latency (ms) | p95 Latency (ms) | p99 Latency (ms) | Max Latency (ms) | Throughput (req/s) | Successful Throughput (tx/s) | Threshold |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
${tableRows}
`;
}

function allowRequestBody(method) {
  return !["GET", "HEAD"].includes(method);
}

function formatMetric(value, decimals) {
  if (value === null || value === undefined || !Number.isFinite(value)) {
    return "N/A";
  }

  return value.toFixed(decimals);
}

function sleep(milliseconds) {
  return new Promise((resolve) => {
    setTimeout(resolve, milliseconds);
  });
}

function printHelp() {
  console.log(`Usage: node scripts/load-test/run-load-test.mjs [options]

Options:
  --base-url <url>       Base URL (default: http://localhost:8080)
  --endpoint <path>      Endpoint path (default: /api/products)
  --method <verb>        HTTP method (default: GET)
  --duration <seconds>   Test duration per level (default: 30)
  --warmup <seconds>     Warmup duration (default: 5)
  --levels <csv>         Concurrency levels (default: 10,20,40,60,80,100,150)
  --threshold <ms>       p95 latency threshold in ms (default: 5000)
  --timeout <ms>         Request timeout in ms (default: 10000)
  --cooldown <ms>        Delay between levels (default: 1000)
  --headers <json>       Request headers as JSON
  --body <string>        Request body for non-GET methods
  --output-dir <path>    Output directory (default: backend/logs/load-tests)
  --insecure             Disable TLS cert verification (use only for local self-signed certs)
  --allow-rate-limit     Allow run even if target endpoint exposes rate-limit headers
  --help                 Show this help

Environment variables:
  LOAD_TEST_BASE_URL
  LOAD_TEST_ENDPOINT
  LOAD_TEST_METHOD
  LOAD_TEST_DURATION_SEC
  LOAD_TEST_WARMUP_SEC
  LOAD_TEST_LEVELS
  LOAD_TEST_LATENCY_THRESHOLD_MS
  LOAD_TEST_TIMEOUT_MS
  LOAD_TEST_COOLDOWN_MS
  LOAD_TEST_HEADERS
  LOAD_TEST_BODY
  LOAD_TEST_OUTPUT_DIR
  LOAD_TEST_ALLOW_RATELIMIT
  LOAD_TEST_INSECURE`);
}
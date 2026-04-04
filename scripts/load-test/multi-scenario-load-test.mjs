#!/usr/bin/env node

import fs from "node:fs/promises";
import path from "node:path";
import process from "node:process";
import { performance } from "node:perf_hooks";

// ============================================================================
// Multi-Scenario Load Test
// Default behavior runs one realistic repeated user journey (session, browse, purchase)
// Reports SLA pass/fail against target goals (p90, concurrency, throughput, success, error)
// ============================================================================

const defaultConfig = {
  baseUrl: process.env.LOAD_TEST_BASE_URL ?? "http://localhost:8080",
  durationSec: parsePositiveInt(process.env.LOAD_TEST_DURATION_SEC, 30, "LOAD_TEST_DURATION_SEC"),
  warmupSec: parsePositiveInt(process.env.LOAD_TEST_WARMUP_SEC, 5, "LOAD_TEST_WARMUP_SEC"),
  requestTimeoutMs: parsePositiveInt(process.env.LOAD_TEST_TIMEOUT_MS, 10000, "LOAD_TEST_TIMEOUT_MS"),
  cooldownMs: parsePositiveInt(process.env.LOAD_TEST_COOLDOWN_MS, 1000, "LOAD_TEST_COOLDOWN_MS"),
  latencyThresholdMs: parsePositiveInt(process.env.LOAD_TEST_LATENCY_THRESHOLD_MS, 2000, "LOAD_TEST_LATENCY_THRESHOLD_MS"),
  concurrencyLevels: parseConcurrencyLevels(process.env.LOAD_TEST_LEVELS ?? "20,50,100,150,200"),
  outputDir: process.env.LOAD_TEST_OUTPUT_DIR ?? "backend/logs/load-tests",
  insecureTls: parseBoolean(process.env.LOAD_TEST_INSECURE, false),
  allowRateLimit: parseBoolean(process.env.LOAD_TEST_ALLOW_RATELIMIT, false),
  scenarios: (process.env.LOAD_TEST_SCENARIOS ?? "realistic-journey").split(",").map(s => s.trim()),
  maxResponseTimeMs: parsePositiveInt(process.env.LOAD_TEST_MAX_RESPONSE_MS, 5000, "LOAD_TEST_MAX_RESPONSE_MS"),
  stopAtMaxResponseTimeBreach: parseBoolean(process.env.LOAD_TEST_STOP_AT_MAX_RESPONSE_BREACH, true),
  goals: {
    p90LatencyMs: parsePositiveInt(process.env.LOAD_TEST_GOAL_P90_MS, 2000, "LOAD_TEST_GOAL_P90_MS"),
    minConcurrentUsers: parsePositiveInt(process.env.LOAD_TEST_GOAL_MIN_CONCURRENCY, 50, "LOAD_TEST_GOAL_MIN_CONCURRENCY"),
    minThroughputTps: parsePositiveInt(process.env.LOAD_TEST_GOAL_MIN_THROUGHPUT, 10, "LOAD_TEST_GOAL_MIN_THROUGHPUT"),
    minSuccessRatePct: parsePositiveInt(process.env.LOAD_TEST_GOAL_MIN_SUCCESS_RATE, 98, "LOAD_TEST_GOAL_MIN_SUCCESS_RATE"),
    maxErrorRatePct: parsePositiveInt(process.env.LOAD_TEST_GOAL_MAX_ERROR_RATE, 5, "LOAD_TEST_GOAL_MAX_ERROR_RATE")
  }
};

const cliArgs = parseArgs(process.argv.slice(2));

if (cliArgs.help || cliArgs.h) {
  printHelp();
  process.exit(0);
}

const config = resolveConfig(defaultConfig, cliArgs);

if (config.insecureTls && config.baseUrl.startsWith("https://")) {
  process.env.NODE_TLS_REJECT_UNAUTHORIZED = "0";
  console.warn("⚠️ TLS certificate validation disabled for this run.");
}

console.log("Multi-Scenario Load Test Configuration:");
console.log(`- Target Base URL: ${config.baseUrl}`);
console.log(`- Scenarios: ${config.scenarios.join(", ")}`);
console.log(`- Duration per level: ${config.durationSec}s`);
console.log(`- Warmup: ${config.warmupSec}s`);
console.log(`- Concurrency levels: ${config.concurrencyLevels.join(", ")}`);
console.log(`- Max response-time threshold (p90): ${config.maxResponseTimeMs}ms`);
console.log(`- Stop when threshold is breached: ${config.stopAtMaxResponseTimeBreach ? "yes" : "no"}`);
console.log(`- Response-time goal: p90 <= ${config.goals.p90LatencyMs}ms`);
console.log(`- Throughput goal: >= ${config.goals.minThroughputTps} tx/s`);
console.log(`- Success rate goal: >= ${config.goals.minSuccessRatePct}%`);
console.log(`- Error rate goal: < ${config.goals.maxErrorRatePct}%`);
console.log(`- Concurrency goal: >= ${config.goals.minConcurrentUsers} users`);
console.log("");

await ensureFetchSupported();
await ensureTargetReachable(config.baseUrl, config);

const scenarioDefinitions = {
  "realistic-journey": {
    name: "Realistic User Journey",
    description: "Start guest session, browse products, and complete purchase in a loop",
    handler: runRealisticJourneyFlow
  },
  "product-list": {
    name: "Product List",
    description: "GET /api/products - baseline catalog browsing",
    handler: runProductListFlow
  },
  "product-detail": {
    name: "Product Detail Lookup",
    description: "GET /api/products - browse then view single product",
    handler: runProductDetailFlow
  },
  "guest-checkout": {
    name: "Guest Checkout Flow",
    description: "Browse, create guest cart, add item, checkout",
    handler: runGuestCheckoutFlow
  },
  "browse-only": {
    name: "Browse Categories & Products",
    description: "Browse categories and product listings",
    handler: runBrowseOnlyFlow
  },
  "authenticated-purchase": {
    name: "Authenticated Purchase",
    description: "Login, browse, add to cart, checkout",
    handler: runAuthenticatedPurchaseFlow
  }
};

const allReports = [];

for (const scenarioName of config.scenarios) {
  if (!scenarioDefinitions[scenarioName]) {
    console.warn(`⚠️ Unknown scenario: ${scenarioName}`);
    continue;
  }

  const scenario = scenarioDefinitions[scenarioName];
  console.log(`\n${"=".repeat(80)}`);
  console.log(`Testing Scenario: ${scenario.name}`);
  console.log(`Description: ${scenario.description}`);
  console.log(`${"=".repeat(80)}\n`);

  if (config.warmupSec > 0) {
    console.log(`Warmup for ${config.warmupSec}s ...`);
    for (let i = 0; i < 3; i++) {
      try {
        await scenario.handler(config, 1);
      } catch {
        // Ignore warmup errors
      }
    }
  }

  const results = [];

  for (const concurrency of config.concurrencyLevels) {
    process.stdout.write(`Running level: ${concurrency} concurrent users ...`);
    const result = await runLevel(scenario.handler, concurrency, config);
    results.push(result);

    const status = result.meetsAllGoals ? "✓" : "✗";
    console.log(
      ` ${status} p90=${formatMetric(result.p90LatencyMs, 1)}ms | throughput=${result.successThroughputRps.toFixed(2)} tx/s | success=${result.successRatePct.toFixed(2)}% | error=${result.errorRatePct.toFixed(2)}%`
    );

    if (
      config.stopAtMaxResponseTimeBreach &&
      result.p90LatencyMs !== null &&
      result.p90LatencyMs > config.maxResponseTimeMs
    ) {
      console.log(
        `Stopping this scenario: p90 ${result.p90LatencyMs.toFixed(1)}ms exceeded max response threshold ${config.maxResponseTimeMs}ms at ${concurrency} users.`
      );
      break;
    }

    if (config.cooldownMs > 0) {
      await sleep(config.cooldownMs);
    }
  }

  const report = buildReport(config, scenario, results);
  allReports.push(report);
}

const timestamp = new Date().toISOString().replace(/[:.]/g, "-");
const outputDir = path.resolve(config.outputDir);
const markdownPath = path.join(outputDir, `multi-scenario-load-test-${timestamp}.md`);
const jsonPath = path.join(outputDir, `multi-scenario-load-test-${timestamp}.json`);

await fs.mkdir(outputDir, { recursive: true });
await fs.writeFile(markdownPath, renderCombinedMarkdownReport(allReports), "utf8");
await fs.writeFile(jsonPath, JSON.stringify({ timestamp, reports: allReports }, null, 2), "utf8");

console.log("\n" + "=".repeat(80));
console.log("Load testing finished.");
console.log(`- Markdown report: ${markdownPath}`);
console.log(`- JSON report: ${jsonPath}`);
console.log("=".repeat(80));

// ============================================================================
// Scenario Implementations
// ============================================================================

async function runProductListFlow(config, concurrency) {
  // Simple GET /api/products
  const url = new URL("/api/products", config.baseUrl).toString();
  const resp = await fetchWithTimeout(url, { method: "GET" }, config);
  if (!resp.ok) throw new Error(`Failed: ${resp.status}`);
  const data = await resp.json();
  if (!Array.isArray(data)) throw new Error("Expected array response");
}

async function runProductDetailFlow(config, concurrency) {
  // 1. List products
  const listUrl = new URL("/api/products", config.baseUrl).toString();
  const listResp = await fetchWithTimeout(listUrl, { method: "GET" }, config);
  if (!listResp.ok) throw new Error(`Failed to list: ${listResp.status}`);
  const products = await listResp.json();
  
  if (!Array.isArray(products) || products.length === 0) {
    throw new Error("No products");
  }

  // 2. Get random product detail
  const product = products[Math.floor(Math.random() * products.length)];
  const detailUrl = new URL(`/api/products/${product.id}`, config.baseUrl).toString();
  const detailResp = await fetchWithTimeout(detailUrl, { method: "GET" }, config);
  if (!detailResp.ok) throw new Error(`Failed to get detail: ${detailResp.status}`);
}

async function runRealisticJourneyFlow(config, concurrency, state) {
  const baseUrl = config.baseUrl;

  // 1) Start session once per virtual user (guest token).
  if (!state.guestToken) {
    const createCartUrl = new URL("/api/cart/guest", baseUrl).toString();
    const createCartResp = await fetchWithTimeout(createCartUrl, { method: "POST" }, config);
    if (!createCartResp.ok) throw new Error(`Failed to create guest session: ${createCartResp.status}`);
    const guestData = await createCartResp.json();
    if (!guestData?.guestToken) throw new Error("Missing guest token");
    state.guestToken = guestData.guestToken;
  }

  const guestHeaders = {
    "X-Guest-Token": state.guestToken,
    "Content-Type": "application/json"
  };

  // 2) Browse catalog (list + detail + search).
  const listUrl = new URL("/api/products", baseUrl).toString();
  const listResp = await fetchWithTimeout(listUrl, { method: "GET" }, config);
  if (!listResp.ok) throw new Error(`Failed to list products: ${listResp.status}`);
  const products = await listResp.json();
  if (!Array.isArray(products) || products.length === 0) {
    throw new Error("No products available");
  }

  const inStockProducts = products.filter((product) => Number(product?.stockQuantity ?? 0) > 0);
  if (inStockProducts.length === 0) {
    throw new Error("No in-stock products available for purchase flow");
  }

  const selectedProduct = inStockProducts[Math.floor(Math.random() * inStockProducts.length)];
  const detailUrl = new URL(`/api/products/${selectedProduct.id}`, baseUrl).toString();
  const detailResp = await fetchWithTimeout(detailUrl, { method: "GET" }, config);
  if (!detailResp.ok) throw new Error(`Failed to get product detail: ${detailResp.status}`);

  const searchUrl = new URL("/api/products/search?q=guitar", baseUrl).toString();
  const searchResp = await fetchWithTimeout(searchUrl, { method: "GET" }, config);
  if (!searchResp.ok) throw new Error(`Failed to search products: ${searchResp.status}`);

  // 3) Purchase flow (clear cart, add item, checkout, clear cart).
  const clearCartUrl = new URL("/api/cart/guest/items", baseUrl).toString();
  const clearResp = await fetchWithTimeout(clearCartUrl, { method: "DELETE", headers: guestHeaders }, config);
  if (!(clearResp.ok || clearResp.status === 204)) {
    throw new Error(`Failed to clear cart: ${clearResp.status}`);
  }

  const addItemUrl = new URL("/api/cart/guest/items", baseUrl).toString();
  const addResp = await fetchWithTimeout(
    addItemUrl,
    {
      method: "POST",
      headers: guestHeaders,
      body: JSON.stringify({ productId: selectedProduct.id, quantity: 1 })
    },
    config
  );
  if (!addResp.ok) throw new Error(`Failed to add item to cart: ${addResp.status}`);

  // Reserve + release simulates purchase attempt without permanently depleting stock.
  const reserveUrl = new URL("/api/checkout/reserve", baseUrl).toString();
  const reserveResp = await fetchWithTimeout(reserveUrl, { method: "POST", headers: guestHeaders }, config);
  if (!reserveResp.ok) {
    if (reserveResp.status === 401 || reserveResp.status === 403 || reserveResp.status === 400) {
      state.guestToken = null;
    }
    throw new Error(`Checkout reserve failed: ${reserveResp.status}`);
  }

  const releaseUrl = new URL("/api/checkout/release", baseUrl).toString();
  const releaseResp = await fetchWithTimeout(releaseUrl, { method: "POST", headers: guestHeaders }, config);
  if (!releaseResp.ok) {
    throw new Error(`Checkout release failed: ${releaseResp.status}`);
  }

  const postClearResp = await fetchWithTimeout(clearCartUrl, { method: "DELETE", headers: guestHeaders }, config);
  if (!(postClearResp.ok || postClearResp.status === 204)) {
    throw new Error(`Failed to clear cart after checkout: ${postClearResp.status}`);
  }
}

async function runGuestCheckoutFlow(config, concurrency) {
  const baseUrl = config.baseUrl;
  
  // 1. Browse products
  const listUrl = new URL("/api/products", baseUrl).toString();
  const listResp = await fetchWithTimeout(listUrl, { method: "GET" }, config);
  if (!listResp.ok) throw new Error(`Failed to list products: ${listResp.status}`);
  const products = await listResp.json();

  if (!Array.isArray(products) || products.length === 0) {
    throw new Error("No products available");
  }

  // 2. Get a random product
  const product = products[Math.floor(Math.random() * products.length)];

  // 3. Create guest cart
  const createCartUrl = new URL("/api/cart/guest", baseUrl).toString();
  const createCartResp = await fetchWithTimeout(createCartUrl, { method: "POST" }, config);
  if (!createCartResp.ok) throw new Error(`Failed to create guest cart: ${createCartResp.status}`);
  const guestCartData = await createCartResp.json();
  const guestToken = guestCartData?.guestToken;
  
  if (!guestToken) {
    throw new Error("No guest token received");
  }

  // 4. Add item to guest cart
  const addItemUrl = new URL("/api/cart/guest/items", baseUrl).toString();
  const addResp = await fetchWithTimeout(
    addItemUrl,
    {
      method: "POST",
      headers: { 
        "Content-Type": "application/json",
        "X-Guest-Token": guestToken
      },
      body: JSON.stringify({ productId: product.id, quantity: 1 })
    },
    config
  );
  if (!addResp.ok) throw new Error(`Failed to add item to cart: ${addResp.status}`);

  // 5. Get shipping options
  const shippingUrl = new URL("/api/checkout/shipping-options", baseUrl).toString();
  const shippingResp = await fetchWithTimeout(shippingUrl, { method: "GET" }, config);
  if (!shippingResp.ok) throw new Error(`Failed to get shipping options: ${shippingResp.status}`);

  // 6. Checkout
  const checkoutUrl = new URL("/api/checkout", baseUrl).toString();
  const checkoutResp = await fetchWithTimeout(
    checkoutUrl,
    {
      method: "POST",
      headers: { 
        "Content-Type": "application/json",
        "X-Guest-Token": guestToken
      },
      body: JSON.stringify({
        shippingAddress: {
          line1: "123 Main St",
          city: "Anytown",
          region: "State",
          postalCode: "12345",
          country: "US"
        },
        shippingOptionId: "itella-courier",
        email: `guest-${Date.now()}-${Math.random().toString(36).substring(7)}@example.com`,
        firstName: "Guest",
        lastName: "User",
        phone: "1234567890"
      })
    },
    config
  );

  if (!checkoutResp.ok) {
    throw new Error(`Checkout failed: ${checkoutResp.status}`);
  }
}

async function runBrowseOnlyFlow(config, concurrency) {
  const baseUrl = config.baseUrl;

  // 1. Browse categories
  const categoriesUrl = new URL("/api/categories", baseUrl).toString();
  const catResp = await fetchWithTimeout(categoriesUrl, { method: "GET" }, config);
  if (!catResp.ok) throw new Error(`Failed to list categories: ${catResp.status}`);
  const categories = await catResp.json();

  // 2. Browse products
  const productsUrl = new URL("/api/products", baseUrl).toString();
  const prodResp = await fetchWithTimeout(productsUrl, { method: "GET" }, config);
  if (!prodResp.ok) throw new Error(`Failed to list products: ${prodResp.status}`);
  const products = await prodResp.json();

  // 3. View random product details
  if (Array.isArray(products) && products.length > 0) {
    const product = products[Math.floor(Math.random() * products.length)];
    const productDetailUrl = new URL(`/api/products/${product.id}`, baseUrl).toString();
    await fetchWithTimeout(productDetailUrl, { method: "GET" }, config);
  }

  // 4. Search products
  const searchUrl = new URL("/api/products/search?q=guitar", baseUrl).toString();
  await fetchWithTimeout(searchUrl, { method: "GET" }, config);
}

async function runAuthenticatedPurchaseFlow(config, concurrency) {
  const baseUrl = config.baseUrl;

  // 1. Register/Login
  const email = `user-${Date.now()}-${Math.random().toString(36).substring(7)}@example.com`;
  const password = "TestPassword123!";

  const registerUrl = new URL("/api/auth/register", baseUrl).toString();
  const registerResp = await fetchWithTimeout(
    registerUrl,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        firstName: "Test",
        lastName: "User",
        email: email,
        password: password
      })
    },
    config
  );

  let accessToken;
  
  if (registerResp.status === 409) {
    // User already exists, login
    const loginUrl = new URL("/api/auth/login", baseUrl).toString();
    const loginResp = await fetchWithTimeout(
      loginUrl,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          email: email,
          password: password
        })
      },
      config
    );

    if (!loginResp.ok) {
      throw new Error(`Login failed: ${loginResp.status}`);
    }

    const loginData = await loginResp.json();
    accessToken = loginData.accessToken;
  } else if (registerResp.ok) {
    const registerData = await registerResp.json();
    accessToken = registerData.accessToken;
  } else {
    throw new Error(`Registration failed: ${registerResp.status}`);
  }

  const authHeaders = {
    "Authorization": `Bearer ${accessToken}`,
    "Content-Type": "application/json"
  };

  // 2. Get user profile
  const meUrl = new URL("/api/user/me", baseUrl).toString();
  await fetchWithTimeout(meUrl, { method: "GET", headers: authHeaders }, config);

  // 3. Browse products
  const productsUrl = new URL("/api/products", baseUrl).toString();
  const prodResp = await fetchWithTimeout(productsUrl, { method: "GET", headers: authHeaders }, config);
  if (!prodResp.ok) throw new Error(`Failed to list products: ${prodResp.status}`);
  const products = await prodResp.json();

  // 4. Add to cart
  if (Array.isArray(products) && products.length > 0) {
    const product = products[Math.floor(Math.random() * products.length)];
    const addItemUrl = new URL("/api/cart/me/items", baseUrl).toString();
    await fetchWithTimeout(
      addItemUrl,
      {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ productId: product.id, quantity: 1 })
      },
      config
    );
  }

  // 5. Get cart
  const cartUrl = new URL("/api/cart/me", baseUrl).toString();
  await fetchWithTimeout(cartUrl, { method: "GET", headers: authHeaders }, config);

  // 6. Get shipping options
  const shippingUrl = new URL("/api/checkout/shipping-options", baseUrl).toString();
  await fetchWithTimeout(shippingUrl, { method: "GET", headers: authHeaders }, config);

  // 7. Checkout
  const checkoutUrl = new URL("/api/checkout", baseUrl).toString();
  await fetchWithTimeout(
    checkoutUrl,
    {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({
        shippingAddress: {
          line1: "123 Main St",
          city: "Anytown",
          region: "State",
          postalCode: "12345",
          country: "US"
        },
        shippingOptionId: "itella-courier"
      })
    },
    config
  );
}

// ============================================================================
// Core Load Test Engine
// ============================================================================

async function runLevel(scenarioHandler, concurrency, config) {
  const startedAt = performance.now();
  const stopAt = startedAt + config.durationSec * 1000;

  let successCount = 0;
  let failureCount = 0;
  const successfulLatencies = [];
  const failureReasons = new Map();

  async function worker(workerId) {
    const workerState = {
      workerId,
      guestToken: null,
      guestEmail: `guest-${workerId}-${Date.now()}@example.com`
    };

    while (performance.now() < stopAt) {
      const requestStartedAt = performance.now();
      let succeeded = false;

      try {
        await scenarioHandler(config, concurrency, workerState);
        succeeded = true;
      } catch (error) {
        const reason = error?.message ? String(error.message) : "Unknown error";
        const current = failureReasons.get(reason) ?? 0;
        failureReasons.set(reason, current + 1);
      }

      const latency = performance.now() - requestStartedAt;

      if (succeeded) {
        successCount += 1;
        successfulLatencies.push(latency);
      } else {
        failureCount += 1;
      }
    }
  }

  const workers = Array.from({ length: concurrency }, (_, index) => worker(index + 1));
  await Promise.all(workers);

  const elapsedSec = (performance.now() - startedAt) / 1000;
  const totalRequests = successCount + failureCount;
  const sortedSuccessfulLatencies = [...successfulLatencies].sort((left, right) => left - right);
  const errorRatePct = totalRequests === 0 ? 0 : (failureCount / totalRequests) * 100;
  const successRatePct = totalRequests === 0 ? 0 : (successCount / totalRequests) * 100;

  const p90LatencyMs = successCount === 0 ? null : percentile(sortedSuccessfulLatencies, 90);
  const meetsLatencyGoal = p90LatencyMs !== null && p90LatencyMs <= config.goals.p90LatencyMs;
  const meetsThroughputGoal = (elapsedSec === 0 ? 0 : successCount / elapsedSec) >= config.goals.minThroughputTps;
  const meetsSuccessGoal = successRatePct >= config.goals.minSuccessRatePct;
  const meetsErrorGoal = errorRatePct < config.goals.maxErrorRatePct;

  return {
    concurrency,
    elapsedSec,
    totalRequests,
    successCount,
    failureCount,
    successRatePct,
    errorRatePct,
    throughputRps: elapsedSec === 0 ? 0 : totalRequests / elapsedSec,
    successThroughputRps: elapsedSec === 0 ? 0 : successCount / elapsedSec,
    avgLatencyMs: successCount === 0 ? null : successfulLatencies.reduce((a, b) => a + b) / successCount,
    p50LatencyMs: successCount === 0 ? null : percentile(sortedSuccessfulLatencies, 50),
    p90LatencyMs,
    p95LatencyMs: successCount === 0 ? null : percentile(sortedSuccessfulLatencies, 95),
    p99LatencyMs: successCount === 0 ? null : percentile(sortedSuccessfulLatencies, 99),
    maxLatencyMs: successCount === 0 ? 0 : Math.max(...successfulLatencies),
    failureReasons: Array.from(failureReasons.entries())
      .sort((left, right) => right[1] - left[1])
      .slice(0, 5)
      .map(([reason, count]) => ({ reason, count })),
    meetsLatencyGoal,
    meetsThroughputGoal,
    meetsSuccessGoal,
    meetsErrorGoal,
    meetsAllGoals: meetsLatencyGoal && meetsThroughputGoal && meetsSuccessGoal && meetsErrorGoal
  };
}

// ============================================================================
// Report Generation
// ============================================================================

function buildReport(config, scenario, results) {
  const passingLevels = results.filter((item) => item.meetsAllGoals);
  const maxGoalPassingLevel = passingLevels.length > 0 ? passingLevels[passingLevels.length - 1] : null;
  const firstGoalFailure = results.find((item) => !item.meetsAllGoals) ?? null;
  const firstMaxResponseBreach =
    results.find((item) => item.p90LatencyMs !== null && item.p90LatencyMs > config.maxResponseTimeMs) ?? null;
  const levelsWithinMaxResponse =
    results.filter((item) => item.p90LatencyMs !== null && item.p90LatencyMs <= config.maxResponseTimeMs);
  const maxConcurrencyBeforeMaxResponseBreach =
    levelsWithinMaxResponse.length > 0 ? levelsWithinMaxResponse[levelsWithinMaxResponse.length - 1] : null;
  const minConcurrencyLevel = results.find((item) => item.concurrency >= config.goals.minConcurrentUsers) ?? null;
  const meetsMinConcurrencyTarget =
    minConcurrencyLevel !== null &&
    minConcurrencyLevel.meetsAllGoals;

  let peakThroughput = null;
  for (const item of results) {
    if (!peakThroughput || item.successThroughputRps > peakThroughput.successThroughputRps) {
      peakThroughput = item;
    }
  }

  const augmentedResults = results.map((item) => ({
    ...item,
    meetsLatencyThreshold: item.p90LatencyMs !== null && item.p90LatencyMs <= config.goals.p90LatencyMs
  }));

  return {
    scenarioName: scenario.name,
    scenarioDescription: scenario.description,
    generatedAt: new Date().toISOString(),
    goals: config.goals,
    summary: {
      maxConcurrentUsersMeetingAllGoals: maxGoalPassingLevel?.concurrency ?? 0,
      throughputAtMaxConcurrencyTxPerSec: maxGoalPassingLevel?.successThroughputRps ?? 0,
      firstConcurrencyFailingAnyGoal: firstGoalFailure?.concurrency ?? null,
      firstConcurrencyBreachingMaxResponse: firstMaxResponseBreach?.concurrency ?? null,
      maxConcurrentUsersBefore5sResponse: maxConcurrencyBeforeMaxResponseBreach?.concurrency ?? 0,
      peakThroughputTxPerSec: peakThroughput?.successThroughputRps ?? 0,
      peakThroughputAtConcurrency: peakThroughput?.concurrency ?? null,
      meetsMinimumConcurrencyTarget: meetsMinConcurrencyTarget,
      minimumConcurrencyTarget: config.goals.minConcurrentUsers,
      overallPass: meetsMinConcurrencyTarget
    },
    results: augmentedResults
  };
}

function renderCombinedMarkdownReport(reports) {
  let markdown = `# Multi-Scenario Load Test Report

Generated at: ${new Date().toISOString()}

## Executive Summary

This report covers ${reports.length} realistic user scenarios and validates each run against SLA goals.

| Scenario | Overall | Max Users Passing Goals | Throughput @ Max (tx/s) | Peak Throughput (tx/s) |
| --- | ---: | ---: | ---: | ---: |
`;

  for (const report of reports) {
    markdown += `| ${report.scenarioName} | ${report.summary.overallPass ? "PASS" : "FAIL"} | ${report.summary.maxConcurrentUsersMeetingAllGoals} | ${report.summary.throughputAtMaxConcurrencyTxPerSec.toFixed(2)} | ${report.summary.peakThroughputTxPerSec.toFixed(2)} |\n`;
  }

  markdown += "\n---\n\n";

  for (const report of reports) {
    markdown += renderScenarioReport(report);
    markdown += "\n---\n\n";
  }

  return markdown;
}

function renderScenarioReport(report) {
  const firstBreach = report.summary.firstConcurrencyFailingAnyGoal === null
    ? "Not reached"
    : String(report.summary.firstConcurrencyFailingAnyGoal);
  const firstMaxResponseBreach = report.summary.firstConcurrencyBreachingMaxResponse === null
    ? "Not reached"
    : String(report.summary.firstConcurrencyBreachingMaxResponse);

  const tableRows = report.results
    .map((result) => {
      const thresholdStatus = result.meetsAllGoals ? "✓ PASS" : "✗ FAIL";
      const topFailure = result.failureReasons?.[0]?.reason ?? "-";
      return `| ${result.concurrency} | ${result.totalRequests} | ${result.successCount} | ${result.failureCount} | ${result.successRatePct.toFixed(2)}% | ${result.errorRatePct.toFixed(2)}% | ${formatMetric(result.avgLatencyMs, 1)} | ${formatMetric(result.p90LatencyMs, 1)} | ${formatMetric(result.p95LatencyMs, 1)} | ${formatMetric(result.p99LatencyMs, 1)} | ${formatMetric(result.maxLatencyMs, 1)} | ${result.successThroughputRps.toFixed(2)} | ${topFailure} | ${thresholdStatus} |`;
    })
    .join("\n");

  return `## Scenario: ${report.scenarioName}

**Description:** ${report.scenarioDescription}

### Key Results

- **Overall SLA result:** ${report.summary.overallPass ? "PASS" : "FAIL"}
- **Maximum concurrent users meeting all goals:** ${report.summary.maxConcurrentUsersMeetingAllGoals}
- **Transaction throughput at max concurrency:** ${report.summary.throughputAtMaxConcurrencyTxPerSec.toFixed(2)} tx/s
- **Peak transaction throughput:** ${report.summary.peakThroughputTxPerSec.toFixed(2)} tx/s (at ${report.summary.peakThroughputAtConcurrency} concurrent users)
- **First concurrency level failing any goal:** ${firstBreach}
- **Maximum concurrent users before p90 exceeds ${report.goals.maxResponseTimeMs ?? 5000} ms:** ${report.summary.maxConcurrentUsersBefore5sResponse}
- **First concurrency level breaching ${report.goals.maxResponseTimeMs ?? 5000} ms p90:** ${firstMaxResponseBreach}

### SLA Goals

- p90 latency <= ${report.goals.p90LatencyMs} ms
- p90 latency <= ${report.goals.maxResponseTimeMs ?? 5000} ms (max response threshold for early stop)
- concurrency >= ${report.goals.minConcurrentUsers}
- throughput >= ${report.goals.minThroughputTps} tx/s
- success rate >= ${report.goals.minSuccessRatePct}%
- error rate < ${report.goals.maxErrorRatePct}%

### Results by Concurrency

| Concurrency | Total | Success | Failures | Success % | Error % | Avg (ms) | p90 (ms) | p95 (ms) | p99 (ms) | Max (ms) | Throughput (tx/s) | Top Failure | Status |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
${tableRows}
`;
}

// ============================================================================
// Utilities
// ============================================================================

async function fetchWithTimeout(url, options, config) {
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), config.requestTimeoutMs);

  try {
    return await fetch(url, {
      ...options,
      signal: controller.signal
    });
  } finally {
    clearTimeout(timeoutId);
  }
}

async function ensureFetchSupported() {
  if (typeof fetch === "function") {
    return;
  }
  throw new Error("Global fetch is not available. Use Node.js 18+ to run this script.");
}

async function ensureTargetReachable(baseUrl, config) {
  const url = new URL("/api/products", baseUrl).toString();
  try {
    const response = await fetchWithTimeout(url, { method: "GET" }, config);
    await response.arrayBuffer();
  } catch (error) {
    throw new Error(`Target is not reachable (${baseUrl}). ${error?.message ?? error}`);
  }
}

function percentile(sortedValues, percentileValue) {
  if (sortedValues.length === 0) return 0;
  if (sortedValues.length === 1) return sortedValues[0];

  const rank = (percentileValue / 100) * (sortedValues.length - 1);
  const lowerIndex = Math.floor(rank);
  const upperIndex = Math.ceil(rank);

  if (lowerIndex === upperIndex) return sortedValues[lowerIndex];

  const weight = rank - lowerIndex;
  return sortedValues[lowerIndex] + (sortedValues[upperIndex] - sortedValues[lowerIndex]) * weight;
}

function parseArgs(args) {
  const parsed = {};

  for (let index = 0; index < args.length; index += 1) {
    const token = args[index];
    if (!token.startsWith("--")) continue;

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
  resolved.goals = { ...base.goals };

  if (args["base-url"]) resolved.baseUrl = args["base-url"];
  if (args.duration) resolved.durationSec = parsePositiveInt(args.duration, resolved.durationSec, "--duration");
  if (args.warmup) resolved.warmupSec = parsePositiveInt(args.warmup, resolved.warmupSec, "--warmup");
  if (args.timeout) resolved.requestTimeoutMs = parsePositiveInt(args.timeout, resolved.requestTimeoutMs, "--timeout");
  if (args.cooldown) resolved.cooldownMs = parsePositiveInt(args.cooldown, resolved.cooldownMs, "--cooldown");
  if (args.threshold) resolved.latencyThresholdMs = parsePositiveInt(args.threshold, resolved.latencyThresholdMs, "--threshold");
  if (args.levels) resolved.concurrencyLevels = parseConcurrencyLevels(args.levels);
  if (args["output-dir"]) resolved.outputDir = args["output-dir"];
  if (args.scenarios) resolved.scenarios = args.scenarios.split(",").map(s => s.trim());
  if (args["max-response-ms"]) resolved.maxResponseTimeMs = parsePositiveInt(args["max-response-ms"], resolved.maxResponseTimeMs, "--max-response-ms");
  if (args["stop-at-max-response-breach"] !== undefined) resolved.stopAtMaxResponseTimeBreach = parseBoolean(args["stop-at-max-response-breach"], true);
  if (args["goal-p90-ms"]) resolved.goals.p90LatencyMs = parsePositiveInt(args["goal-p90-ms"], resolved.goals.p90LatencyMs, "--goal-p90-ms");
  if (args["goal-min-concurrency"]) resolved.goals.minConcurrentUsers = parsePositiveInt(args["goal-min-concurrency"], resolved.goals.minConcurrentUsers, "--goal-min-concurrency");
  if (args["goal-min-throughput"]) resolved.goals.minThroughputTps = parsePositiveInt(args["goal-min-throughput"], resolved.goals.minThroughputTps, "--goal-min-throughput");
  if (args["goal-min-success-rate"]) resolved.goals.minSuccessRatePct = parsePositiveInt(args["goal-min-success-rate"], resolved.goals.minSuccessRatePct, "--goal-min-success-rate");
  if (args["goal-max-error-rate"]) resolved.goals.maxErrorRatePct = parsePositiveInt(args["goal-max-error-rate"], resolved.goals.maxErrorRatePct, "--goal-max-error-rate");
  resolved.goals.maxResponseTimeMs = resolved.maxResponseTimeMs;
  if (args.insecure !== undefined) resolved.insecureTls = parseBoolean(args.insecure, true);
  if (args["allow-rate-limit"] !== undefined) resolved.allowRateLimit = parseBoolean(args["allow-rate-limit"], true);

  return resolved;
}

function parsePositiveInt(value, fallback, label) {
  if (value === undefined || value === null || value === "") return fallback;

  const parsed = Number.parseInt(String(value), 10);
  if (!Number.isFinite(parsed) || parsed <= 0) {
    throw new Error(`${label} must be a positive integer. Received: ${value}`);
  }

  return parsed;
}

function parseConcurrencyLevels(value) {
  if (!value) throw new Error("Concurrency levels must not be empty.");

  const levels = String(value)
    .split(",")
    .map((entry) => entry.trim())
    .filter(Boolean)
    .map((entry) => parsePositiveInt(entry, null, "Concurrency level"));

  if (levels.length === 0) throw new Error("At least one concurrency level is required.");

  return [...new Set(levels)].sort((left, right) => left - right);
}

function parseBoolean(value, fallback) {
  if (value === undefined || value === null || value === "") return fallback;

  const normalized = String(value).trim().toLowerCase();
  if (["1", "true", "yes", "on"].includes(normalized)) return true;
  if (["0", "false", "no", "off"].includes(normalized)) return false;

  return fallback;
}

function formatMetric(value, decimals) {
  if (value === null || value === undefined) return "N/A";
  return Number(value).toFixed(decimals);
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function printHelp() {
  console.log(`
Multi-Scenario Load Test

USAGE
  node multi-scenario-load-test.mjs [OPTIONS]

OPTIONS
  --base-url URL              Base URL of API server (default: http://localhost:8080)
  --scenarios NAMES           Comma-separated list of scenarios to run:
                              - realistic-journey: session + browse + purchase (default)
                              - product-list, product-detail, browse-only
                              - guest-checkout, authenticated-purchase
  --duration SECONDS          Duration per concurrency level (default: 30)
  --warmup SECONDS            Warmup duration (default: 5)
  --levels N,N,N              Concurrency levels to test (default: 20,50,100,150,200)
  --max-response-ms MS        Stop threshold: p90 response time in ms (default: 5000)
  --stop-at-max-response-breach BOOL
                              Stop scenario once p90 exceeds max-response-ms (default: true)
  --goal-p90-ms MS            Goal: p90 latency in ms (default: 2000)
  --goal-min-concurrency N    Goal: minimum supported concurrent users (default: 50)
  --goal-min-throughput N     Goal: minimum throughput tx/s (default: 10)
  --goal-min-success-rate N   Goal: minimum success rate percent (default: 98)
  --goal-max-error-rate N     Goal: maximum error rate percent (default: 5)
  --timeout MS                Request timeout in ms (default: 10000)
  --output-dir PATH           Output directory for reports (default: backend/logs/load-tests)
  --insecure                  Disable TLS certificate validation
  --allow-rate-limit          Don't fail if rate limiting is detected
  --help                      Print this help message

EXAMPLES
  # Run the realistic journey test with SLA goals
  node multi-scenario-load-test.mjs

  # Override goals and test levels
  node multi-scenario-load-test.mjs --levels 20,50,100 --goal-p90-ms 2000 --goal-min-throughput 10

  # Stop as soon as p90 exceeds 5 seconds and report last safe concurrency
  node multi-scenario-load-test.mjs --max-response-ms 5000 --stop-at-max-response-breach true

  # Test with custom duration and HTTPS
  node multi-scenario-load-test.mjs --base-url https://localhost:8443 --duration 60 --insecure
`);
}

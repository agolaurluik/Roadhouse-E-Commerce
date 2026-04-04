package com.roadhousestrings.ecommerce_app.shared.ratelimit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * HTTP interceptor that enforces token bucket rate limiting per endpoint group.
 * 
 * Extracts the endpoint group from the request path and applies the configured
 * rate limit. Returns HTTP 429 (Too Many Requests) when limit is exceeded.
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final String IP_SCOPE = "ip";
    private static final String USER_SESSION_SCOPE = "user-session";

    @Autowired
    private RateLimitConfig rateLimitConfig;

    // Last-line defense: endpoint group only (shared across all callers)
    private final Map<String, TokenBucket> endpointBuckets = new ConcurrentHashMap<>();

    // Per-client layers
    private final Map<String, TokenBucket> ipBuckets = new ConcurrentHashMap<>();
    private final Map<String, TokenBucket> userSessionBuckets = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(
        HttpServletRequest request,
        HttpServletResponse response,
        Object handler
    ) throws Exception {
        // Skip rate limiting if disabled globally
        if (!rateLimitConfig.isRateLimitingEnabled()) {
            return true;
        }

        // Extract endpoint group from path (e.g., "/api/products/..." -> "product")
        String endpointGroup = extractEndpointGroup(request.getRequestURI());

        // Skip if no endpoint group found or if disabled for this group
        if (endpointGroup == null || !rateLimitConfig.isEndpointEnabled(endpointGroup)) {
            return true;
        }

        String clientIp = extractClientIp(request);
        String actorKey = extractActorKey(request, clientIp);

        if (rateLimitConfig.isScopeEnabled(IP_SCOPE)) {
            RateLimitConfig.ScopeLimitConfig ipConfig = rateLimitConfig.getScopeConfig(IP_SCOPE);
            RateLimitViolation violation = checkAndConsume(
                ipBuckets,
                endpointGroup + "|ip|" + clientIp,
                ipConfig,
                "per-ip"
            );
            if (violation != null) {
                writeRateLimitResponse(response, violation);
                return false;
            }
        }

        if (rateLimitConfig.isScopeEnabled(USER_SESSION_SCOPE)) {
            RateLimitConfig.ScopeLimitConfig userSessionConfig = rateLimitConfig.getScopeConfig(USER_SESSION_SCOPE);
            RateLimitViolation violation = checkAndConsume(
                userSessionBuckets,
                endpointGroup + "|actor|" + actorKey,
                userSessionConfig,
                "per-user/session"
            );
            if (violation != null) {
                writeRateLimitResponse(response, violation);
                return false;
            }
        }

        RateLimitConfig.EndpointLimitConfig endpointConfig = rateLimitConfig.getEndpointConfig(endpointGroup);
        RateLimitViolation endpointViolation = checkAndConsume(
            endpointBuckets,
            endpointGroup,
            endpointConfig,
            "endpoint"
        );
        if (endpointViolation != null) {
            writeRateLimitResponse(response, endpointViolation);
            return false;
        }

        // Expose last-line endpoint limit status to clients.
        TokenBucket endpointBucket = endpointBuckets.get(endpointGroup);
        if (endpointBucket != null) {
            response.setHeader("X-RateLimit-Limit", String.valueOf(endpointBucket.getCapacity()));
            response.setHeader("X-RateLimit-Remaining", String.valueOf(endpointBucket.getAvailableTokens()));
        }

        return true;
    }

    private void writeRateLimitResponse(HttpServletResponse response, RateLimitViolation violation) throws Exception {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", String.valueOf(violation.waitTimeSeconds));
        response.setHeader("X-RateLimit-Limit", String.valueOf(violation.capacity));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, violation.remaining)));
        response.setContentType("application/json");
        response.getWriter().write(
            "{\"error\": \"Rate limit exceeded (" + violation.scope + "). Retry after " +
            violation.waitTimeSeconds + " seconds.\", \"retryAfter\": " +
            violation.waitTimeSeconds + "}"
        );
    }

    private RateLimitViolation checkAndConsume(
        Map<String, TokenBucket> bucketStore,
        String bucketKey,
        RateLimitConfig.ScopeLimitConfig config,
        String scope
    ) {
        TokenBucket bucket = bucketStore.computeIfAbsent(
            bucketKey,
            key -> new TokenBucket(config.getCapacity(), config.getRefillRate())
        );

        if (bucket.tryConsume(1)) {
            return null;
        }

        long waitTimeMillis = bucket.getWaitTimeMillis(1);
        long waitTimeSeconds = (waitTimeMillis + 999) / 1000;
        return new RateLimitViolation(
            scope,
            bucket.getCapacity(),
            bucket.getAvailableTokens(),
            waitTimeSeconds
        );
    }

    private RateLimitViolation checkAndConsume(
        Map<String, TokenBucket> bucketStore,
        String bucketKey,
        RateLimitConfig.EndpointLimitConfig config,
        String scope
    ) {
        TokenBucket bucket = bucketStore.computeIfAbsent(
            bucketKey,
            key -> new TokenBucket(config.getCapacity(), config.getRefillRate())
        );

        if (bucket.tryConsume(1)) {
            return null;
        }

        long waitTimeMillis = bucket.getWaitTimeMillis(1);
        long waitTimeSeconds = (waitTimeMillis + 999) / 1000;
        return new RateLimitViolation(
            scope,
            bucket.getCapacity(),
            bucket.getAvailableTokens(),
            waitTimeSeconds
        );
    }

    private String extractClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            String[] parts = xForwardedFor.split(",");
            if (parts.length > 0 && !parts[0].isBlank()) {
                return parts[0].trim();
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private String extractActorKey(HttpServletRequest request, String fallbackIp) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() && !(authentication instanceof AnonymousAuthenticationToken)) {
            String principalName = authentication.getName();
            if (principalName != null && !principalName.isBlank()) {
                return "user:" + principalName;
            }
        }

        String sessionCookie = extractSessionCookie(request);
        if (sessionCookie != null) {
            return "session:" + sessionCookie;
        }

        String userAgent = request.getHeader("User-Agent");
        return "anon:" + fallbackIp + "|" + (userAgent == null ? "unknown" : userAgent);
    }

    private String extractSessionCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            String name = cookie.getName();
            if ("JSESSIONID".equalsIgnoreCase(name) || "SESSION".equalsIgnoreCase(name)) {
                String value = cookie.getValue();
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
        }
        return null;
    }

    /**
     * Creates a token bucket for the specified endpoint group.
     * 
     * @param endpointGroup The endpoint group name
     * @return A new TokenBucket configured for the group
     */
    private TokenBucket createBucketForGroup(String endpointGroup) {
        RateLimitConfig.EndpointLimitConfig config = rateLimitConfig.getEndpointConfig(endpointGroup);
        return new TokenBucket(config.getCapacity(), config.getRefillRate());
    }

    /**
     * Extracts the endpoint group from the request URI.
     * 
     * Example paths:
     * /api/product/123 -> "product"
     * /api/products -> "product"
     * /api/user/profile -> "user"
     * /api/cart/items -> "cart"
     * 
     * @param uri The request URI
     * @return The endpoint group name, or null if not found
     */
    private String extractEndpointGroup(String uri) {
        // Remove leading /api/ if present
        String path = uri;
        if (path.startsWith("/api/")) {
            path = path.substring(5);
        }

        // Split by / and take the first part
        String[] parts = path.split("/");
        if (parts.length == 0) {
            return null;
        }

        String group = parts[0].toLowerCase();

        // Normalize plural to singular (products -> product, users -> user, etc.)
        if (group.endsWith("s") && !group.endsWith("ss")) {
            group = group.substring(0, group.length() - 1);
        }

        return group.isEmpty() ? null : group;
    }

    /**
     * Resets all token buckets. Useful for testing.
     */
    public void resetAllBuckets() {
        endpointBuckets.values().forEach(TokenBucket::reset);
        ipBuckets.values().forEach(TokenBucket::reset);
        userSessionBuckets.values().forEach(TokenBucket::reset);
    }

    /**
     * Gets the current token bucket for a specific endpoint group.
     * 
     * @param endpointGroup The endpoint group name
     * @return The token bucket, or null if not created yet
     */
    public TokenBucket getBucket(String endpointGroup) {
        return endpointBuckets.get(endpointGroup);
    }

    private static class RateLimitViolation {
        private final String scope;
        private final long capacity;
        private final long remaining;
        private final long waitTimeSeconds;

        private RateLimitViolation(String scope, long capacity, long remaining, long waitTimeSeconds) {
            this.scope = scope;
            this.capacity = capacity;
            this.remaining = remaining;
            this.waitTimeSeconds = waitTimeSeconds;
        }
    }
}

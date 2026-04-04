package com.roadhousestrings.ecommerce_app.shared.ratelimit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dedicated failed-attempt limiter for auth endpoints.
 *
 * This limiter is independent from general endpoint-group rate limiting and
 * only tracks failed login/register attempts by client IP.
 */
@Component
public class AuthIpFailureRateLimiter {

    private static final String AUTH_IP_FAILURE_SCOPE = "auth-ip-failure";

    @Autowired
    private RateLimitConfig rateLimitConfig;

    private final Map<String, TokenBucket> failureBuckets = new ConcurrentHashMap<>();

    public long getRetryAfterSecondsIfLimited(String ip) {
        if (!rateLimitConfig.isRateLimitingEnabled() || !rateLimitConfig.isScopeEnabled(AUTH_IP_FAILURE_SCOPE)) {
            return 0;
        }

        TokenBucket bucket = getOrCreateBucket(ip);
        if (bucket.getAvailableTokens() > 0) {
            return 0;
        }

        long waitTimeMillis = bucket.getWaitTimeMillis(1);
        return (waitTimeMillis + 999) / 1000;
    }

    public void recordFailure(String ip) {
        if (!rateLimitConfig.isRateLimitingEnabled() || !rateLimitConfig.isScopeEnabled(AUTH_IP_FAILURE_SCOPE)) {
            return;
        }

        TokenBucket bucket = getOrCreateBucket(ip);
        bucket.tryConsume(1);
    }

    public void clearFailures(String ip) {
        failureBuckets.remove(ip);
    }

    public String extractClientIp(String xForwardedFor, String xRealIp, String remoteAddr) {
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            String[] parts = xForwardedFor.split(",");
            if (parts.length > 0 && !parts[0].isBlank()) {
                return parts[0].trim();
            }
        }
        if (xRealIp != null && !xRealIp.isBlank()) {
            return xRealIp.trim();
        }
        return remoteAddr;
    }

    private TokenBucket getOrCreateBucket(String ip) {
        RateLimitConfig.ScopeLimitConfig config = rateLimitConfig.getScopeConfig(AUTH_IP_FAILURE_SCOPE);
        return failureBuckets.computeIfAbsent(
            ip,
            key -> new TokenBucket(config.getCapacity(), config.getRefillRate())
        );
    }
}

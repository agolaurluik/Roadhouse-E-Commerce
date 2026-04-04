package com.roadhousestrings.ecommerce_app.shared.ratelimit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.HashMap;
import java.util.Map;

/**
 * Configuration properties for rate limiting by endpoint group.
 * Loaded from application.properties with prefix "ratelimit"
 * 
 * Example configuration:
 * ratelimit.enabled=true
 * ratelimit.endpoints.product.capacity=100
 * ratelimit.endpoints.product.refill-rate=10
 * ratelimit.endpoints.user.capacity=50
 * ratelimit.endpoints.user.refill-rate=5
 */
@Component
@ConfigurationProperties(prefix = "ratelimit")
@Data
public class RateLimitConfig {
    private boolean enabled = true;
    private Map<String, EndpointLimitConfig> endpoints = new HashMap<>();
    private Map<String, ScopeLimitConfig> scopes = new HashMap<>();

    @Data
    public static class EndpointLimitConfig {
        /**
         * Maximum number of requests allowed (bucket capacity)
         */
        private long capacity = 100;

        /**
         * Number of requests to allow per second (refill rate)
         */
        private double refillRate = 10;

        /**
         * Whether this endpoint group has rate limiting enabled
         */
        private boolean enabled = true;
    }

    @Data
    public static class ScopeLimitConfig {
        /**
         * Maximum number of requests allowed (bucket capacity)
         */
        private long capacity = 30;

        /**
         * Number of requests to allow per second (refill rate)
         */
        private double refillRate = 2;

        /**
         * Whether this scope has rate limiting enabled
         */
        private boolean enabled = true;
    }

    /**
     * Gets the rate limit configuration for a specific endpoint group.
     * Returns default values if group is not configured.
     * 
     * @param endpointGroup The endpoint group name (e.g., "product", "user", "cart")
     * @return The rate limit configuration for the group
     */
    public EndpointLimitConfig getEndpointConfig(String endpointGroup) {
        return endpoints.getOrDefault(
            endpointGroup,
            createDefaultConfig()
        );
    }

    /**
     * Gets the rate limit configuration for a specific scope.
     * Returns default values if scope is not configured.
     *
     * @param scopeName The scope name (e.g., "ip", "user-session")
     * @return The rate limit configuration for the scope
     */
    public ScopeLimitConfig getScopeConfig(String scopeName) {
        return scopes.getOrDefault(
            scopeName,
            createDefaultScopeConfig()
        );
    }

    /**
     * Creates a default configuration with sensible defaults.
     * 
     * @return Default endpoint limit configuration
     */
    private EndpointLimitConfig createDefaultConfig() {
        EndpointLimitConfig config = new EndpointLimitConfig();
        config.setCapacity(100);
        config.setRefillRate(10);
        config.setEnabled(true);
        return config;
    }

    private ScopeLimitConfig createDefaultScopeConfig() {
        ScopeLimitConfig config = new ScopeLimitConfig();
        config.setCapacity(30);
        config.setRefillRate(2);
        config.setEnabled(true);
        return config;
    }

    /**
     * Checks if rate limiting is enabled globally.
     * 
     * @return true if rate limiting is enabled
     */
    public boolean isRateLimitingEnabled() {
        return enabled;
    }

    /**
     * Checks if rate limiting is enabled for a specific endpoint group.
     * 
     * @param endpointGroup The endpoint group name
     * @return true if rate limiting is enabled for the group
     */
    public boolean isEndpointEnabled(String endpointGroup) {
        EndpointLimitConfig config = endpoints.get(endpointGroup);
        if (config == null) {
            return true; // Default to enabled
        }
        return config.isEnabled();
    }

    /**
     * Checks if rate limiting is enabled for a specific scope.
     *
     * @param scopeName The scope name
     * @return true if rate limiting is enabled for the scope
     */
    public boolean isScopeEnabled(String scopeName) {
        ScopeLimitConfig config = scopes.get(scopeName);
        if (config == null) {
            return true; // Default to enabled
        }
        return config.isEnabled();
    }
}

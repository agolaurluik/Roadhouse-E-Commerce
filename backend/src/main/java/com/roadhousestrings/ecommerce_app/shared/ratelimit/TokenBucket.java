package com.roadhousestrings.ecommerce_app.shared.ratelimit;

import lombok.Getter;

/**
 * Thread-safe token bucket implementation for rate limiting.
 * Tokens are refilled at a constant rate up to a maximum capacity.
 */
@Getter
public class TokenBucket {
    private final long capacity;
    private final double refillRatePerSecond;
    private double tokens;
    private long lastRefillTime;
    private final Object lock = new Object();

    /**
     * Creates a token bucket with specified capacity and refill rate.
     * 
     * @param capacity Maximum number of tokens the bucket can hold
     * @param refillRatePerSecond Number of tokens to refill per second
     */
    public TokenBucket(long capacity, double refillRatePerSecond) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be greater than 0");
        }
        if (refillRatePerSecond <= 0) {
            throw new IllegalArgumentException("refillRatePerSecond must be greater than 0");
        }
        this.capacity = capacity;
        this.refillRatePerSecond = refillRatePerSecond;
        this.tokens = capacity;
        this.lastRefillTime = System.currentTimeMillis();
    }

    /**
     * Attempts to consume the specified number of tokens.
     * 
     * @param tokensRequested Number of tokens to consume
     * @return true if tokens were successfully consumed, false otherwise
     */
    public boolean tryConsume(long tokensRequested) {
        synchronized (lock) {
            refill();

            double currentTokens = tokens;
            if (currentTokens >= tokensRequested) {
                tokens = currentTokens - tokensRequested;
                return true;
            }
            return false;
        }
    }

    /**
     * Gets the current number of available tokens.
     * 
     * @return Current token count
     */
    public long getAvailableTokens() {
        synchronized (lock) {
            refill();
            return (long) Math.floor(tokens);
        }
    }

    /**
     * Calculates the wait time before a request could be satisfied.
     * 
     * @param tokensNeeded Number of tokens needed
     * @return Time in milliseconds to wait, or 0 if tokens are available
     */
    public long getWaitTimeMillis(long tokensNeeded) {
        synchronized (lock) {
            refill();
            double currentTokens = tokens;
            if (currentTokens >= tokensNeeded) {
                return 0;
            }
            double tokensShort = tokensNeeded - currentTokens;
            return (long) Math.ceil((tokensShort / refillRatePerSecond) * 1000.0);
        }
    }

    /**
     * Refills the bucket based on elapsed time since last refill.
     */
    private void refill() {
        long now = System.currentTimeMillis();
        long lastRefill = lastRefillTime;
        long elapsedMillis = now - lastRefill;

        if (elapsedMillis <= 0) {
            return;
        }

        double tokensToAdd = (elapsedMillis / 1000.0) * refillRatePerSecond;
        if (tokensToAdd > 0) {
            tokens = Math.min(tokens + tokensToAdd, capacity);
            lastRefillTime = now;
        }
    }

    /**
     * Resets the bucket to full capacity and resets the refill timer.
     */
    public void reset() {
        synchronized (lock) {
            tokens = capacity;
            lastRefillTime = System.currentTimeMillis();
        }
    }
}

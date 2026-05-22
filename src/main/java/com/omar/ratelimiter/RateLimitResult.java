package com.omar.ratelimiter;

/**
 * Resultado de una evaluación de rate limit.
 * Usa un record de Java 17 — inmutable, conciso, perfecto para DTOs.
 *
 * En producción estos valores se mapean a HTTP headers:
 * - allowed      → 200 vs 429 status code
 * - remaining    → X-RateLimit-Remaining
 * - limit        → X-RateLimit-Limit
 * - retryAfterMs → Retry-After header
 */
public record RateLimitResult(
    boolean allowed,
    int remaining,
    int limit,
    long retryAfterMs
) {
    public static RateLimitResult allowed(int remaining, int limit) {
        return new RateLimitResult(true, remaining, limit, 0);
    }

    public static RateLimitResult rejected(int limit, long retryAfterMs) {
        return new RateLimitResult(false, 0, limit, retryAfterMs);
    }
}

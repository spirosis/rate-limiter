package com.omar.ratelimiter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed Window Counter algorithm.
 *
 * Divide el tiempo en ventanas fijas de tamaño windowSizeMs.
 * Cada ventana tiene un contador independiente por cliente.
 *
 * Tradeoffs:
 * - Pros: simple, O(1) tiempo y espacio por request
 * - Cons: boundary problem — un cliente puede hacer 2x requests
 *         en el límite entre dos ventanas (ej: 10 al final de ventana 1
 *         + 10 al inicio de ventana 2 = 20 en ~1 segundo real)
 */
public class FixedWindowRateLimiter implements RateLimiter {

    private final int maxRequests;
    private final long windowSizeMs;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public FixedWindowRateLimiter(int maxRequests, long windowSizeMs) {
        if (maxRequests <= 0) throw new IllegalArgumentException("maxRequests must be positive");
        if (windowSizeMs <= 0) throw new IllegalArgumentException("windowSizeMs must be positive");
        this.maxRequests = maxRequests;
        this.windowSizeMs = windowSizeMs;
    }

    @Override
    public RateLimitResult tryAcquire(String clientId) {
        long now = System.currentTimeMillis();
        long currentWindow = now / windowSizeMs;

        WindowCounter counter = counters.computeIfAbsent(
            clientId,
            k -> new WindowCounter(currentWindow)
        );

        return counter.tryIncrement(currentWindow, maxRequests, windowSizeMs);
    }

    /**
     * Estado por cliente. Synchronized porque check-then-act
     * sobre windowNumber + count debe ser atómico.
     */
    private static class WindowCounter {
        private long windowNumber;
        private int count;

        WindowCounter(long windowNumber) {
            this.windowNumber = windowNumber;
            this.count = 0;
        }

        synchronized RateLimitResult tryIncrement(long currentWindow, int maxRequests, long windowSizeMs) {
            if (currentWindow != this.windowNumber) {
                this.windowNumber = currentWindow;
                this.count = 0;
            }

            if (this.count < maxRequests) {
                this.count++;
                int remaining = maxRequests - this.count;
                return RateLimitResult.allowed(remaining, maxRequests);
            }

            long windowStartMs = currentWindow * windowSizeMs;
            long windowEndMs = windowStartMs + windowSizeMs;
            long retryAfter = windowEndMs - System.currentTimeMillis();

            return RateLimitResult.rejected(maxRequests, Math.max(retryAfter, 0));
        }
    }
}

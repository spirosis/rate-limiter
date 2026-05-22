package com.omar.ratelimiter;

import java.util.Deque;
import java.util.LinkedList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding Window Log algorithm.
 *
 * Guarda el timestamp de cada request en un Deque (cola doble).
 * Al evaluar, elimina timestamps fuera de la ventana y cuenta los restantes.
 *
 * Tradeoffs:
 * - Pros: precisión exacta, sin boundary problem
 * - Cons: O(n) memoria por cliente donde n = maxRequests,
 *         cleanup tiene costo en cada llamada
 *
 * Comparado con Fixed Window:
 * - Fixed Window: O(1) memoria, pero permite bursts en el boundary
 * - Sliding Log:  O(n) memoria, pero límite exacto en cualquier ventana
 */

public class SlidingWindowLogRateLimiter implements RateLimiter {

    private final int maxRequests;
    private final long windowSizeMs;
    private final Map<String, Deque<Long>> logs = new ConcurrentHashMap<>();

    public SlidingWindowLogRateLimiter(int maxRequests, long windowSizeMs){
        if (maxRequests <= 0) throw new IllegalArgumentException("maxRequest must be positive");
        if (windowSizeMs <=0) throw new IllegalArgumentException("windowSizeMs must be positive");
        this.maxRequests = maxRequests;
        this.windowSizeMs = windowSizeMs;
    }

    @Override
    public RateLimitResult tryAcquire(String clientId) {
        long now = System.currentTimeMillis();

        Deque<Long> timestamps = logs.computeIfAbsent(
            clientId,
            k -> new LinkedList<>()
        );

        synchronized (timestamps) {
            //limpiar timestamps que ya estan fuera de la ventana
            long windowStart = now - windowSizeMs;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= windowStart){
                timestamps.pollFirst();
            }

            if (timestamps.size() < maxRequests) {
            timestamps.addLast(now);
            int remaining = maxRequests - timestamps.size();
            return RateLimitResult.allowed(remaining, maxRequests);
            }

            //Rechazado: retyrAfter = cuando expira el timestamp mas viejo
            long oldestTimestamp = timestamps.peekFirst();
            long retryAfter = oldestTimestamp + windowSizeMs - now;
            return RateLimitResult.rejected(maxRequests, Math.max(retryAfter, 0));
        }   
    }
}

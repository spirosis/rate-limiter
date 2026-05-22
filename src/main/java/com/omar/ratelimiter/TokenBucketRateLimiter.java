package com.omar.ratelimiter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token Bucket algorithm.
 *
 * Cada cliente tiene un "balde" con capacidad máxima de tokens.
 * Los tokens se recargan a un rate constante (refillRate por segundo).
 * Cada request consume un token. Sin tokens → rechazada.
 *
 * Tradeoffs:
 * - Pros: permite bursts controlados, suaviza el tráfico,
 *         O(1) tiempo y espacio por request, el más usado en producción
 * - Cons: dos parámetros a tunear (capacity + refillRate),
 *         el burst puede ser problemático si no se configura bien
 *
 * Comparado con los otros:
 * - Fixed Window: límite rígido por ventana, burst en boundary
 * - Sliding Log:  límite exacto, pero O(n) memoria
 * - Token Bucket: burst controlado, O(1) todo, configurable
 */

public class TokenBucketRateLimiter implements RateLimiter {
    private final int capacity; //maximo de tokens en el balde
    private final double refillRate; //toklens por milisegundo
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

     /**
     * @param capacity    tokens máximos (también el burst máximo)
     * @param refillRate  tokens recargados por segundo
     */

     public TokenBucketRateLimiter(int capacity, double refillRate){
        if(capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        if(refillRate <= 0) throw new IllegalArgumentException("refillRate must be positive");
        this.capacity = capacity;
        this.refillRate = refillRate / 1000.0; //convertir a tokens por milisegundo
     }

     @Override
     public RateLimitResult tryAcquire(String clientId){
        long now = System.currentTimeMillis();

        Bucket bucket = buckets.computeIfAbsent(
            clientId,
            k -> new Bucket(capacity, now)
        );
        return bucket.tryConsume(now, capacity, refillRate);
     }

     private static class Bucket {
        private double tokens;
        private long lastRefillTime;

        Bucket(int capacity, long now){
            this.tokens = capacity; // empieza lleno
            this.lastRefillTime = now;
        }

        synchronized RateLimitResult tryConsume(long now, int capacity, double refillRatePerMs) {
            //Calcular tokens acumulados desde la ultima recarga
            long elapsed = now - lastRefillTime;
            double newTokens = elapsed * refillRatePerMs;

            //Recargar (sin exceder capacidad)
            this.tokens = Math.min(capacity, this.tokens + newTokens);
            this.lastRefillTime = now;

            if(this.tokens >= 1.0){
                this.tokens -= 1.0;
                int remaining = (int) this.tokens;
                return RateLimitResult.allowed(remaining, capacity);
            }

            //Rechazado: calcular cuanto falta para tener 1 token
            double tokensNeeded = 1.0 - this.tokens;
            long retryAfterMs = (long) Math.ceil(tokensNeeded / refillRatePerMs);
            return RateLimitResult.rejected(capacity, retryAfterMs);
        }
    }
}


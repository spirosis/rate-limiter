package com.omar.ratelimiter;

/**
 * Contrato común para todos los algoritmos de rate limiting.
 * Cada implementación decide internamente cómo contar y limitar.
 */
public interface RateLimiter {
    /**
     * Evalúa si una request de este cliente debe ser permitida.
     *
     * @param clientId identificador único del cliente (IP, userId, API key)
     * @return resultado con estado (permitido/rechazado) y metadata
     */
    RateLimitResult tryAcquire(String clientId);
}

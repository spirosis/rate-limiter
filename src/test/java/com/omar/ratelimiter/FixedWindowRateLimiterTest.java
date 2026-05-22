package com.omar.ratelimiter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

public class FixedWindowRateLimiterTest {

    @Test
    @DisplayName("Permite requests dentro del limite")
    void shouldAllowRequestsWithinLimit() {
        RateLimiter limiter = new FixedWindowRateLimiter(3, 1000);

        RateLimitResult r1 = limiter.tryAcquire("user1");
        RateLimitResult r2 = limiter.tryAcquire("user1");
        RateLimitResult r3 = limiter.tryAcquire("user1");

        assertTrue(r1.allowed());
        assertEquals(2, r1.remaining());

        assertTrue(r2.allowed());
        assertEquals(1, r2.remaining());

        assertTrue(r3.allowed());
        assertEquals(0, r3.remaining());
    }

    @Test
    @DisplayName("Rechaza requests que excedan el limite")
    void shouldRejectOverLimit() {
        RateLimiter limiter = new FixedWindowRateLimiter(2, 1000);

        limiter.tryAcquire("user1");
        limiter.tryAcquire("user1");
        RateLimitResult rejected = limiter.tryAcquire("user1");

        assertFalse(rejected.allowed());
        assertEquals(0, rejected.remaining());
        assertTrue(rejected.retryAfterMs() >= 0);
    }

    @Test
    @DisplayName("Cada cliente tiene su propio contador")
    void shouldTrackClientsIndependently() {
        RateLimiter limiter = new FixedWindowRateLimiter(1, 1000);

        RateLimitResult u1 = limiter.tryAcquire("user1");
        RateLimitResult u2 = limiter.tryAcquire("user2");

        assertTrue(u1.allowed());
        assertTrue(u2.allowed());

        assertFalse(limiter.tryAcquire("user1").allowed());
        assertFalse(limiter.tryAcquire("user2").allowed());
    }

    @Test
    @DisplayName("Resetea el contador después de que expira la ventana")
    void shouldResetAfterWindowExpires() throws InterruptedException {
        RateLimiter limiter = new FixedWindowRateLimiter(1, 300);

        assertTrue(limiter.tryAcquire("user1").allowed());
        assertFalse(limiter.tryAcquire("user1").allowed());

        Thread.sleep(400);

        assertTrue(limiter.tryAcquire("user1").allowed());
    }

    @Test
    @DisplayName("Rechaza parámetros inválidos en constructor")
    void shouldRejectInvalidParameters() {
        assertThrows(IllegalArgumentException.class,
            () -> new FixedWindowRateLimiter(0, 1000));

        assertThrows(IllegalArgumentException.class,
            () -> new FixedWindowRateLimiter(10, -1));
    }
}

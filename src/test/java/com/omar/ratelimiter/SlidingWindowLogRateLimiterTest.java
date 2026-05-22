package com.omar.ratelimiter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

class SlidingWindowLogRateLimiterTest {

    @Test
    @DisplayName("Permite request dentro del limite")
    void shouldAllowRequestsWithinLimit(){
        RateLimiter limiter = new SlidingWindowLogRateLimiter(3,1000);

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
    @DisplayName("Rechaza requests que exceden el limite")
    void shouldRejectRequestsOverLimit(){
        RateLimiter limiter = new SlidingWindowLogRateLimiter(2,1000);

        limiter.tryAcquire("user1");
        limiter.tryAcquire("user1");
        RateLimitResult rejected = limiter.tryAcquire("user1");

        assertFalse(rejected.allowed());
        assertEquals(0, rejected.remaining());
        assertTrue(rejected.retryAfterMs() > 0);
    }

    @Test
    @DisplayName("Cada cliente tiene su propio log")
    void shouldTrackClientIndependently(){
        RateLimiter limiter = new SlidingWindowLogRateLimiter(1, 1000);
        
        assertTrue(limiter.tryAcquire("user1").allowed());
        assertTrue(limiter.tryAcquire("user2").allowed());

        assertFalse(limiter.tryAcquire("user1").allowed());
        assertFalse(limiter.tryAcquire("user2").allowed());
    }

    @Test
    @DisplayName("Permite requests despues de que expiran los timestamps viejos")
    void shouldAllowAfterTimestampsExpire() throws InterruptedException{
        RateLimiter limiter = new SlidingWindowLogRateLimiter(2, 300);

        assertTrue(limiter.tryAcquire("user1").allowed());
        assertTrue(limiter.tryAcquire("user1").allowed());
        assertFalse(limiter.tryAcquire("user1").allowed());

        Thread.sleep(400);

        //Los timestamps viejos expiraron, ventana limpia
        RateLimitResult afterWait = limiter.tryAcquire("user1");
        assertTrue(afterWait.allowed());
        assertEquals(1, afterWait.remaining());
    }

    @Test
    @DisplayName("Ventana deslizante: no tiene boundary problem")
    void slidingWindowPrecision() throws InterruptedException{
        //3 requests permitidas por ventana de 500ms
        RateLimiter limiter = new SlidingWindowLogRateLimiter(3, 500);

        //Hacemos 3 requests
        limiter.tryAcquire("user1");
        limiter.tryAcquire("user1");
        limiter.tryAcquire("user1");
 
        //Esperamos 300ms (aun dentro de la ventana de 500ms)
        Thread.sleep(300);

        // A diferencia del Fixed Window, aquí sigue bloqueado
        // porque la ventana se desliza con el tiempo real
        RateLimitResult result = limiter.tryAcquire("user1");
        assertFalse(result.allowed());
    }

    @Test 
    @DisplayName("Rechaza parametros invalidos")
    void shouldRejectInvalidParameters(){
        assertThrows(IllegalArgumentException.class, () -> new SlidingWindowLogRateLimiter(0,1000));
        assertThrows(IllegalArgumentException.class, () -> new SlidingWindowLogRateLimiter(5,-100));
    }
}

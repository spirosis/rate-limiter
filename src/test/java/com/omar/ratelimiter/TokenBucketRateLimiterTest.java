package com.omar.ratelimiter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

class TokenBucketRateLimiterTest {

    @Test
    @DisplayName("Permite burst inicial hasta la capacidad del balde")
    void shouldAllowBurstToCapacity(){
        //Balde de 5 tokens, recarga 1 token/segundo
        RateLimiter limiter = new TokenBucketRateLimiter(5, 1.0);

        //Las 5 primeras pasan(burst)
        for (int i = 0; i < 5; i++){
            assertTrue(limiter.tryAcquire("user1").allowed(),
        "Request" + (i+1) + " deberia ser permitida");
        }

        //la 6ta se rechaza
        assertFalse(limiter.tryAcquire("user1").allowed());
    }
    
    @Test
    @DisplayName("Recarga tokens con el tiempo")
    void shouldRefillTokensOverTime() throws InterruptedException{
        //Balde de 2 tokensm recarha 10 tokens/segundo (1 cada 100ms)
        RateLimiter limiter = new TokenBucketRateLimiter(2, 10.0);

        //gastar ambos tokens
        assertTrue(limiter.tryAcquire("user1").allowed());
        assertTrue(limiter.tryAcquire("user1").allowed());
        
        assertFalse(limiter.tryAcquire("user1").allowed());

        //Esperar 50ms = -1.5 tokens recargados, al menos 1 entero
        Thread.sleep(150);

        assertTrue(limiter.tryAcquire("user1").allowed());
    }

    @Test
    @DisplayName("No excede la capacidad al recargar")
    void shouldNotExceedCapacity() throws InterruptedException{
        //balde de 3 tokens, recarga 100 tokens/segundo
        RateLimiter limiter = new TokenBucketRateLimiter(3, 100.0 );
        
        //Esperar mucho tiempo -- no deberia acumular mas de 3
        Thread.sleep(200);

        assertTrue(limiter.tryAcquire("user1").allowed());
        assertTrue(limiter.tryAcquire("user1").allowed());
        assertTrue(limiter.tryAcquire("user1").allowed());
        assertFalse(limiter.tryAcquire("user1").allowed());
    }

    @Test
    @DisplayName("Cada cliente tiene su propio balde")
    void shouldTrackClientsIndependently(){
        RateLimiter limiter = new TokenBucketRateLimiter(1, 10.0);

        assertTrue(limiter.tryAcquire("user1").allowed());
        assertTrue(limiter.tryAcquire("user2").allowed());

        
        assertFalse(limiter.tryAcquire("user1").allowed());
        assertFalse(limiter.tryAcquire("user2").allowed());

    }


     @Test
    @DisplayName("Remaining refleja tokens disponibles")
    void shouldReportCorrectRemaining(){
       RateLimiter limiter = new TokenBucketRateLimiter(3,1.0);

       RateLimitResult r1 = limiter.tryAcquire("user1");
       assertEquals(2, r1.remaining());

       RateLimitResult r2 = limiter.tryAcquire("user1");
       assertEquals(1, r2.remaining());

       RateLimitResult r3 = limiter.tryAcquire("user1");
       assertEquals(0, r3.remaining());
    }
 @Test
    @DisplayName("RetryAfter indica cuanto esperar para el siguiente token")
    void shouldProvideRetryAfter(){
        RateLimiter limiter = new TokenBucketRateLimiter(1, 2.0);

       limiter.tryAcquire("user1"); // gasta el unico token
       RateLimitResult rejected = limiter.tryAcquire("user1");

        assertFalse(rejected.allowed());
        //retryAfter deberia ser -500ms (con margen por timing)
        assertTrue(rejected.retryAfterMs() > 0);
        assertTrue(rejected.retryAfterMs() <= 600);
    
    }

    @Test
    @DisplayName("Rechaza parametros invalidos")
    void shouldRejectInvalidParameters(){
        assertThrows(IllegalArgumentException.class, 
            () -> new TokenBucketRateLimiter(0, 5.0));
        assertThrows(IllegalArgumentException.class, 
            () -> new TokenBucketRateLimiter(10, -1.0));
        
    }
}

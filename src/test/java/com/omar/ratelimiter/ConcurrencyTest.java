package com.omar.ratelimiter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrencyTest {

    /**
     * Método helper que lanza N threads simultáneos contra un limiter.
     * Retorna cuántas requests fueron permitidas.
     *
     * CountDownLatch es la clave: todos los threads se crean y esperan
     * en startLatch.await(). Cuando hacemos startLatch.countDown(),
     * TODOS arrancan al mismo tiempo — esto maximiza la probabilidad
     * de encontrar race conditions.
     */
    private int runConcurrentRequests(RateLimiter limiter, String clientId,
                                      int threadCount) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);   // pistola de salida
        CountDownLatch doneLatch = new CountDownLatch(threadCount);  // esperar a todos
        AtomicInteger allowedCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();  // todos esperan aqui
                    RateLimitResult result = limiter.tryAcquire(clientId);
                    if (result.allowed()) {
                        allowedCount.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();   // dispara todos los threads a la vez
        doneLatch.await();        // espera a que todos terminen
        executor.shutdown();

        return allowedCount.get();
    }

    @RepeatedTest(5)  // repetir para mayor confianza
    @DisplayName("FixedWindow: nunca permite mas del limite bajo concurrencia")
    void fixedWindowConcurrency() throws InterruptedException {
        int limit = 10;
        int threads = 50;  // 50 threads compitiendo por 10 slots
        RateLimiter limiter = new FixedWindowRateLimiter(limit, 2000);

        int allowed = runConcurrentRequests(limiter, "user1", threads);

        assertTrue(allowed <= limit,
            "Permitio " + allowed + " pero el limite es " + limit);
        assertTrue(allowed > 0, "Deberia permitir al menos 1 request");
    }

    @RepeatedTest(5)
    @DisplayName("SlidingWindowLog: nunca permite mas del limite bajo concurrencia")
    void slidingWindowLogConcurrency() throws InterruptedException {
        int limit = 10;
        int threads = 50;
        RateLimiter limiter = new SlidingWindowLogRateLimiter(limit, 2000);

        int allowed = runConcurrentRequests(limiter, "user1", threads);

        assertTrue(allowed <= limit,
            "Permitio " + allowed + " pero el limite es " + limit);
        assertTrue(allowed > 0, "Deberia permitir al menos 1 request");
    }

    @RepeatedTest(5)
    @DisplayName("TokenBucket: nunca permite mas del limite bajo concurrencia")
    void tokenBucketConcurrency() throws InterruptedException {
        int limit = 10;
        int threads = 50;
        RateLimiter limiter = new TokenBucketRateLimiter(limit, 1.0);

        int allowed = runConcurrentRequests(limiter, "user1", threads);

        assertTrue(allowed <= limit,
            "Permitio " + allowed + " pero el limite es " + limit);
        assertTrue(allowed > 0, "Deberia permitir al menos 1 request");
    }

    @Test
    @DisplayName("Multiples clientes concurrentes no interfieren entre si")
    void multipleClientsConcurrency() throws InterruptedException {
        int limitPerClient = 5;
        int threadsPerClient = 20;
        RateLimiter limiter = new FixedWindowRateLimiter(limitPerClient, 2000);

        ExecutorService executor = Executors.newFixedThreadPool(40);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadsPerClient * 2);
        AtomicInteger allowedUser1 = new AtomicInteger(0);
        AtomicInteger allowedUser2 = new AtomicInteger(0);

        // 20 threads para user1
        for (int i = 0; i < threadsPerClient; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    if (limiter.tryAcquire("user1").allowed()) {
                        allowedUser1.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // 20 threads para user2
        for (int i = 0; i < threadsPerClient; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    if (limiter.tryAcquire("user2").allowed()) {
                        allowedUser2.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await();
        executor.shutdown();

        assertTrue(allowedUser1.get() <= limitPerClient,
            "user1: permitio " + allowedUser1.get() + ", limite " + limitPerClient);
        assertTrue(allowedUser2.get() <= limitPerClient,
            "user2: permitio " + allowedUser2.get() + ", limite " + limitPerClient);

        // Ambos deben haber tenido acceso (no se bloquearon mutuamente)
        assertTrue(allowedUser1.get() > 0, "user1 deberia tener requests permitidas");
        assertTrue(allowedUser2.get() > 0, "user2 deberia tener requests permitidas");
    }
}
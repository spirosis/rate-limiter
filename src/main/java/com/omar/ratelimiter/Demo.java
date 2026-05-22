package com.omar.ratelimiter;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Demo interactiva que simula tráfico contra los tres algoritmos.
 * Corre con: mvn exec:java -Dexec.mainClass="com.omar.ratelimiter.Demo"
 */
public class Demo {

    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Rate Limiter Demo ===\n");

        demoAlgorithm(
            "Fixed Window Counter",
            new FixedWindowRateLimiter(5, 1000)
        );

        demoAlgorithm(
            "Sliding Window Log",
            new SlidingWindowLogRateLimiter(5, 1000)
        );

        demoAlgorithm(
            "Token Bucket",
            new TokenBucketRateLimiter(5, 5.0)
        );

        System.out.println("\n=== Concurrent Stress Test ===\n");
        demoConcurrency();
    }

    private static void demoAlgorithm(String name, RateLimiter limiter)
            throws InterruptedException {
        System.out.println("--- " + name + " (limit: 5 req/sec) ---");

        // Burst de 8 requests rapidas
        System.out.println("Burst de 8 requests:");
        for (int i = 1; i <= 8; i++) {
            RateLimitResult result = limiter.tryAcquire("user1");
            System.out.printf("  Request %d: %s (remaining: %d)%n",
                i,
                result.allowed() ? "ALLOWED" : "REJECTED [retry in " + result.retryAfterMs() + "ms]",
                result.remaining()
            );
        }

        // Esperar a que se recupere
        System.out.println("  Esperando 1.1 segundos...");
        Thread.sleep(1100);

        // Verificar recuperacion
        RateLimitResult afterWait = limiter.tryAcquire("user1");
        System.out.printf("  Despues de esperar: %s (remaining: %d)%n%n",
            afterWait.allowed() ? "ALLOWED" : "REJECTED",
            afterWait.remaining()
        );
    }

    private static void demoConcurrency() throws InterruptedException {
        RateLimiter limiter = new TokenBucketRateLimiter(10, 10.0);
        int threadCount = 50;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        java.util.concurrent.atomic.AtomicInteger allowed = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.concurrent.atomic.AtomicInteger rejected = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.concurrent.CountDownLatch startLatch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch doneLatch = new java.util.concurrent.CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    RateLimitResult result = limiter.tryAcquire("stress-user");
                    if (result.allowed()) {
                        allowed.incrementAndGet();
                    } else {
                        rejected.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        System.out.println("Lanzando " + threadCount + " threads simultaneos contra Token Bucket (capacity: 10)...");
        startLatch.countDown();
        doneLatch.await();
        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        System.out.printf("  Resultado: %d ALLOWED, %d REJECTED%n", allowed.get(), rejected.get());
        System.out.printf("  Limite respetado: %s (max esperado: 10)%n",
            allowed.get() <= 10 ? "SI" : "NO - BUG!");
    }
}
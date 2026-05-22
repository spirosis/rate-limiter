# Rate Limiter

A thread-safe implementation of three classic rate limiting algorithms in Java 17, built from scratch with no external dependencies beyond JUnit 5.

## Why This Project?

Rate limiting is a core component in any production API — it protects services from abuse, ensures fair resource allocation, and is one of the most frequently asked system design topics in technical interviews. This project implements and compares three algorithms side by side, with full concurrency testing.

## Algorithms Implemented

### Fixed Window Counter

Divides time into fixed-size windows and counts requests per window. Simple and memory-efficient, but susceptible to the **boundary problem**: a client can send up to 2× the limit at the edge of two adjacent windows.

- **Time complexity:** O(1) per request
- **Space complexity:** O(1) per client
- **Best for:** Simple use cases where approximate limiting is acceptable

### Sliding Window Log

Stores the exact timestamp of every request in a `Deque`. On each new request, it evicts expired timestamps and counts the rest. Provides precise limiting with no boundary problem, at the cost of higher memory usage.

- **Time complexity:** O(n) worst case per request (amortized O(1) for eviction)
- **Space complexity:** O(n) per client, where n = max requests allowed
- **Best for:** Scenarios requiring exact rate enforcement

### Token Bucket

Maintains a bucket of tokens that refills at a constant rate. Each request consumes one token. Allows controlled bursts (up to bucket capacity) while enforcing a sustained rate — this is the algorithm used by AWS API Gateway, Stripe, and Cloudflare.

- **Time complexity:** O(1) per request (lazy refill, no timers)
- **Space complexity:** O(1) per client
- **Best for:** Production APIs where burst tolerance and smooth rate control matter

## Algorithm Comparison

| Feature | Fixed Window | Sliding Window Log | Token Bucket |
|---|---|---|---|
| Precision | Approximate | Exact | Burst + sustained |
| Boundary problem | Yes | No | N/A |
| Memory per client | O(1) | O(n) | O(1) |
| Time per request | O(1) | O(n) amortized | O(1) |
| Burst handling | Uncontrolled at edges | Strict | Controlled |
| Production usage | Basic APIs | Audit/compliance | AWS, Stripe, Cloudflare |

## Design Decisions

**Interface-based polymorphism:** All algorithms implement a common `RateLimiter` interface with a single `tryAcquire(String clientId)` method. This allows swapping algorithms at runtime without changing client code — for example, via dependency injection in Spring.

**`RateLimitResult` as a record:** Instead of returning a boolean, `tryAcquire` returns an immutable record containing `allowed`, `remaining`, `limit`, and `retryAfterMs`. These map directly to standard HTTP rate limit headers (`X-RateLimit-Remaining`, `X-RateLimit-Limit`, `Retry-After`).

**`ConcurrentHashMap` + `synchronized` per client:** The outer map uses `ConcurrentHashMap` so different clients don't block each other. The inner state (counter, deque, or bucket) uses `synchronized` to make the check-then-act operation atomic for the same client. This is a deliberate granularity choice — a single global lock would serialize all traffic unnecessarily.

**Lazy refill in Token Bucket:** Instead of a background thread that refills tokens periodically (wasteful), tokens are calculated on demand based on elapsed time since the last request. This is how production implementations work.

## Project Structure

```
src/
├── main/java/com/omar/ratelimiter/
│   ├── RateLimiter.java                 # Common interface
│   ├── RateLimitResult.java             # Immutable result record (Java 17)
│   ├── FixedWindowRateLimiter.java      # Fixed Window Counter algorithm
│   ├── SlidingWindowLogRateLimiter.java # Sliding Window Log algorithm
│   ├── TokenBucketRateLimiter.java      # Token Bucket algorithm
│   └── Demo.java                        # Interactive traffic simulation
└── test/java/com/omar/ratelimiter/
    ├── FixedWindowRateLimiterTest.java   # 5 tests
    ├── SlidingWindowLogRateLimiterTest.java # 6 tests
    ├── TokenBucketRateLimiterTest.java   # 7 tests
    └── ConcurrencyTest.java             # 16 tests (multi-threaded)
```

## Getting Started

### Prerequisites

- Java 17+ (tested with OpenJDK Temurin 17.0.8.1)
- Maven 3.8+

### Run Tests

```bash
mvn clean test
```

Expected output: **34 tests, 0 failures.**

### Run Demo

```bash
mvn compile exec:java "-Dexec.mainClass=com.omar.ratelimiter.Demo"
```

The demo simulates burst traffic against all three algorithms and runs a concurrent stress test with 50 threads competing for 10 slots.

Sample output:

```
=== Rate Limiter Demo ===

--- Fixed Window Counter (limit: 5 req/sec) ---
Burst de 8 requests:
  Request 1: ALLOWED (remaining: 4)
  Request 2: ALLOWED (remaining: 3)
  Request 3: ALLOWED (remaining: 2)
  Request 4: ALLOWED (remaining: 1)
  Request 5: ALLOWED (remaining: 0)
  Request 6: REJECTED [retry in 196ms] (remaining: 0)
  Request 7: REJECTED [retry in 194ms] (remaining: 0)
  Request 8: REJECTED [retry in 193ms] (remaining: 0)

=== Concurrent Stress Test ===
Lanzando 50 threads simultaneos contra Token Bucket (capacity: 10)...
  Resultado: 10 ALLOWED, 40 REJECTED
  Limite respetado: SI (max esperado: 10)
```

## Concurrency Testing Approach

The `ConcurrencyTest` class uses `CountDownLatch` as a synchronization barrier to launch all threads simultaneously, maximizing the probability of exposing race conditions. Each test runs 5 times (`@RepeatedTest`) to increase confidence, since concurrency bugs are non-deterministic.

Key concurrency primitives used:

- `ConcurrentHashMap` — lock-free reads for different clients
- `synchronized` — mutual exclusion for same-client check-then-act
- `CountDownLatch` — barrier synchronization in tests
- `AtomicInteger` — lock-free counters for test assertions
- `ExecutorService` — managed thread pool (vs. raw `new Thread()`)

## Tech Stack

- **Java 17** (records, enhanced switch)
- **Maven** (build and dependency management)
- **JUnit 5** (unit and concurrency testing)
- No external runtime dependencies

## Future Enhancements

- [ ] Leaky Bucket algorithm
- [ ] Sliding Window Counter (hybrid approach)
- [ ] Configurable rate limits per tier (free / premium / enterprise)
- [ ] Spring Boot filter integration with standard HTTP headers
- [ ] Redis backend for distributed rate limiting
- [ ] Metrics and observability (requests allowed vs. rejected over time)

## Author

Omar — Full-Stack Developer | [GitHub](https://github.com/YOUR_USERNAME)

Built as a portfolio project to demonstrate algorithm implementation, concurrency handling, and system design knowledge in Java.
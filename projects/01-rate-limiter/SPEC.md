# Project 1: Rate Limiter for an LLM API Gateway

**Level:** Easy · **Time box:** 45 min · **Topics:** API design, concurrency, in-memory state

## Context
Your company runs a gateway in front of an LLM API. Every request comes from a client (an API key) and has a cost: its estimated token count. The gateway has to protect the upstream model from two kinds of abuse:

1. **Token burn**: one client sending a few huge prompts.
2. **Request floods**: one client sending many tiny requests.

You'll build two limiting policies, plus a composite that enforces both. Everything is in-memory, with no Redis and no external libraries.

## Given (in `src/`, don't change)
- `Clock`: `long nowMillis()`. Always use the clock you're given and never call `System.currentTimeMillis()` directly, so tests stay deterministic.
- `FakeClock`: a test clock you can `advance(ms)`.
- `Decision`: `record Decision(boolean allowed, long remaining, long retryAfterMillis)`.
- `RateLimiter`: `Decision tryAcquire(String clientId, long cost)`.

## Requirements

### R1: `TokenBucketLimiter(long capacity, double refillPerSecond, Clock clock)`
- Each client has its own bucket, which starts **full**.
- Tokens refill continuously at `refillPerSecond` and never go above `capacity`. Refill lazily on access, not with a background thread.
- A request is allowed if `tokens >= cost`. When it's allowed, deduct `cost`.
- `remaining`: the tokens left after the decision, rounded down.
- `retryAfterMillis`: `0` if allowed. If rejected, the milliseconds until enough tokens exist, rounded up. If `cost > capacity`, the request can never succeed, so return `-1`.

### R2: `SlidingWindowLimiter(int maxRequests, long windowMillis, Clock clock)`
- Each client gets at most `maxRequests` allowed requests in any rolling window of `windowMillis`. A request counts as **1** whatever its cost.
- A request made at time `t` stops counting at `t + windowMillis`. At exactly that moment it no longer counts.
- `remaining`: the slots left after the decision.
- `retryAfterMillis`: `0` if allowed. If rejected, the milliseconds until the oldest counted request leaves the window.
- Rejected requests are **not** recorded.

### R3: `CompositeLimiter(List<RateLimiter> limiters)`
- A request is allowed only if **every** limiter allows it.
- **Atomicity:** if any limiter rejects, no limiter may consume anything for that request. For example, if the token bucket would allow it but the sliding window rejects it, the bucket's tokens must stay untouched.
- If rejected: `retryAfterMillis` is the largest positive value among the limiters that rejected, or `-1` if any of them returned `-1`. `remaining` is the smallest `remaining` across all limiters.
- Hint: think about whether `tryAcquire` alone is enough here, or whether the limiters need a richer contract.

### R4: Concurrency
- Many threads call `tryAcquire` at once, for the same client and for different clients.
- **No over-admission:** for N concurrent requests from one client, the number allowed must be exactly what sequential execution would allow.
- **No global bottleneck:** requests for different clients must not serialize on one shared lock.

### R5: Validation
- `cost <= 0`, a null or blank `clientId`, or invalid constructor arguments throw `IllegalArgumentException`.

### Bonus (optional)
- Clients that have been idle for a long time shouldn't use memory forever. Describe, or implement, how you'd evict them safely, without the race where an eviction drops a bucket another thread is using right now.

## Before you code: design (5 min)
Write down in a few lines:
1. The per-client state you'll store for each policy, and which data structure you'll use.
2. How you'll make R4 safe without a global lock.
3. How you'll make the composite atomic (R3).

## Build and run
```
javac -d out src/*.java
java -cp out VisibleTests
```
The visible tests cover the basics. Hidden tests (concurrency, edge cases) come at review time.

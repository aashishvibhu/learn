# Scorecard: Project 1, Rate Limiter

Updated after every round. Each round is scored out of 10 on four areas:

| Area | What it measures |
|---|---|
| **Correctness** | Does the final code meet the spec (visible tests plus my extra checks)? |
| **Code quality** | Structure, naming, data structures, encapsulation, readability |
| **Iteration** | How many attempts it took to get green, regressions, fixes applied fully or only partly |
| **Edge cases** | Validation, boundaries, units, precision, unusual inputs |

The round score is the average of the four areas.

---

## Overall

| Round | Part | Attempts to green | Score |
|---|---|---|---|
| 1 | R1: Token bucket | 4 | **6.0 / 10** |
| 2 | R2: Sliding window | 3 | **7.0 / 10** |
| 3 | R3: Composite | 2 (+ open gaps) | **7.0 / 10** |
| 4 | R4: Concurrency | 2 (+ open gaps) | **6.5 / 10** |
| | **Overall (average)** | | **6.6 / 10** |

**Trend: steady →.** Attempts fell 4 → 3 → 2 → 2. Round 4 passes every required stress test, but the locking design is fragile (lock and unlock in different methods), which pulled code quality down.

---

## Round 1: R1 Token bucket (6.0 / 10)

| Correctness | Code quality | Iteration | Edge cases |
|---|---|---|---|
| 8 | 6 | 4 | 6 |

### Attempt log
| # | Visible bucket tests | What happened |
|---|---|---|
| 1 | 1 / 5 | 6 bugs, listed below |
| 2 | 3 / 5 | Fixed the allow check and the refill. Read the clock once. New: integer division, `retryAfter` precedence error, validation only partly done |
| 3 | **1 / 5** ⬇ regression | `if` with no `throw` left `capacity = 0`. `ceil` parentheses regressed. Line 42 fix **not applied**, although it was spelled out |
| 4 | 5 / 5 ✅ | All visible tests, extra checks and validation pass |

### Mistakes
| # | Mistake | Type |
|---|---|---|
| 1 | Allow check `tokens + cost <= capacity` instead of `tokens >= cost` | Logic: inverted condition |
| 2 | `ms * 1000` to convert to seconds (should divide) | Units |
| 3 | Refill **replaced** tokens instead of adding to them; no cap | Logic |
| 4 | `retryAfter`: used full cost instead of the shortfall, seconds instead of ms, rounded down instead of up | Units + rounding |
| 5 | Tokens as `long`, so fractional refill was lost and the bucket starved | Precision |
| 6 | No validation at first | Edge cases |
| 7 | `long / 1000` integer division (twice, across attempts 2 and 3) | Units / types |
| 8 | Missing parentheses, `cost - tokens / rate * 1000` (twice) | Operator precedence |
| 9 | `if (...)` with no `throw`, so the next statement became its body | Syntax trap → regression |
| 10 | `null.isBlank()` crashes before validation runs | Edge cases |

### Bugs left open
- ⚠️ **Floating-point drift:** 0.1 added ten times gives 0.9999…, so a valid request is rejected. Needs an epsilon or integer micro-tokens.
- `updateTokens` is `public`; the fields aren't `private final`.
- `Decision.getCapacityOverloadedDecision` helper is written but never used.
- No thread safety (that's R4).

---

## Round 2: R2 Sliding window (7.0 / 10)

| Correctness | Code quality | Iteration | Edge cases |
|---|---|---|---|
| 9 | 7 | 5 | 7 |

### Attempt log
| # | Window tests | Extra checks | What happened |
|---|---|---|---|
| 1 | 1 / 2 (pass by accident) | 1 / 6 | Never limited anything: 10 of 10 requests allowed. 5 bugs |
| 2 | 1 / 2 | 2 / 6 | Fixed 4 of 5. One `+` instead of `-` still emptied the queue every call |
| 3 | 2 / 2 ✅ | 6 / 6 ✅ | Fully correct |

### Mistakes
| # | Mistake | Type |
|---|---|---|
| 1 | Allowed requests never added to the queue | Logic: missing write |
| 2 | Eviction `peek() > now + W` (wrong direction and wrong sign) | Logic + sign |
| 3 | `size` read before eviction, so a stale count was used | Ordering |
| 4 | `size > max` instead of `>=` | Off-by-one |
| 5 | `remaining` not counting the request just added | Off-by-one |
| 6 | Kept `now + W` after correcting the operator to `<=` | Fix applied only partly |

### Done well
- ✅ Validation was right **the first time** (a lesson carried over from R1).
- ✅ `ArrayDeque` is the right structure. The `retryAfter` formula was correct from the start.

### Bugs left open
- `containsKey` + `put` instead of `computeIfAbsent`.
- No thread safety (that's R4).

---

## Round 3: R3 Composite (7.0 / 10)

| Correctness | Code quality | Iteration | Edge cases |
|---|---|---|---|
| 8 | 6 | 8 | 6 |

### Attempt log
| # | Visible tests | What happened |
|---|---|---|
| 1 (work in progress) | Didn't compile | **The design was right** (check + commit, with a receipt passed between them), but there were 6 bugs, listed below |
| 2 | 9 / 9 ✅ | All atomicity and result checks pass, with no R1/R2 regressions. 3 edge gaps found by extra checks |

### Mistakes
| # | Mistake | Type |
|---|---|---|
| 1 | Default `tryAcquire` committed even when the check rejected | Logic |
| 2 | The bucket's `check` still deducted tokens (and `commit` deducted again) | Side effect in a read |
| 3 | `remaining` wrong in both `check`s | Off-by-one |
| 4 | `.filter(allowed)` threw away the rejected decisions needed for `retryAfter` | Data loss |
| 5 | `retryAfter = -1` on an allowed request (spec says 0) | Spec reading |
| 6 | Abstract `check`/`commit` on `RateLimiter` forced stub methods into the composite | Interface design |

### Done well
- ✅ Picked the **two-phase check/commit design**, the standard and interview-grade answer.
- ✅ The receipt object carries `now` from `check` to `commit`, so both phases see the same time. That's a good detail.
- ✅ Every spec rule for combining results was implemented correctly: min `remaining`, max `retryAfter`, `-1` wins.
- ✅ Only 2 attempts.

### Bugs left open
- ✅ ~~**No validation in the composite.**~~ Fixed during Round 4: the composite's `tryAcquire` now validates.
- ❌ **An empty limiter list allows everything** (`allMatch` on an empty stream is `true`).
- ❌ **The same limiter passed twice crashes** (`Collectors.toMap` duplicate key).
- ⚠️ The composite's `check`/`commit` stubs return `null`, so nesting composites would throw a `NullPointerException`.
- `CheckDecision.cost` holds a timestamp for the window but a cost for the bucket, so the name misleads.
- Unused imports and an unused variable.

---

## Patterns across rounds

### Weaknesses to work on
| Pattern | How often | Habit to build |
|---|---|---|
| **Units, types and precedence** (ms vs s, integer division, missing parentheses, `+`/`-`) | 7 times | Write the formula with its units on paper first, e.g. `(tokens) / (tokens/s) × 1000 = ms` |
| **Off-by-one** (`>` vs `>=`, `remaining` ±1) | 4 times | Trace the boundary by hand: "with limit 3, what happens on the 3rd and 4th request?" |
| **Fixes applied only partly or not at all** | 3 times (R1 line 42, R1 `ceil`, R2 `+`) | After each fix, re-read the exact line against the suggestion |
| **Not running the tests before asking for review** | Round 1, attempt 3 (a regression) | Always run `VisibleTests` first. It takes 2 seconds |
| **Validation only on the main class** | R1 at first, R3 composite | Every public entry point validates its own input |
| **Resource acquired in one method, released in another** (lock in `check`, unlock in `commit`/caller) | R4, both attempts | Acquire and release in the same method, inside one `try`/`finally` |

### Strengths
- Picks the right data structures (`Bucket` class, `ArrayDeque`, a receipt object).
- Good design instinct: arrived at the two-phase commit and reused `now` across both phases.
- Learns from feedback: validation was correct first time in R2, and the attempt count fell 4 → 3 → 2 → 2.
- Concurrency basics are solid: per-client locks, `computeIfAbsent`, `try`/`finally`, and no over-admission under 200 threads.

---

## Round 4: R4 Concurrency (6.5 / 10)

To score: thread safety without a global lock, no over-admission under N threads, and safe per-client locking in the composite.

| Correctness | Code quality | Iteration | Edge cases |
|---|---|---|---|
| 8 | 5 | 7 | 6 |

### Attempt log
| # | Visible tests | Stress tests (fresh threads, 3 s timeout) | What happened |
|---|---|---|---|
| 1 | 9 / 9 | 3 / 13 | Per-client `ReentrantLock` in a holder record (good). But the lock is taken in `check` and released in `commit`, so **every rejection leaks the lock**: other threads for that client hang forever |
| 2 | 9 / 9 ✅ | 13 / 13 ✅, plus 4 of 7 harder checks | Rejections now unlock, state is created with `computeIfAbsent`, the bucket refills under the lock, and both `commit`s use `try`/`finally`. Still locks in `check` rather than in the caller. Two composites over the same limiters in opposite order **deadlock** |

### Mistakes
| # | Mistake | Type |
|---|---|---|
| 1 | Lock taken in `check`, released only in `commit`. A rejected request never reaches `commit`, so the lock is never released (single limiters) | Lock leak → hang |
| 2 | `containsKey` + `put` kept with `ConcurrentHashMap`. Two threads can create two states (and two locks) for one new client | Check-then-act race |
| 3 | `commit` looks the lock up in the map again, and can get a different lock than `check` took. `unlock()` then throws, and the real lock leaks | Lock identity |
| 4 | Token bucket refill (`updateTokens`) runs **before** taking the lock | Unprotected write |
| 5 | Bucket's `commit` has no `try`/`finally` (the window's does). In the composite, a `check` that throws midway leaks every lock already taken | Exception safety |

| 6 | Lock still taken in `check` and released in `commit` or in the caller's reject branch: three release paths to keep in sync | Fragile design |
| 7 | Bucket reads the clock **before** waiting for the lock. A thread that waits can refill with a negative elapsed time and move `lastUpdated` backwards (real clock only) | Ordering |
| 8 | Lock order comes from each composite's list order, so two composites with opposite orders deadlock | Lock ordering |
| 9 | `containsKey` before `computeIfAbsent` (bucket) is redundant | Cleanup |

### Done well
- ✅ A lock **per client**, stored with the client's state: no global bottleneck (a held lock on client x doesn't slow client y).
- ✅ The composite takes locks in list order (via a sequential stream) and releases all of them on the reject path.
- ✅ Used `ReentrantLock` rather than `synchronized`, so a variable number of locks can be held.
- ✅ Fixed attempt 1's hang in one round. No over-admission with 200 threads, including composite and direct calls mixed on the same window.

### Bugs left open
- ❌ **Deadlock** when two composites share limiters in a different order. Fix: lock in one global order (e.g. sort limiters by a fixed id before locking).
- ⚠️ Clock read before the lock in the bucket (move `clock.nowMillis()` after `lock()`).
- ⚠️ A `check` that throws partway through the composite leaks the locks already taken.
- ⚠️ Lock/unlock split across methods: works now, but any new code path can leak a lock.
- Open from Round 3: empty limiter list allows everything, duplicate limiter crashes, composite stubs return `null`, float drift.

---

## Next
All four requirements now pass their required tests. Optional R4 hardening: move lock/unlock into the caller, use a global lock order, read the clock after locking. Then the bonus (idle-client eviction) or Project 2.

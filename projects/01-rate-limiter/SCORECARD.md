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
| | **Overall (average)** | | **6.7 / 10** |

**Trend: improving ↑.** Fewer attempts each round, and the design work in Round 3 was the strongest so far.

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
- ❌ **No validation in the composite.** `tryAcquire(null, 1)`, `(" ", 1)` and `("a", 0)` are all **allowed**.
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

### Strengths
- Picks the right data structures (`Bucket` class, `ArrayDeque`, a receipt object).
- Good design instinct: arrived at the two-phase commit and reused `now` across both phases.
- Learns from feedback: validation was correct first time in R2, and the attempt count fell 4 → 3 → 2.

---

## Next: Round 4, R4 Concurrency
To score: thread safety without a global lock, no over-admission under N threads, and safe per-client locking in the composite. Close the Round 3 gaps first.

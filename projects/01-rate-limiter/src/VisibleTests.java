import java.util.List;

public class VisibleTests {
    static int passed = 0, failed = 0;

    public static void main(String[] args) {
        run("bucket: starts full, deducts cost", VisibleTests::bucketBasic);
        run("bucket: lazy refill, capped at capacity", VisibleTests::bucketRefill);
        run("bucket: retryAfter rounds up", VisibleTests::bucketRetryAfter);
        run("bucket: cost > capacity -> -1", VisibleTests::bucketNever);
        run("bucket: clients independent", VisibleTests::bucketClients);
        run("window: limit and boundary", VisibleTests::windowBasic);
        run("window: rejected not recorded", VisibleTests::windowRejectedNotRecorded);
        run("composite: rejection consumes nothing", VisibleTests::compositeAtomic);
        run("validation", VisibleTests::validation);
        System.out.printf("%n%d passed, %d failed%n", passed, failed);
    }

    static void bucketBasic() {
        var c = new FakeClock(0);
        var l = new TokenBucketLimiter(100, 10, c);
        eq(new Decision(true, 70, 0), l.tryAcquire("a", 30));
        eq(new Decision(true, 0, 0), l.tryAcquire("a", 70));
        check(!l.tryAcquire("a", 1).allowed(), "should reject when empty");
    }

    static void bucketRefill() {
        var c = new FakeClock(0);
        var l = new TokenBucketLimiter(100, 10, c);
        l.tryAcquire("a", 100);
        c.advance(500);                       // +5 tokens
        eq(new Decision(true, 0, 0), l.tryAcquire("a", 5));
        c.advance(60_000);                    // would be +600, capped at 100
        eq(new Decision(true, 0, 0), l.tryAcquire("a", 100));
    }

    static void bucketRetryAfter() {
        var c = new FakeClock(0);
        var l = new TokenBucketLimiter(10, 3, c);
        l.tryAcquire("a", 10);
        Decision d = l.tryAcquire("a", 1);    // need 1 token at 3/s -> 333.33 ms -> 334
        eq(new Decision(false, 0, 334), d);
    }

    static void bucketNever() {
        var l = new TokenBucketLimiter(10, 1, new FakeClock(0));
        Decision d = l.tryAcquire("a", 11);
        check(!d.allowed() && d.retryAfterMillis() == -1, "expected -1, got " + d);
    }

    static void bucketClients() {
        var l = new TokenBucketLimiter(5, 1, new FakeClock(0));
        l.tryAcquire("a", 5);
        check(l.tryAcquire("b", 5).allowed(), "client b has its own bucket");
    }

    static void windowBasic() {
        var c = new FakeClock(1_000);
        var l = new SlidingWindowLimiter(2, 1_000, c);
        eq(new Decision(true, 1, 0), l.tryAcquire("a", 500));
        c.advance(300);
        eq(new Decision(true, 0, 0), l.tryAcquire("a", 1));
        c.advance(100);                       // t=1400; oldest (t=1000) expires at 2000
        eq(new Decision(false, 0, 600), l.tryAcquire("a", 1));
        c.advance(600);                       // t=2000: first request no longer counts
        eq(new Decision(true, 0, 0), l.tryAcquire("a", 1));
    }

    static void windowRejectedNotRecorded() {
        var c = new FakeClock(0);
        var l = new SlidingWindowLimiter(1, 100, c);
        l.tryAcquire("a", 1);
        for (int i = 0; i < 5; i++) { c.advance(10); l.tryAcquire("a", 1); }
        c.advance(50);                        // t=100
        check(l.tryAcquire("a", 1).allowed(), "rejections must not extend the window");
    }

    static void compositeAtomic() {
        var c = new FakeClock(0);
        var bucket = new TokenBucketLimiter(100, 1, c);
        var window = new SlidingWindowLimiter(1, 1_000, c);
        var comp = new CompositeLimiter(List.of(bucket, window));
        check(comp.tryAcquire("a", 10).allowed(), "first should pass");
        Decision d = comp.tryAcquire("a", 50); // window rejects
        check(!d.allowed(), "window should reject");
        // bucket must still hold 90, not 40
        eq(new Decision(true, 0, 0), bucket.tryAcquire("a", 90));
    }

    static void validation() {
        var l = new TokenBucketLimiter(10, 1, new FakeClock(0));
        throwsIAE(() -> l.tryAcquire("a", 0));
        throwsIAE(() -> l.tryAcquire(" ", 1));
        throwsIAE(() -> l.tryAcquire(null, 1));
        throwsIAE(() -> new TokenBucketLimiter(0, 1, new FakeClock(0)));
        throwsIAE(() -> new SlidingWindowLimiter(0, 10, new FakeClock(0)));
    }

    // --- tiny harness ---
    static void run(String name, Runnable t) {
        try { t.run(); passed++; System.out.println("PASS  " + name); }
        catch (Throwable e) { failed++; System.out.println("FAIL  " + name + "  -> " + e); }
    }
    static void check(boolean cond, String msg) { if (!cond) throw new AssertionError(msg); }
    static void eq(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("expected " + expected + " but got " + actual);
    }
    static void throwsIAE(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException e) { return; }
        throw new AssertionError("expected IllegalArgumentException");
    }
}

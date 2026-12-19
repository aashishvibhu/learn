public class SlidingWindowLimiter implements RateLimiter {

    public SlidingWindowLimiter(int maxRequests, long windowMillis, Clock clock) {
        // TODO
    }

    @Override
    public Decision tryAcquire(String clientId, long cost) {
        throw new UnsupportedOperationException("TODO");
    }
}

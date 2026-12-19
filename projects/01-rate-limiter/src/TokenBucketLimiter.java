public class TokenBucketLimiter implements RateLimiter {

    public TokenBucketLimiter(long capacity, double refillPerSecond, Clock clock) {
        // TODO
    }

    @Override
    public Decision tryAcquire(String clientId, long cost) {
        throw new UnsupportedOperationException("TODO");
    }
}

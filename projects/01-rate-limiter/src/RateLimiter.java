public interface RateLimiter {
    Decision tryAcquire(String clientId, long cost);
}

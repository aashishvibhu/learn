import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public class TokenBucketLimiter implements RateLimiter {
    long capacity;
    double refillPerSecond;
    Clock clock;

    ConcurrentHashMap<String, TokenBucketLimiterQueue> map = new ConcurrentHashMap<>();

    public TokenBucketLimiter(long capacity, double refillPerSecond, Clock clock) {
        if (capacity <= 0 || refillPerSecond <= 0 || clock == null) throw new IllegalArgumentException();
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.clock = clock;
    }

    @Override
    public CheckDecision check(String clientId, long cost) {
        updateTokens(clientId);


        Bucket bucket = map.get(clientId).bucket();

        boolean allowed = bucket.tokensRemaining >= cost;

        return new CheckDecision(cost, new Decision(
                allowed,
                allowed ? (long) bucket.tokensRemaining - cost : (long) bucket.tokensRemaining,
                allowed? 0 : (long) (cost <= capacity ? Math.ceil((cost - bucket.tokensRemaining) / refillPerSecond * 1000.0) : -1))
        );
    }

    @Override
    public void commit(String clientId, long cost, CheckDecision checkDecision) {
        try {
            map.get(clientId).bucket().tokensRemaining -= checkDecision.cost;
        } finally {
            map.get(clientId).lock().unlock();
        }
    }

    @Override
    public ReentrantLock getLock(String clientId) {
        return map.get(clientId).lock();
    }

    public void updateTokens(String clientId) {
        long timeNowMillis = clock.nowMillis();

        if (!map.containsKey(clientId)) {
            map.computeIfAbsent(clientId, _ -> new TokenBucketLimiterQueue(new Bucket(capacity, timeNowMillis), new ReentrantLock()));
            map.get(clientId).lock().lock();
        } else {
            map.get(clientId).lock().lock();
            Bucket bucket = map.get(clientId).bucket();
            double differenceTimeInSeconds = (timeNowMillis - bucket.lastUpdated) / 1000.0;

            bucket.lastUpdated = timeNowMillis;
            bucket.tokensRemaining = Math.min(bucket.tokensRemaining + (differenceTimeInSeconds * refillPerSecond), capacity);
        }
    }
}

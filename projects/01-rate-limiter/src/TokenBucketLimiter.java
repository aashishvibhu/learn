import java.util.HashMap;

public class TokenBucketLimiter implements RateLimiter {
    long capacity;
    double refillPerSecond;
    Clock clock;

    HashMap<String, Bucket> map = new HashMap<>();

    public TokenBucketLimiter(long capacity, double refillPerSecond, Clock clock) {
        if (capacity <= 0 || refillPerSecond <= 0 || clock == null) throw new IllegalArgumentException();
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.clock = clock;
    }

    @Override
    public CheckDecision check(String clientId, long cost) {
        updateTokens(clientId);

        Bucket bucket = map.get(clientId);

        boolean allowed = bucket.tokensRemaining >= cost;

        return new CheckDecision(cost, new Decision(
                allowed,
                allowed ? (long) bucket.tokensRemaining - cost : (long) bucket.tokensRemaining,
                allowed? 0 : (long) (cost <= capacity ? Math.ceil((cost - bucket.tokensRemaining) / refillPerSecond * 1000.0) : -1))
        );
    }

    @Override
    public void commit(String clientId, long cost, CheckDecision checkDecision) {
        map.get(clientId).tokensRemaining -= checkDecision.cost;
    }

    public void updateTokens(String clientId) {
        long timeNowMillis = clock.nowMillis();
        if (!map.containsKey(clientId)) {
            map.put(clientId, new Bucket(capacity, timeNowMillis));
        } else {
            Bucket bucket = map.get(clientId);
            double differenceTimeInSeconds = (timeNowMillis - bucket.lastUpdated) / 1000.0;

            bucket.lastUpdated = timeNowMillis;
            bucket.tokensRemaining = Math.min(bucket.tokensRemaining + (differenceTimeInSeconds * refillPerSecond), capacity);
        }
    }
}

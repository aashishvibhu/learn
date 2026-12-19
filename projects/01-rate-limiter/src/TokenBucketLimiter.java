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
    public Decision tryAcquire(String clientId, long cost) {

        if (clientId == null || clientId.isBlank() || cost <= 0) throw new IllegalArgumentException();

        updateTokens(clientId);

        Bucket bucket = map.get(clientId);

        boolean allowed = bucket.tokensRemaining >= cost;

        if (allowed) bucket.tokensRemaining -= cost;
        return new Decision(
                allowed,
                (long) bucket.tokensRemaining,
                allowed? 0 : (long) (cost <= capacity ? Math.ceil((cost - bucket.tokensRemaining) / refillPerSecond * 1000.0) : -1)
                );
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

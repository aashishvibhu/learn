import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Queue;

public class SlidingWindowLimiter implements RateLimiter {
    int maxRequests;
    long windowMillis;
    Clock clock;

    HashMap<String, Queue<Long>> map = new HashMap<>();

    public SlidingWindowLimiter(int maxRequests, long windowMillis, Clock clock) {
        if (maxRequests <= 0 || windowMillis <= 0 || clock == null) throw new IllegalArgumentException();
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    @Override
    public Decision tryAcquire(String clientId, long cost) {
        if (clientId == null || clientId.isBlank() || cost <= 0) throw new IllegalArgumentException();

        if (!map.containsKey(clientId)) {
            map.put(clientId, new ArrayDeque<>());
        }

        Queue<Long> queue = map.get(clientId);
        long timeNow = clock.nowMillis();

        while (!queue.isEmpty() && queue.peek() <= timeNow - windowMillis) {
            queue.poll();
        }

        if (queue.size() >= maxRequests) {
            return new Decision(false, 0, windowMillis + queue.peek() - timeNow);
        }

        queue.add(timeNow);

        return new Decision(true, maxRequests - queue.size(), 0);


    }
}

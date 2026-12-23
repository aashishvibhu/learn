import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public class SlidingWindowLimiter implements RateLimiter {
    int maxRequests;
    long windowMillis;
    Clock clock;

    ConcurrentHashMap<String, SlidingWindowLimiterQueue> map = new ConcurrentHashMap<>();

    public SlidingWindowLimiter(int maxRequests, long windowMillis, Clock clock) {
        if (maxRequests <= 0 || windowMillis <= 0 || clock == null) throw new IllegalArgumentException();
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    @Override
    public CheckDecision check(String clientId, long cost) {
        map.computeIfAbsent(clientId,_ -> new SlidingWindowLimiterQueue(new ArrayDeque<>(), new ReentrantLock()));

        map.get(clientId).lock().lock();

        Queue<Long> queue = map.get(clientId).queue();
        long timeNow = clock.nowMillis();

        while (!queue.isEmpty() && queue.peek() <= timeNow - windowMillis) {
            queue.poll();
        }

        if (queue.size() >= maxRequests) {
            return new CheckDecision(timeNow, new Decision(false, 0, windowMillis + queue.peek() - timeNow));
        }

        return new CheckDecision(timeNow, new Decision(true, maxRequests - queue.size() - 1, 0));
    }

    @Override
    public void commit(String clientId, long cost, CheckDecision checkDecision) {
        try {
            Queue<Long> queue = map.get(clientId).queue();
            queue.add(checkDecision.cost);
        } finally {
            map.get(clientId).lock().unlock();
        }
    }

    @Override
    public ReentrantLock getLock(String clientId) {
        return map.get(clientId).lock();
    }
}

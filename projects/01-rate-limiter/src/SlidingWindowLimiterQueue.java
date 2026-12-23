import java.util.Queue;
import java.util.concurrent.locks.ReentrantLock;

public record SlidingWindowLimiterQueue(Queue<Long> queue, ReentrantLock lock) { }

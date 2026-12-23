import java.util.concurrent.locks.ReentrantLock;

public record TokenBucketLimiterQueue(Bucket bucket, ReentrantLock lock) { }

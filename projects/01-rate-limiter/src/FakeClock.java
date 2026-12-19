import java.util.concurrent.atomic.AtomicLong;

public final class FakeClock implements Clock {
    private final AtomicLong now;
    public FakeClock(long startMillis) { this.now = new AtomicLong(startMillis); }
    @Override public long nowMillis() { return now.get(); }
    public void advance(long millis) { now.addAndGet(millis); }
}

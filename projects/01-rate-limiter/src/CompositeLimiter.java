import java.util.List;

public class CompositeLimiter implements RateLimiter {

    public CompositeLimiter(List<RateLimiter> limiters) {
        // TODO (you may change the element type if your design needs a richer contract)
    }

    @Override
    public Decision tryAcquire(String clientId, long cost) {
        throw new UnsupportedOperationException("TODO");
    }
}

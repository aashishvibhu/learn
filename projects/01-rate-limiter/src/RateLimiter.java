import java.util.concurrent.locks.ReentrantLock;

public interface RateLimiter {
    default Decision tryAcquire(String clientId, long cost) {

        if (clientId == null || clientId.isBlank() || cost <= 0) throw new IllegalArgumentException();

        CheckDecision checkDecision = check(clientId, cost);
        if (checkDecision.decision.allowed()) commit(clientId, cost, checkDecision);
        else getLock(clientId).unlock();
        return checkDecision.decision;
    }

    CheckDecision check(String clientId, long cost);
    void commit(String clientId, long cost, CheckDecision checkDecision);

    ReentrantLock getLock(String clientId);
}

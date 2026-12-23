import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;

public class CompositeLimiter implements RateLimiter {

    List<RateLimiter> rateLimiters;

    public CompositeLimiter(List<RateLimiter> limiters) {
        this.rateLimiters = limiters;
    }

    @Override
    public Decision tryAcquire(String clientId, long cost) {

        if (clientId == null || clientId.isBlank() || cost <= 0) throw new IllegalArgumentException();

        Map<RateLimiter, CheckDecision> checkDecisionMap = rateLimiters.stream()
                .collect(Collectors.toMap(
                        Function.identity(),
                        rateLimiter -> rateLimiter.check(clientId, cost)
                ));

        boolean allAllowed = checkDecisionMap.values().stream()
                .allMatch(checkDecision -> checkDecision.decision.allowed());

        long minimumRemaining = checkDecisionMap.values().stream()
                .min(Comparator.comparingLong(checkDecision -> checkDecision.decision.remaining())).orElse(new CheckDecision(0, new Decision(false, 0,0))).decision.remaining();

        if(allAllowed) {
            rateLimiters.forEach(rateLimiter -> rateLimiter.commit(clientId, cost, checkDecisionMap.get(rateLimiter)));
            return new Decision(true, minimumRemaining, 0);
        } else {
            rateLimiters.forEach(rateLimiter -> rateLimiter.getLock(clientId).unlock());
        }

        boolean ifAnyRequestCanNeverSucceed = checkDecisionMap.values().stream()
                .anyMatch(checkDecision -> checkDecision.decision.retryAfterMillis() == -1);

        long maximumRetryAfter = checkDecisionMap.values().stream()
                .max(Comparator.comparingLong(checkDecision -> checkDecision.decision.retryAfterMillis())).orElse(new CheckDecision(0, new Decision(false, 0, 0))).decision.retryAfterMillis();


        return new Decision(
                false,
                minimumRemaining,
                ifAnyRequestCanNeverSucceed? -1 : maximumRetryAfter
        );
    }

    @Override
    public CheckDecision check(String clientId, long cost) {
        return null;
    }

    @Override
    public void commit(String clientId, long cost, CheckDecision checkDecision) {

    }

    @Override
    public ReentrantLock getLock(String clientId) {
        return null;
    }
}

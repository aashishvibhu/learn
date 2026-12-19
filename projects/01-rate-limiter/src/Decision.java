public record Decision(
        boolean allowed,
        long remaining,
        long retryAfterMillis) {

    public static Decision getCapacityOverloadedDecision(long remaining) {
        return new Decision(false, remaining, -1);
    }
}

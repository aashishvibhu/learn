public class Bucket {
    double tokensRemaining;
    long lastUpdated;

    public Bucket(double tokensRemaining, long lastUpdated) {
        this.tokensRemaining = tokensRemaining;
        this.lastUpdated = lastUpdated;
    }
}

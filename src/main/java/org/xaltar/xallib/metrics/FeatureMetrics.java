package org.xaltar.xallib.metrics;

/** Counters and rolling statistics for a single feature. */
public final class FeatureMetrics {
    public static final int HISTORY_SIZE = 256;

    private final String feature;
    private final RollingStats perCall = new RollingStats(HISTORY_SIZE);
    private long calls;
    private long totalSavedNanos;

    public FeatureMetrics(String feature) {
        if (feature == null || feature.isBlank()) {
            throw new IllegalArgumentException("feature must not be blank");
        }
        this.feature = feature;
    }

    public String feature() {
        return feature;
    }

    public synchronized void recordCall() {
        calls++;
    }

    /** Records a call and the time it saved (negative when the feature costs time). */
    public synchronized void recordSaving(long savedNanos) {
        calls++;
        totalSavedNanos += savedNanos;
        perCall.add(savedNanos);
    }

    public synchronized long calls() {
        return calls;
    }

    public synchronized long totalSavedNanos() {
        return totalSavedNanos;
    }

    public synchronized double averageSavedNanos() {
        return calls == 0 ? 0.0 : (double) totalSavedNanos / calls;
    }

    public synchronized RollingStats perCall() {
        return perCall;
    }

    /**
     * Returns {@code true} when at least {@code minimumCalls} calls were recorded and the net
     * saving is negative.
     */
    public synchronized boolean isNetNegative(int minimumCalls) {
        return calls >= minimumCalls && totalSavedNanos < 0;
    }

    public synchronized FeatureSnapshot snapshot() {
        return new FeatureSnapshot(feature, calls, totalSavedNanos, averageSavedNanos());
    }

    public synchronized void reset() {
        calls = 0;
        totalSavedNanos = 0;
        perCall.reset();
    }
}

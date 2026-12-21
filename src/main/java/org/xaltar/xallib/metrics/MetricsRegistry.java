package org.xaltar.xallib.metrics;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Registry of per-feature metrics with human readable reports. */
public final class MetricsRegistry {
    private final Map<String, FeatureMetrics> features = new LinkedHashMap<>();

    public synchronized FeatureMetrics feature(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("feature key must not be blank");
        }
        return features.computeIfAbsent(key, FeatureMetrics::new);
    }

    public synchronized void recordCall(String key) {
        feature(key).recordCall();
    }

    public synchronized void recordSaving(String key, long savedNanos) {
        feature(key).recordSaving(savedNanos);
    }

    public synchronized List<FeatureSnapshot> snapshot() {
        List<FeatureSnapshot> result = new ArrayList<>(features.size());
        for (FeatureMetrics metrics : features.values()) {
            result.add(metrics.snapshot());
        }
        return List.copyOf(result);
    }

    /** Keys of features whose net saving is negative after enough calls. */
    public synchronized List<String> netNegativeFeatures(int minimumCalls) {
        List<String> result = new ArrayList<>();
        for (FeatureMetrics metrics : features.values()) {
            if (metrics.isNetNegative(minimumCalls)) {
                result.add(metrics.feature());
            }
        }
        return List.copyOf(result);
    }

    public synchronized String textReport() {
        return renderReport(false);
    }

    public synchronized String markdownReport() {
        return renderReport(true);
    }

    public synchronized void reset() {
        for (FeatureMetrics metrics : features.values()) {
            metrics.reset();
        }
    }

    private String renderReport(boolean markdown) {
        List<FeatureSnapshot> snapshots = snapshot();
        StringBuilder builder = new StringBuilder();
        if (markdown) {
            builder.append("| Feature | Calls | Saved (ms) | Avg (µs) |\n");
            builder.append("| --- | ---: | ---: | ---: |\n");
        } else {
            builder.append(String.format(
                    Locale.ROOT, "%-24s %8s %14s %12s%n", "Feature", "Calls", "Saved (ms)", "Avg (µs)"));
        }
        if (snapshots.isEmpty()) {
            builder.append(markdown ? "| _(none)_ | 0 | 0.000 | 0.0 |\n" : "(no metrics recorded)\n");
            return builder.toString();
        }
        for (FeatureSnapshot snapshot : snapshots) {
            String savedMs = String.format(Locale.ROOT, "%.3f", snapshot.totalSavedNanos() / 1_000_000.0);
            String averageUs = String.format(Locale.ROOT, "%.1f", snapshot.averageSavedNanos() / 1_000.0);
            if (markdown) {
                builder.append("| ")
                        .append(snapshot.feature())
                        .append(" | ")
                        .append(snapshot.calls())
                        .append(" | ")
                        .append(savedMs)
                        .append(" | ")
                        .append(averageUs)
                        .append(" |\n");
            } else {
                builder.append(String.format(
                        Locale.ROOT,
                        "%-24s %8d %14s %12s%n",
                        snapshot.feature(),
                        snapshot.calls(),
                        savedMs,
                        averageUs));
            }
        }
        return builder.toString();
    }
}

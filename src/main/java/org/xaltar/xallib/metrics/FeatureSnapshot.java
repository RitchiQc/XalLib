package org.xaltar.xallib.metrics;

/** Immutable summary of one feature's recorded metrics. */
public record FeatureSnapshot(
        String feature, long calls, long totalSavedNanos, double averageSavedNanos) {
}

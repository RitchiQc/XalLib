package org.xaltar.xallib.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MetricsTest {
    @Test
    void rollingStatsTracksWindow() {
        RollingStats stats = new RollingStats(3);
        assertTrue(stats.isEmpty());
        assertEquals(0, stats.min());
        assertEquals(0.0, stats.mean());
        stats.add(10);
        stats.add(20);
        stats.add(30);
        assertEquals(3, stats.count());
        assertEquals(60, stats.sum());
        assertEquals(10, stats.min());
        assertEquals(30, stats.max());
        assertEquals(20.0, stats.mean());
        assertEquals(10, stats.percentile(0.0));
        assertEquals(20, stats.percentile(0.5));
        assertEquals(30, stats.percentile(0.99));
        stats.add(40);
        assertEquals(3, stats.count());
        assertEquals(20, stats.min());
        assertEquals(40, stats.max());
        assertEquals(90, stats.sum());
        assertEquals(3, stats.snapshot().size());
        stats.reset();
        assertEquals(0, stats.count());
    }

    @Test
    void featureMetricsDetectNetNegative() {
        FeatureMetrics metrics = new FeatureMetrics("hudCache");
        metrics.recordCall();
        assertEquals(1, metrics.calls());
        metrics.recordSaving(1_000_000);
        metrics.recordSaving(-3_000_000);
        assertEquals(3, metrics.calls());
        assertEquals(-2_000_000, metrics.totalSavedNanos());
        assertEquals(-666_666.666, metrics.averageSavedNanos(), 0.01);
        assertTrue(metrics.isNetNegative(3));
        assertFalse(metrics.isNetNegative(4));
        assertEquals(2, metrics.perCall().count());
        FeatureSnapshot snapshot = metrics.snapshot();
        assertEquals("hudCache", snapshot.feature());
        assertEquals(3, snapshot.calls());
        metrics.reset();
        assertEquals(0, metrics.calls());
    }

    @Test
    void registryBuildsReports() {
        MetricsRegistry registry = new MetricsRegistry();
        registry.recordSaving("f3Cache", 2_000_000);
        registry.recordCall("guiItemCache");
        registry.recordSaving("hudCache", -5_000_000);
        assertEquals(3, registry.snapshot().size());
        String text = registry.textReport();
        assertTrue(text.contains("f3Cache"));
        assertTrue(text.contains("2.000"));
        assertTrue(text.contains("guiItemCache"));
        String markdown = registry.markdownReport();
        assertTrue(markdown.contains("| Feature | Calls | Saved (ms) | Avg (µs) |"));
        assertTrue(markdown.contains("| f3Cache | 1 | 2.000 | 2000.0 |"));
        assertEquals(List.of("hudCache"), registry.netNegativeFeatures(1));
        assertFalse(new MetricsRegistry().textReport().isEmpty());
        assertFalse(new MetricsRegistry().markdownReport().isEmpty());
        registry.reset();
        assertEquals(0, registry.snapshot().get(0).calls());
    }
}

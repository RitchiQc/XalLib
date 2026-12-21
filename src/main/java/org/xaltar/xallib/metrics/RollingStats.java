package org.xaltar.xallib.metrics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Bounded ring buffer of measurements with basic statistics. */
public final class RollingStats {
    private final long[] values;
    private int next;
    private int size;

    public RollingStats(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.values = new long[capacity];
    }

    public synchronized void add(long value) {
        values[next] = value;
        next = (next + 1) % values.length;
        if (size < values.length) {
            size++;
        }
    }

    public synchronized long count() {
        return size;
    }

    public synchronized boolean isEmpty() {
        return size == 0;
    }

    public synchronized long sum() {
        long sum = 0;
        for (int index = 0; index < size; index++) {
            sum += values[index];
        }
        return sum;
    }

    public synchronized long min() {
        if (size == 0) {
            return 0;
        }
        long min = values[0];
        for (int index = 1; index < size; index++) {
            min = Math.min(min, values[index]);
        }
        return min;
    }

    public synchronized long max() {
        if (size == 0) {
            return 0;
        }
        long max = values[0];
        for (int index = 1; index < size; index++) {
            max = Math.max(max, values[index]);
        }
        return max;
    }

    public synchronized double mean() {
        return size == 0 ? 0.0 : (double) sum() / size;
    }

    /** Nearest-rank percentile, {@code percentile} clamped to [0, 1]. Returns 0 when empty. */
    public synchronized long percentile(double percentile) {
        if (size == 0) {
            return 0;
        }
        double clamped = Math.max(0.0, Math.min(1.0, percentile));
        long[] copy = Arrays.copyOf(values, size);
        Arrays.sort(copy);
        int rank = (int) Math.ceil(clamped * copy.length) - 1;
        if (rank < 0) {
            rank = 0;
        }
        return copy[Math.min(rank, copy.length - 1)];
    }

    public synchronized List<Long> snapshot() {
        List<Long> copy = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            copy.add(values[index]);
        }
        return List.copyOf(copy);
    }

    public synchronized void reset() {
        size = 0;
        next = 0;
    }
}

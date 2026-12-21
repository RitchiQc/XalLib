package org.xaltar.xallib.event;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Simple typed event bus with priorities and error isolation. */
public final class EventBus {
    public static final int PRIORITY_HIGHEST = 0;
    public static final int PRIORITY_HIGH = 25;
    public static final int PRIORITY_NORMAL = 50;
    public static final int PRIORITY_LOW = 75;
    public static final int PRIORITY_LOWEST = 100;

    private record Entry(Class<?> type, int priority, long sequence, Consumer<Object> listener) {
    }

    private final List<Entry> entries = new ArrayList<>();
    private long sequence;
    private volatile Consumer<Throwable> errorHandler = throwable -> {
    };

    public <E> Subscription subscribe(Class<E> type, Consumer<E> listener) {
        return subscribe(type, PRIORITY_NORMAL, listener);
    }

    public synchronized <E> Subscription subscribe(Class<E> type, int priority, Consumer<E> listener) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(listener, "listener");
        Entry entry = new Entry(type, priority, sequence++, event -> listener.accept(type.cast(event)));
        entries.add(entry);
        return () -> remove(entry);
    }

    private synchronized void remove(Entry entry) {
        entries.remove(entry);
    }

    public void setErrorHandler(Consumer<Throwable> errorHandler) {
        this.errorHandler = errorHandler == null ? throwable -> {
        } : errorHandler;
    }

    /** Posts an event to every subscriber whose type accepts it, in priority order. */
    public void post(Object event) {
        Objects.requireNonNull(event, "event");
        List<Entry> snapshot;
        synchronized (this) {
            snapshot = new ArrayList<>(entries);
        }
        snapshot.sort(Comparator.comparingInt(Entry::priority).thenComparingLong(Entry::sequence));
        for (Entry entry : snapshot) {
            if (!entry.type().isInstance(event)) {
                continue;
            }
            try {
                entry.listener().accept(event);
            } catch (RuntimeException e) {
                errorHandler.accept(e);
            }
        }
    }

    /** Handle allowing a subscriber to be removed. */
    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}

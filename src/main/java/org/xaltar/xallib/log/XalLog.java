package org.xaltar.xallib.log;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Tag-based logger dispatching records to removable sinks. */
public final class XalLog {
    private static volatile LogLevel minLevel = LogLevel.INFO;
    private static final List<Consumer<LogRecord>> SINKS = new CopyOnWriteArrayList<>();

    private final String tag;

    private XalLog(String tag) {
        this.tag = tag;
    }

    public static XalLog forTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new IllegalArgumentException("tag must not be blank");
        }
        return new XalLog(tag);
    }

    public static void setMinLevel(LogLevel level) {
        minLevel = Objects.requireNonNull(level, "level");
    }

    public static LogLevel minLevel() {
        return minLevel;
    }

    public static AutoCloseable addSink(Consumer<LogRecord> sink) {
        Objects.requireNonNull(sink, "sink");
        SINKS.add(sink);
        return () -> SINKS.remove(sink);
    }

    /** Adds a sink writing formatted records to {@code System.err}. */
    public static AutoCloseable addConsoleSink() {
        return addSink(record -> System.err.println(record.format()));
    }

    public String tag() {
        return tag;
    }

    public void log(LogLevel level, String message) {
        log(level, message, null);
    }

    public void log(LogLevel level, String message, Throwable error) {
        Objects.requireNonNull(level, "level");
        if (level.ordinal() < minLevel.ordinal()) {
            return;
        }
        LogRecord record = new LogRecord(System.currentTimeMillis(), level, tag, message, error);
        for (Consumer<LogRecord> sink : SINKS) {
            try {
                sink.accept(record);
            } catch (RuntimeException ignored) {
                // A faulty sink must never break the caller.
            }
        }
    }

    public void trace(String message) {
        log(LogLevel.TRACE, message);
    }

    public void debug(String message) {
        log(LogLevel.DEBUG, message);
    }

    public void info(String message) {
        log(LogLevel.INFO, message);
    }

    public void warn(String message) {
        log(LogLevel.WARN, message);
    }

    public void warn(String message, Throwable error) {
        log(LogLevel.WARN, message, error);
    }

    public void error(String message) {
        log(LogLevel.ERROR, message);
    }

    public void error(String message, Throwable error) {
        log(LogLevel.ERROR, message, error);
    }
}

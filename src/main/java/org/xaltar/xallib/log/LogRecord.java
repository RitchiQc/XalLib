package org.xaltar.xallib.log;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Immutable log entry handed to sinks. */
public record LogRecord(long timestampMillis, LogLevel level, String tag, String message, Throwable error) {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    public String format() {
        StringBuilder builder = new StringBuilder();
        builder.append('[').append(TIME.format(Instant.ofEpochMilli(timestampMillis))).append(']');
        builder.append(" [").append(level).append(']');
        builder.append(" [").append(tag).append("] ");
        if (message != null) {
            builder.append(message);
        }
        if (error != null) {
            builder.append(" (").append(error.getClass().getSimpleName());
            if (error.getMessage() != null && !error.getMessage().isBlank()) {
                builder.append(": ").append(error.getMessage());
            }
            builder.append(')');
        }
        return builder.toString();
    }
}

package org.xaltar.xallib.config;

/** Notification emitted when a configuration value changes. */
public record ConfigChange(String key, Object previous, Object value) {
}

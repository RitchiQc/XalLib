package org.xaltar.xallib.feature;

import java.util.Set;

/** A toggleable unit of behaviour managed by a {@link FeatureRegistry}. */
public interface Feature {
    /** Unique stable key, for example {@code "f3Cache"}. */
    String key();

    /** Keys of features that must be enabled before this one. */
    default Set<String> dependencies() {
        return Set.of();
    }

    /** Human readable description. */
    default String description() {
        return "";
    }

    /** Called once when the feature is enabled. */
    void enable() throws Exception;

    /** Called once when the feature is disabled. */
    void disable() throws Exception;
}

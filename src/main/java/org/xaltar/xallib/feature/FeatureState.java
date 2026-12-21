package org.xaltar.xallib.feature;

/** Lifecycle state of a registered feature. */
public enum FeatureState {
    /** Registered but never started. */
    REGISTERED,
    /** Enabled successfully. */
    ENABLED,
    /** Deliberately disabled. */
    DISABLED,
    /** Enable or disable threw an exception. */
    FAILED
}

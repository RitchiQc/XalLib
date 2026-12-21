package org.xaltar.xallib.feature;

/** Notification emitted when a feature changes state. */
public record FeatureChange(String key, FeatureState previous, FeatureState next, String error) {
}

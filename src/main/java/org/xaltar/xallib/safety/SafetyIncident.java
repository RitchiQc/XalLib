package org.xaltar.xallib.safety;

/** Recorded crash or auto-disable event. */
public record SafetyIncident(long timestampMillis, String feature, String reason) {
}

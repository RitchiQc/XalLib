package org.xaltar.xallib.safety;

import java.util.List;

/**
 * Outcome of {@link SafetyGuard#beginSession(List)}.
 *
 * @param previousCrash whether the previous session ended without a clean shutdown
 * @param autoDisabledFeature feature disabled because of that crash, or {@code null}
 * @param incidents history of incidents (oldest first)
 * @param autoDisabledFeatures every feature currently persisted as auto-disabled
 * @param safeMode whether safe mode is enabled
 */
public record SafetyResult(
        boolean previousCrash,
        String autoDisabledFeature,
        List<SafetyIncident> incidents,
        List<String> autoDisabledFeatures,
        boolean safeMode) {
    public SafetyResult {
        incidents = incidents == null ? List.of() : List.copyOf(incidents);
        autoDisabledFeatures = autoDisabledFeatures == null ? List.of() : List.copyOf(autoDisabledFeatures);
    }
}

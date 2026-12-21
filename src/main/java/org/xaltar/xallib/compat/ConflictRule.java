package org.xaltar.xallib.compat;

import java.util.Objects;
import java.util.Set;

/** Action to apply when a given mod is installed. */
public record ConflictRule(String modId, ConflictAction action, Set<String> features, String reason) {
    public ConflictRule {
        if (modId == null || modId.isBlank()) {
            throw new IllegalArgumentException("modId must not be blank");
        }
        action = Objects.requireNonNull(action, "action");
        features = features == null ? Set.of() : Set.copyOf(features);
        reason = reason == null ? "" : reason;
    }

    public static ConflictRule disableFeature(String modId, String reason, String... features) {
        return new ConflictRule(modId, ConflictAction.DISABLE_FEATURE, Set.of(features), reason);
    }

    public static ConflictRule forceOpenGl(String modId, String reason) {
        return new ConflictRule(modId, ConflictAction.FORCE_OPENGL, Set.of(), reason);
    }

    public static ConflictRule warn(String modId, String reason) {
        return new ConflictRule(modId, ConflictAction.WARN, Set.of(), reason);
    }
}

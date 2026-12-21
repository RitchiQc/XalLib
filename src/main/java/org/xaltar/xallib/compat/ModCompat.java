package org.xaltar.xallib.compat;

import java.util.Objects;

/**
 * Classification rule for a mod. A rule applies when the mod id matches (case-insensitive) and the
 * installed version is at least {@code minVersion}. A {@code null} or blank {@code minVersion}
 * matches any version and acts as a fallback rule.
 */
public record ModCompat(
        String modId, String displayName, String minVersion, ModClass modClass, String note) {
    public ModCompat {
        if (modId == null || modId.isBlank()) {
            throw new IllegalArgumentException("modId must not be blank");
        }
        if (displayName == null || displayName.isBlank()) {
            displayName = modId;
        }
        modClass = Objects.requireNonNull(modClass, "modClass");
        note = note == null ? "" : note;
    }

    /** Convenience factory for a rule that matches any version. */
    public static ModCompat anyVersion(String modId, String displayName, ModClass modClass, String note) {
        return new ModCompat(modId, displayName, null, modClass, note);
    }

    /** Convenience factory for a version-gated rule. */
    public static ModCompat fromVersion(
            String modId, String minVersion, String displayName, ModClass modClass, String note) {
        return new ModCompat(modId, displayName, minVersion, modClass, note);
    }

    public boolean matches(InstalledMod mod) {
        if (mod == null || !modId.equalsIgnoreCase(mod.id())) {
            return false;
        }
        if (minVersion == null || minVersion.isBlank()) {
            return true;
        }
        return Versions.compare(mod.version(), minVersion) >= 0;
    }
}

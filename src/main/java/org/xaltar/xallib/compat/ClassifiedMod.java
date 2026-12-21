package org.xaltar.xallib.compat;

import java.util.Objects;

/** Classification of one installed mod. */
public record ClassifiedMod(
        InstalledMod mod, ModClass modClass, String displayName, String note) {
    public ClassifiedMod {
        Objects.requireNonNull(mod, "mod");
        Objects.requireNonNull(modClass, "modClass");
        displayName = displayName == null || displayName.isBlank() ? mod.id() : displayName;
        note = note == null ? "" : note;
    }
}

package org.xaltar.xallib.compat;

/** A mod installed in an instance, as reported by the mod loader. */
public record InstalledMod(String id, String version) {
    public InstalledMod {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("mod id must not be blank");
        }
        version = version == null ? "" : version;
    }
}

package org.xaltar.xallib.compat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Resolves the effective graphics backend for an instance from the requested mode, the Minecraft
 * version, the availability of the XalVulkan backend and the installed mods.
 */
public final class CompatResolver {
    /** First Minecraft version shipping a native Vulkan renderer. */
    public static final String NATIVE_VULKAN_VERSION = "26.2";

    private final List<ModCompat> modRules;
    private final List<ConflictRule> conflictRules;

    public CompatResolver(Collection<ModCompat> modRules, Collection<ConflictRule> conflictRules) {
        this.modRules = modRules == null ? List.of() : List.copyOf(modRules);
        this.conflictRules = conflictRules == null ? List.of() : List.copyOf(conflictRules);
    }

    public List<ModCompat> modRules() {
        return modRules;
    }

    public List<ConflictRule> conflictRules() {
        return conflictRules;
    }

    public CompatDecision resolve(
            GraphicsMode mode,
            String minecraftVersion,
            boolean xalVulkanAvailable,
            Collection<InstalledMod> installedMods) {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(installedMods, "installedMods");
        Map<String, InstalledMod> installedById = new LinkedHashMap<>();
        for (InstalledMod mod : installedMods) {
            if (mod != null) {
                installedById.putIfAbsent(mod.id().toLowerCase(Locale.ROOT), mod);
            }
        }
        List<ClassifiedMod> classified = classify(installedById.values());
        List<String> warnings = new ArrayList<>();
        Set<String> disabledFeatures = new LinkedHashSet<>();
        boolean forceOpenGlByRule = false;
        for (ConflictRule rule : conflictRules) {
            InstalledMod mod = installedById.get(rule.modId().toLowerCase(Locale.ROOT));
            if (mod == null) {
                continue;
            }
            switch (rule.action()) {
                case DISABLE_FEATURE -> {
                    if (!rule.features().isEmpty()) {
                        disabledFeatures.addAll(rule.features());
                        warnings.add(rule.reason());
                    }
                }
                case FORCE_OPENGL -> forceOpenGlByRule = true;
                case WARN -> warnings.add(rule.reason());
                default -> throw new IllegalStateException("Unhandled conflict action: " + rule.action());
            }
        }
        List<String> glOnly = new ArrayList<>();
        for (ClassifiedMod classifiedMod : classified) {
            if (classifiedMod.modClass() == ModClass.GL_ONLY) {
                glOnly.add(classifiedMod.displayName() + " (" + classifiedMod.mod().id() + ")");
            }
        }
        boolean nativeVulkan =
                minecraftVersion != null
                        && Versions.compare(minecraftVersion, NATIVE_VULKAN_VERSION) >= 0;
        List<String> reasons = new ArrayList<>();
        Backend backend;
        switch (mode) {
            case OPENGL -> {
                backend = Backend.OPENGL;
                reasons.add("OpenGL forced by settings");
            }
            case VULKAN -> {
                backend = Backend.VULKAN;
                if (!glOnly.isEmpty()) {
                    warnings.add("Vulkan forced but OpenGL-only mods are installed: " + String.join(", ", glOnly));
                }
                if (!nativeVulkan && !xalVulkanAvailable) {
                    warnings.add("Vulkan is not available before Minecraft " + NATIVE_VULKAN_VERSION + " without XalVulkan");
                }
            }
            case AUTO -> {
                if (forceOpenGlByRule || !glOnly.isEmpty()) {
                    backend = Backend.OPENGL;
                    if (!glOnly.isEmpty()) {
                        reasons.add("OpenGL selected: OpenGL-only mods detected (" + String.join(", ", glOnly) + ")");
                    } else {
                        reasons.add("OpenGL selected: a conflict rule requires OpenGL");
                    }
                } else if (nativeVulkan) {
                    backend = Backend.VULKAN;
                    reasons.add("Vulkan selected: Minecraft " + minecraftVersion + " provides a native Vulkan renderer");
                } else if (xalVulkanAvailable) {
                    backend = Backend.VULKAN;
                    reasons.add("Vulkan selected: XalVulkan backend is available for Minecraft "
                            + (minecraftVersion == null ? "unknown" : minecraftVersion));
                } else {
                    backend = Backend.OPENGL;
                    reasons.add("OpenGL selected: Vulkan requires Minecraft "
                            + NATIVE_VULKAN_VERSION
                            + " or XalVulkan");
                }
            }
            default -> throw new IllegalStateException("Unhandled graphics mode: " + mode);
        }
        return new CompatDecision(
                backend,
                mode,
                reasons,
                warnings,
                Collections.unmodifiableSet(disabledFeatures),
                classified);
    }

    private List<ClassifiedMod> classify(Collection<InstalledMod> mods) {
        List<ClassifiedMod> classified = new ArrayList<>();
        for (InstalledMod mod : mods) {
            ModCompat best = null;
            for (ModCompat rule : modRules) {
                if (!rule.matches(mod)) {
                    continue;
                }
                if (best == null || compareMinVersion(rule.minVersion(), best.minVersion()) > 0) {
                    best = rule;
                }
            }
            if (best != null) {
                classified.add(new ClassifiedMod(mod, best.modClass(), best.displayName(), best.note()));
            }
        }
        return List.copyOf(classified);
    }

    private static int compareMinVersion(String left, String right) {
        boolean leftBlank = left == null || left.isBlank();
        boolean rightBlank = right == null || right.isBlank();
        if (leftBlank) {
            return rightBlank ? 0 : -1;
        }
        if (rightBlank) {
            return 1;
        }
        return Versions.compare(left, right);
    }
}

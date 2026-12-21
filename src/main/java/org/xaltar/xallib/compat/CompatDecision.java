package org.xaltar.xallib.compat;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Result of resolving the graphics backend and mod conflicts for an instance. */
public final class CompatDecision {
    private final Backend backend;
    private final GraphicsMode requestedMode;
    private final List<String> reasons;
    private final List<String> warnings;
    private final Set<String> disabledFeatures;
    private final List<ClassifiedMod> classifiedMods;

    public CompatDecision(
            Backend backend,
            GraphicsMode requestedMode,
            List<String> reasons,
            List<String> warnings,
            Set<String> disabledFeatures,
            List<ClassifiedMod> classifiedMods) {
        this.backend = Objects.requireNonNull(backend, "backend");
        this.requestedMode = Objects.requireNonNull(requestedMode, "requestedMode");
        this.reasons = reasons == null ? List.of() : List.copyOf(reasons);
        this.warnings = warnings == null ? List.of() : List.copyOf(warnings);
        this.disabledFeatures = disabledFeatures == null ? Set.of() : Set.copyOf(disabledFeatures);
        this.classifiedMods = classifiedMods == null ? List.of() : List.copyOf(classifiedMods);
    }

    public Backend backend() {
        return backend;
    }

    public GraphicsMode requestedMode() {
        return requestedMode;
    }

    public List<String> reasons() {
        return reasons;
    }

    public List<String> warnings() {
        return warnings;
    }

    public Set<String> disabledFeatures() {
        return disabledFeatures;
    }

    public List<ClassifiedMod> classifiedMods() {
        return classifiedMods;
    }

    public boolean isVulkan() {
        return backend == Backend.VULKAN;
    }

    public boolean isOpenGl() {
        return backend == Backend.OPENGL;
    }

    @Override
    public String toString() {
        return "CompatDecision{backend="
                + backend
                + ", requestedMode="
                + requestedMode
                + ", reasons="
                + reasons
                + ", warnings="
                + warnings
                + ", disabledFeatures="
                + disabledFeatures
                + "}";
    }
}

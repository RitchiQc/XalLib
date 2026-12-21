package org.xaltar.xallib.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CompatResolverTest {
    private final List<ModCompat> modRules = List.of(
            ModCompat.fromVersion("sodium", "0.9", "Sodium", ModClass.VULKAN_READY, "native Vulkan"),
            ModCompat.anyVersion("sodium", "Sodium", ModClass.NEEDS_PATCH, "OpenGL build"),
            ModCompat.fromVersion("iris", "1.12", "Iris Shaders", ModClass.VULKAN_READY, "Vulkan rewrite"),
            ModCompat.anyVersion("iris", "Iris Shaders", ModClass.NEEDS_PATCH, "OpenGL build"),
            ModCompat.anyVersion("voxy", "Voxy", ModClass.GL_ONLY, "OpenGL only"));

    private final List<ConflictRule> conflicts = List.of(
            ConflictRule.disableFeature("dynamic_fps", "Dynamic FPS already installed", "dynamicFps"),
            ConflictRule.forceOpenGl("voxy", "Voxy requires OpenGL"),
            ConflictRule.warn("polydium", "Polydium provides its own Vulkan backend"));

    private final CompatResolver resolver = new CompatResolver(modRules, conflicts);

    @Test
    void selectsNativeVulkanOnRecentVersions() {
        CompatDecision decision = resolver.resolve(
                GraphicsMode.AUTO,
                "26.4.1",
                false,
                List.of(new InstalledMod("sodium", "0.9.4"), new InstalledMod("lithium", "0.17")));
        assertEquals(Backend.VULKAN, decision.backend());
        assertTrue(decision.isVulkan());
        assertTrue(decision.reasons().get(0).contains("native Vulkan"));
        assertEquals(1, decision.classifiedMods().size());
        assertEquals(ModClass.VULKAN_READY, decision.classifiedMods().get(0).modClass());
    }

    @Test
    void selectsXalVulkanOnOlderVersionsWhenAvailable() {
        assertEquals(
                Backend.VULKAN,
                resolver.resolve(GraphicsMode.AUTO, "26.1.2", true, List.of()).backend());
        CompatDecision fallback = resolver.resolve(GraphicsMode.AUTO, "26.1.2", false, List.of());
        assertEquals(Backend.OPENGL, fallback.backend());
        assertTrue(fallback.reasons().get(0).contains("XalVulkan"));
    }

    @Test
    void openGlOnlyModsForceOpenGlInAutoMode() {
        CompatDecision decision = resolver.resolve(
                GraphicsMode.AUTO, "26.3", false, List.of(new InstalledMod("voxy", "0.2.20")));
        assertEquals(Backend.OPENGL, decision.backend());
        assertTrue(decision.reasons().get(0).contains("Voxy"));
        assertEquals(ModClass.GL_ONLY, decision.classifiedMods().get(0).modClass());
    }

    @Test
    void forcedVulkanWarnsAboutOpenGlOnlyMods() {
        CompatDecision decision = resolver.resolve(
                GraphicsMode.VULKAN, "26.3", false, List.of(new InstalledMod("voxy", "0.2.20")));
        assertEquals(Backend.VULKAN, decision.backend());
        assertTrue(decision.warnings().stream().anyMatch(warning -> warning.contains("Voxy")));
    }

    @Test
    void forcedVulkanOnOldVersionWarnsWithoutXalVulkan() {
        CompatDecision decision = resolver.resolve(GraphicsMode.VULKAN, "26.1.2", false, List.of());
        assertEquals(Backend.VULKAN, decision.backend());
        assertTrue(decision.warnings().stream().anyMatch(warning -> warning.contains("XalVulkan")));
    }

    @Test
    void forcedOpenGlAlwaysWins() {
        CompatDecision decision = resolver.resolve(GraphicsMode.OPENGL, "26.4.1", true, List.of());
        assertEquals(Backend.OPENGL, decision.backend());
        assertTrue(decision.reasons().get(0).contains("forced"));
    }

    @Test
    void conflictRulesDisableFeaturesAndWarn() {
        CompatDecision decision = resolver.resolve(
                GraphicsMode.AUTO,
                "26.3",
                false,
                List.of(new InstalledMod("dynamic_fps", "3.0"), new InstalledMod("polydium", "1.4.48")));
        assertTrue(decision.disabledFeatures().contains("dynamicFps"));
        assertTrue(decision.warnings().stream().anyMatch(warning -> warning.contains("Dynamic FPS")));
        assertTrue(decision.warnings().stream().anyMatch(warning -> warning.contains("Polydium")));
    }

    @Test
    void versionSpecificRulesPickTheMostPreciseMatch() {
        CompatDecision oldSodium = resolver.resolve(
                GraphicsMode.AUTO, "21.1", false, List.of(new InstalledMod("sodium", "0.8.15")));
        assertEquals(ModClass.NEEDS_PATCH, oldSodium.classifiedMods().get(0).modClass());
        CompatDecision newSodium = resolver.resolve(
                GraphicsMode.AUTO, "26.4.1", false, List.of(new InstalledMod("sodium", "0.9.4")));
        assertEquals(ModClass.VULKAN_READY, newSodium.classifiedMods().get(0).modClass());
        CompatDecision oldIris = resolver.resolve(
                GraphicsMode.AUTO, "26.4.1", false, List.of(new InstalledMod("iris", "1.11.4")));
        assertEquals(ModClass.NEEDS_PATCH, oldIris.classifiedMods().get(0).modClass());
        CompatDecision newIris = resolver.resolve(
                GraphicsMode.AUTO, "26.4.1", false, List.of(new InstalledMod("iris", "1.12.3")));
        assertEquals(ModClass.VULKAN_READY, newIris.classifiedMods().get(0).modClass());
    }

    @Test
    void unknownModsAreIgnored() {
        CompatDecision decision = resolver.resolve(
                GraphicsMode.AUTO, "26.4.1", false, List.of(new InstalledMod("unknown", "1.0")));
        assertTrue(decision.classifiedMods().isEmpty());
        assertEquals(Backend.VULKAN, decision.backend());
    }
}

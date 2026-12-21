package org.xaltar.xallib.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FeatureRegistryTest {
    private static final class TestFeature implements Feature {
        private final String key;
        private final Set<String> dependencies;
        private final List<String> events;
        private final boolean failEnable;

        TestFeature(String key, Set<String> dependencies, List<String> events, boolean failEnable) {
            this.key = key;
            this.dependencies = dependencies;
            this.events = events;
            this.failEnable = failEnable;
        }

        @Override
        public String key() {
            return key;
        }

        @Override
        public Set<String> dependencies() {
            return dependencies;
        }

        @Override
        public void enable() throws Exception {
            if (failEnable) {
                throw new IllegalStateException("boom");
            }
            events.add("enable:" + key);
        }

        @Override
        public void disable() {
            events.add("disable:" + key);
        }
    }

    private static TestFeature feature(String key, List<String> events, String... dependencies) {
        return new TestFeature(key, Set.of(dependencies), events, false);
    }

    @Test
    void enablesInDependencyOrder() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(feature("c", events, "b"));
        registry.register(feature("b", events, "a"));
        registry.register(feature("a", events));
        assertTrue(registry.start(List.of("a", "b", "c")).isEmpty());
        assertEquals(List.of("enable:a", "enable:b", "enable:c"), events);
        assertTrue(registry.isEnabled("a"));
        assertEquals(Set.of("a", "b", "c"), registry.enabledKeys());
    }

    @Test
    void skipsFeatureWithMissingDependency() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(feature("a", events));
        registry.register(feature("b", events, "a"));
        List<String> warnings = registry.start(List.of("b"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("missing dependencies"));
        assertEquals(FeatureState.DISABLED, registry.state("a"));
        assertEquals(FeatureState.DISABLED, registry.state("b"));
        assertTrue(events.isEmpty());
    }

    @Test
    void isolatesFailuresAndSkipsDependents() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(new TestFeature("broken", Set.of(), events, true));
        registry.register(feature("dependent", events, "broken"));
        registry.register(feature("good", events));
        List<String> warnings = registry.start(List.of("broken", "dependent", "good"));
        assertEquals(FeatureState.FAILED, registry.state("broken"));
        assertTrue(registry.failures().get("broken").contains("boom"));
        assertEquals(FeatureState.DISABLED, registry.state("dependent"));
        assertEquals(FeatureState.ENABLED, registry.state("good"));
        assertEquals(List.of("enable:good"), events);
        assertTrue(warnings.stream().anyMatch(w -> w.contains("dependent")));
    }

    @Test
    void runtimeEnableRequiresDependencies() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(feature("a", events));
        registry.register(feature("b", events, "a"));
        registry.start(List.of());
        assertFalse(registry.enable("b"));
        assertTrue(registry.enable("a"));
        assertTrue(registry.enable("b"));
        assertTrue(registry.enable("b"));
        assertEquals(List.of("enable:a", "enable:b"), events);
    }

    @Test
    void disablingCascadesToDependents() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(feature("a", events));
        registry.register(feature("b", events, "a"));
        registry.register(feature("c", events, "b"));
        registry.start(List.of("a", "b", "c"));
        assertTrue(registry.disable("a"));
        assertEquals(
                List.of("enable:a", "enable:b", "enable:c", "disable:c", "disable:b", "disable:a"),
                events);
        assertFalse(registry.disable("a"));
    }

    @Test
    void stopAllDisablesInReverseOrder() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(feature("a", events));
        registry.register(feature("b", events, "a"));
        registry.start(List.of("a", "b"));
        registry.stopAll();
        assertEquals(List.of("enable:a", "enable:b", "disable:b", "disable:a"), events);
    }

    @Test
    void detectsCycles() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(feature("a", events, "b"));
        registry.register(feature("b", events, "a"));
        IllegalStateException error =
                assertThrows(IllegalStateException.class, () -> registry.start(List.of("a")));
        assertTrue(error.getMessage().contains("cycle"));
    }

    @Test
    void validatesRegistrationsAndLookups() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        registry.register(feature("a", events));
        assertThrows(IllegalArgumentException.class, () -> registry.register(feature("a", events)));
        assertThrows(
                IllegalArgumentException.class, () -> registry.register(feature("self", events, "self")));
        assertThrows(IllegalArgumentException.class, () -> registry.state("missing"));
        assertThrows(IllegalArgumentException.class, () -> registry.enable("missing"));
        assertThrows(IllegalArgumentException.class, () -> registry.disable("missing"));
        assertTrue(
                registry.start(List.of("ghost")).stream().anyMatch(w -> w.contains("Unknown feature")));
    }

    @Test
    void notifiesStateChanges() {
        FeatureRegistry registry = new FeatureRegistry();
        List<String> events = new ArrayList<>();
        List<FeatureChange> changes = new ArrayList<>();
        registry.addListener(changes::add);
        registry.register(feature("a", events));
        registry.start(List.of("a"));
        assertEquals(1, changes.size());
        assertEquals(FeatureState.REGISTERED, changes.get(0).previous());
        assertEquals(FeatureState.ENABLED, changes.get(0).next());
    }
}

package org.xaltar.xallib.safety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafetyGuardTest {
    @Test
    void firstSessionIsClean(@TempDir Path dir) {
        Path file = dir.resolve("safety.json");
        SafetyResult result = new SafetyGuard(file).beginSession(List.of("f3Cache", "guiItemCache"));
        assertFalse(result.previousCrash());
        assertNull(result.autoDisabledFeature());
        assertTrue(result.incidents().isEmpty());
        assertTrue(Files.exists(file));
    }

    @Test
    void crashDisablesLastArmedFeature(@TempDir Path dir) {
        Path file = dir.resolve("safety.json");
        new SafetyGuard(file).beginSession(List.of("f3Cache", "guiItemCache"));
        SafetyResult result = new SafetyGuard(file).beginSession(List.of("f3Cache", "guiItemCache"));
        assertTrue(result.previousCrash());
        assertEquals("guiItemCache", result.autoDisabledFeature());
        assertTrue(result.autoDisabledFeatures().contains("guiItemCache"));
        assertEquals(1, result.incidents().size());
        assertEquals("guiItemCache", result.incidents().get(0).feature());
    }

    @Test
    void cleanEndPreventsCrashReporting(@TempDir Path dir) {
        Path file = dir.resolve("safety.json");
        SafetyGuard first = new SafetyGuard(file);
        first.beginSession(List.of("f3Cache"));
        first.endSessionClean();
        SafetyResult result = new SafetyGuard(file).beginSession(List.of("f3Cache"));
        assertFalse(result.previousCrash());
        assertNull(result.autoDisabledFeature());
    }

    @Test
    void repeatedCrashesAccumulateAutoDisabled(@TempDir Path dir) {
        Path file = dir.resolve("safety.json");
        new SafetyGuard(file).beginSession(List.of("a", "b"));
        new SafetyGuard(file).beginSession(List.of("a"));
        SafetyResult result = new SafetyGuard(file).beginSession(List.of("a"));
        assertTrue(result.autoDisabledFeatures().contains("b"));
        assertTrue(result.autoDisabledFeatures().contains("a"));
        assertEquals("a", result.autoDisabledFeature());
    }

    @Test
    void corruptedSentinelIsReported(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("safety.json");
        Files.writeString(file, "not json");
        SafetyResult result = new SafetyGuard(file).beginSession(List.of());
        assertTrue(result.previousCrash());
        assertNull(result.autoDisabledFeature());
        assertEquals(1, result.incidents().size());
        assertNull(result.incidents().get(0).feature());
    }

    @Test
    void safeModeRoundTrips(@TempDir Path dir) {
        Path file = dir.resolve("safety.json");
        SafetyGuard guard = new SafetyGuard(file);
        guard.setSafeMode(true);
        assertTrue(new SafetyGuard(file).beginSession(List.of()).safeMode());
    }

    @Test
    void incidentCapAndClearAutoDisabled(@TempDir Path dir) {
        Path file = dir.resolve("safety.json");
        for (int index = 0; index <= SafetyGuard.MAX_INCIDENTS; index++) {
            new SafetyGuard(file).beginSession(List.of("feature" + index));
        }
        SafetyGuard guard = new SafetyGuard(file);
        SafetyResult result = guard.beginSession(List.of());
        assertTrue(result.incidents().size() <= SafetyGuard.MAX_INCIDENTS);
        assertFalse(result.autoDisabledFeatures().isEmpty());
        guard.clearAutoDisabled();
        assertTrue(new SafetyGuard(file).autoDisabled().isEmpty());
    }
}

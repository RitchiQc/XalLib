package org.xaltar.xallib.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.xaltar.xallib.json.Json;
import org.xaltar.xallib.json.JsonObject;

class XalConfigTest {
    enum Mode {
        AUTO,
        PERFORMANCE,
        QUALITY
    }

    private XalConfig schema(Path file) {
        return new XalConfig(file, 2)
                .defineBoolean("enabled", true, "Enable the feature")
                .defineInt("interval", 250, 50, 2000, "Refresh interval")
                .defineDouble("scale", 1.0, 0.25, 4.0, "Scale factor")
                .defineString("label", "default", "Display label")
                .defineEnum("mode", Mode.AUTO, "Mode")
                .defineProfile("performance", Map.of("interval", 500, "mode", "PERFORMANCE"));
    }

    @Test
    void usesDefaultsWhenFileDoesNotExist(@TempDir Path dir) {
        Path file = dir.resolve("config.json");
        XalConfig config = schema(file);
        assertTrue(config.load().isEmpty());
        assertTrue(config.getBoolean("enabled"));
        assertEquals(250, config.getInt("interval"));
        assertEquals(1.0, config.getDouble("scale"));
        assertEquals("default", config.getString("label"));
        assertEquals(Mode.AUTO, config.getEnum("mode", Mode.class));
        assertFalse(config.loadFailed());
        assertFalse(Files.exists(file));
    }

    @Test
    void savesAndLoadsValues(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("nested").resolve("config.json");
        XalConfig config = schema(file);
        assertTrue(config.set("enabled", false));
        assertTrue(config.set("interval", 750));
        assertTrue(config.set("scale", 2.5));
        assertTrue(config.set("label", "custom"));
        assertTrue(config.set("mode", "QUALITY"));
        config.save();

        XalConfig reloaded = schema(file);
        assertTrue(reloaded.load().isEmpty());
        assertFalse(reloaded.getBoolean("enabled"));
        assertEquals(750, reloaded.getInt("interval"));
        assertEquals(2.5, reloaded.getDouble("scale"));
        assertEquals("custom", reloaded.getString("label"));
        assertEquals(Mode.QUALITY, reloaded.getEnum("mode", Mode.class));
        assertEquals(2, reloaded.schemaVersion());
        JsonObject raw = Json.parseObject(Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(2L, raw.getLong("configVersion", 0));
        assertFalse(Files.exists(dir.resolve("nested").resolve("config.json.tmp")));
    }

    @Test
    void preservesUnknownKeys(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("config.json");
        Files.writeString(file, "{\"configVersion\": 2, \"enabled\": false, \"custom\": {\"keep\": [1, 2]}}");
        XalConfig config = schema(file);
        assertTrue(config.load().isEmpty());
        assertFalse(config.getBoolean("enabled"));
        assertEquals(List.of("custom"), List.copyOf(config.extras().keySet()));
        config.save();
        JsonObject raw = Json.parseObject(Files.readString(file));
        assertEquals(2L, ((Number) raw.getObject("custom").getArray("keep").get(1)).longValue());
    }

    @Test
    void invalidValuesFallBackToDefaults(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("config.json");
        Files.writeString(file, "{\"enabled\": \"yes\", \"interval\": 99999, \"scale\": 9.0, \"mode\": \"UNKNOWN\"}");
        XalConfig config = schema(file);
        List<String> warnings = config.load();
        assertEquals(4, warnings.size());
        assertTrue(config.getBoolean("enabled"));
        assertEquals(250, config.getInt("interval"));
        assertEquals(1.0, config.getDouble("scale"));
        assertEquals(Mode.AUTO, config.getEnum("mode", Mode.class));
        assertFalse(config.loadFailed());
    }

    @Test
    void appliesMigrations(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("config.json");
        Files.writeString(file, "{\"configVersion\": 1, \"oldEnabled\": false}");
        XalConfig config = new XalConfig(file, 2)
                .defineBoolean("enabled", true, "Enable")
                .addMigration(1, root -> {
                    root.put("enabled", root.get("oldEnabled"));
                    root.remove("oldEnabled");
                });
        assertTrue(config.load().isEmpty());
        assertFalse(config.getBoolean("enabled"));
        assertTrue(config.extras().isEmpty());
    }

    @Test
    void warnsAboutNewerSchemaVersions(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("config.json");
        Files.writeString(file, "{\"configVersion\": 9, \"enabled\": false}");
        XalConfig config = schema(file);
        List<String> warnings = config.load();
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("newer"));
        assertFalse(config.getBoolean("enabled"));
    }

    @Test
    void corruptedFileKeepsDefaults(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("config.json");
        Files.writeString(file, "not json at all");
        XalConfig config = schema(file);
        List<String> warnings = config.load();
        assertEquals(1, warnings.size());
        assertTrue(config.loadFailed());
        assertTrue(config.getBoolean("enabled"));
        assertEquals(250, config.getInt("interval"));
    }

    @Test
    void profilesApplyAndReset(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("config.json");
        XalConfig config = schema(file);
        config.save();
        assertTrue(config.applyProfile("performance"));
        assertEquals(500, config.getInt("interval"));
        assertEquals(Mode.PERFORMANCE, config.getEnum("mode", Mode.class));
        assertEquals("performance", config.currentProfile());
        assertEquals(List.of("performance"), config.profileNames());
        assertThrows(IllegalArgumentException.class, () -> config.applyProfile("ghost"));
        config.save();

        XalConfig reloaded = schema(file);
        assertTrue(reloaded.load().isEmpty());
        assertEquals("performance", reloaded.currentProfile());

        assertTrue(reloaded.resetAll() > 0);
        assertEquals(250, reloaded.getInt("interval"));
        assertEquals(Mode.AUTO, reloaded.getEnum("mode", Mode.class));
        assertEquals(null, reloaded.currentProfile());
    }

    @Test
    void unknownProfileInFileIsIgnored(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("config.json");
        Files.writeString(file, "{\"configVersion\": 2, \"profile\": \"ghost\"}");
        XalConfig config = schema(file);
        List<String> warnings = config.load();
        assertEquals(1, warnings.size());
        assertEquals(null, config.currentProfile());
    }

    @Test
    void notifiesListenersOnlyOnEffectiveChanges(@TempDir Path dir) {
        XalConfig config = schema(dir.resolve("config.json"));
        List<ConfigChange> changes = new ArrayList<>();
        config.addListener(changes::add);
        assertTrue(config.set("interval", 1000));
        assertFalse(config.set("interval", 1000));
        assertTrue(config.reset("interval"));
        assertEquals(2, changes.size());
        assertEquals(new ConfigChange("interval", 250L, 1000L), changes.get(0));
        assertEquals(new ConfigChange("interval", 1000L, 250L), changes.get(1));
    }

    @Test
    void validatesSetAndDefinitions(@TempDir Path dir) {
        XalConfig config = schema(dir.resolve("config.json"));
        assertThrows(IllegalArgumentException.class, () -> config.set("interval", 10));
        assertThrows(IllegalArgumentException.class, () -> config.set("enabled", "true"));
        assertThrows(IllegalArgumentException.class, () -> config.set("mode", "BOGUS"));
        assertThrows(IllegalArgumentException.class, () -> config.set("missing", 1));
        assertThrows(IllegalArgumentException.class, () -> config.getInt("enabled"));
        assertThrows(IllegalArgumentException.class, () -> config.getEnum("mode", Thread.State.class));
        assertThrows(IllegalArgumentException.class, () -> config.defineBoolean("configVersion", true, ""));
        assertThrows(IllegalArgumentException.class, () -> config.defineBoolean("enabled", true, ""));
        assertThrows(IllegalArgumentException.class, () -> config.defineInt("bad", 5, 10, 1, ""));
        assertThrows(IllegalArgumentException.class, () -> config.defineProfile("bad", Map.of("missing", 1)));
        assertThrows(IllegalArgumentException.class, () -> config.defineProfile("bad", Map.of("interval", 1)));
        assertEquals("Refresh interval", config.description("interval"));
    }
}

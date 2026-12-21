package org.xaltar.xallib.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.xaltar.xallib.io.AtomicFiles;
import org.xaltar.xallib.json.Json;
import org.xaltar.xallib.json.JsonObject;
import org.xaltar.xallib.json.JsonParseException;

/**
 * Typed configuration backed by a JSON file.
 *
 * <p>Keys are declared with a type, a default value and an optional range. Unknown keys found in the
 * file are preserved on save. Profiles are named sets of values applied on demand. Versioned
 * migrations transform the raw JSON object before values are read.</p>
 */
public final class XalConfig {
    private enum Type {
        BOOLEAN,
        INTEGER,
        DOUBLE,
        STRING,
        ENUM
    }

    private record Spec(
            String key,
            Type type,
            Object defaultValue,
            double min,
            double max,
            Class<?> enumType,
            String description) {
    }

    private static final String KEY_VERSION = "configVersion";
    private static final String KEY_PROFILE = "profile";

    private final Path file;
    private final int schemaVersion;
    private final Map<String, Spec> specs = new LinkedHashMap<>();
    private final Map<String, Object> values = new LinkedHashMap<>();
    private final Map<String, Object> extras = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> profiles = new LinkedHashMap<>();
    private final Map<Integer, Consumer<JsonObject>> migrations = new TreeMap<>();
    private final List<Consumer<ConfigChange>> listeners = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();
    private String currentProfile;
    private boolean loadFailed;

    public XalConfig(Path file, int schemaVersion) {
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("Schema version must be at least 1");
        }
        this.file = file;
        this.schemaVersion = schemaVersion;
    }

    public synchronized XalConfig defineBoolean(String key, boolean defaultValue, String description) {
        return define(new Spec(requireNewKey(key), Type.BOOLEAN, defaultValue, 0, 0, null, text(description)));
    }

    public synchronized XalConfig defineInt(
            String key, int defaultValue, int min, int max, String description) {
        if (min > max) {
            throw new IllegalArgumentException("min must not be greater than max");
        }
        if (defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException("Default value for '" + key + "' is outside [" + min + ", " + max + "]");
        }
        return define(new Spec(requireNewKey(key), Type.INTEGER, (long) defaultValue, min, max, null, text(description)));
    }

    public synchronized XalConfig defineDouble(
            String key, double defaultValue, double min, double max, String description) {
        if (Double.isNaN(min) || Double.isNaN(max) || min > max) {
            throw new IllegalArgumentException("Invalid range [" + min + ", " + max + "]");
        }
        if (!Double.isFinite(defaultValue) || defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException("Default value for '" + key + "' is outside [" + min + ", " + max + "]");
        }
        return define(new Spec(requireNewKey(key), Type.DOUBLE, defaultValue, min, max, null, text(description)));
    }

    public synchronized XalConfig defineString(String key, String defaultValue, String description) {
        Objects.requireNonNull(defaultValue, "defaultValue");
        return define(new Spec(requireNewKey(key), Type.STRING, defaultValue, 0, 0, null, text(description)));
    }

    public synchronized <E extends Enum<E>> XalConfig defineEnum(
            String key, E defaultValue, String description) {
        Objects.requireNonNull(defaultValue, "defaultValue");
        return define(new Spec(requireNewKey(key), Type.ENUM, defaultValue.name(), 0, 0, defaultValue.getDeclaringClass(), text(description)));
    }

    /** Registers a named profile. Values are validated against the declared keys. */
    public synchronized XalConfig defineProfile(String name, Map<String, ?> overrides) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Profile name must not be blank");
        }
        if (profiles.containsKey(name)) {
            throw new IllegalArgumentException("Profile already defined: " + name);
        }
        Objects.requireNonNull(overrides, "overrides");
        Map<String, Object> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, ?> entry : overrides.entrySet()) {
            Spec spec = specs.get(entry.getKey());
            if (spec == null) {
                throw new IllegalArgumentException("Profile '" + name + "' references unknown key: " + entry.getKey());
            }
            Object value = normalize(spec, entry.getValue());
            if (value == null) {
                throw new IllegalArgumentException("Profile '" + name + "' has an invalid value for '" + entry.getKey() + "': " + entry.getValue());
            }
            normalized.put(entry.getKey(), value);
        }
        profiles.put(name, Collections.unmodifiableMap(normalized));
        return this;
    }

    /** Registers a migration applied when a file has {@code fromVersion} and the schema is newer. */
    public synchronized XalConfig addMigration(int fromVersion, Consumer<JsonObject> migration) {
        Objects.requireNonNull(migration, "migration");
        migrations.put(fromVersion, migration);
        return this;
    }

    private XalConfig define(Spec spec) {
        if (specs.containsKey(spec.key())) {
            throw new IllegalArgumentException("Config key already defined: " + spec.key());
        }
        specs.put(spec.key(), spec);
        values.put(spec.key(), spec.defaultValue());
        return this;
    }

    private static String requireNewKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Config key must not be blank");
        }
        if (key.equals(KEY_VERSION) || key.equals(KEY_PROFILE)) {
            throw new IllegalArgumentException("Config key '" + key + "' is reserved");
        }
        return key;
    }

    private static String text(String description) {
        return description == null ? "" : description;
    }

    /**
     * Loads the configuration file, applying defaults, migrations and validation.
     * Returns the list of warnings encountered.
     */
    public synchronized List<String> load() {
        warnings.clear();
        loadFailed = false;
        extras.clear();
        currentProfile = null;
        for (Spec spec : specs.values()) {
            values.put(spec.key(), spec.defaultValue());
        }
        if (file == null || !Files.exists(file)) {
            return List.copyOf(warnings);
        }
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            loadFailed = true;
            warnings.add("Unable to read configuration: " + e.getMessage());
            return List.copyOf(warnings);
        }
        JsonObject root;
        try {
            root = Json.parseObject(text);
        } catch (JsonParseException e) {
            loadFailed = true;
            warnings.add("Invalid configuration JSON: " + e.getMessage());
            return List.copyOf(warnings);
        }
        int storedVersion = root.getInt(KEY_VERSION, schemaVersion);
        if (storedVersion > schemaVersion) {
            warnings.add("Configuration version " + storedVersion + " is newer than supported version " + schemaVersion);
        } else {
            int version = storedVersion;
            while (version < schemaVersion) {
                Consumer<JsonObject> migration = migrations.get(version);
                if (migration == null) {
                    warnings.add("No migration registered from configuration version " + version);
                    break;
                }
                try {
                    migration.accept(root);
                } catch (RuntimeException e) {
                    loadFailed = true;
                    warnings.add("Configuration migration from version " + version + " failed: " + e.getMessage());
                    return List.copyOf(warnings);
                }
                version++;
            }
        }
        for (String key : root.keys()) {
            if (key.equals(KEY_VERSION) || key.equals(KEY_PROFILE)) {
                continue;
            }
            Spec spec = specs.get(key);
            if (spec == null) {
                extras.put(key, root.get(key));
                continue;
            }
            Object normalized = normalize(spec, root.get(key));
            if (normalized == null) {
                warnings.add("Invalid value for '" + key + "', default value used");
            } else {
                values.put(key, normalized);
            }
        }
        String profile = root.getString(KEY_PROFILE, null);
        if (profile != null) {
            if (profiles.containsKey(profile)) {
                currentProfile = profile;
            } else {
                warnings.add("Unknown profile '" + profile + "' ignored");
            }
        }
        return List.copyOf(warnings);
    }

    private static Object normalize(Spec spec, Object raw) {
        if (raw == null) {
            return null;
        }
        switch (spec.type()) {
            case BOOLEAN:
                return raw instanceof Boolean ? raw : null;
            case INTEGER: {
                Long value = integral(raw);
                if (value == null) {
                    return null;
                }
                return value >= (long) spec.min() && value <= (long) spec.max() ? value : null;
            }
            case DOUBLE: {
                if (!(raw instanceof Number number)) {
                    return null;
                }
                double value = number.doubleValue();
                if (!Double.isFinite(value)) {
                    return null;
                }
                return value >= spec.min() && value <= spec.max() ? value : null;
            }
            case STRING:
                return raw instanceof String ? raw : null;
            case ENUM: {
                if (!(raw instanceof String name)) {
                    return null;
                }
                return enumContains(spec, name) ? name : null;
            }
            default:
                return null;
        }
    }

    private static Long integral(Object raw) {
        if (raw instanceof Long
                || raw instanceof Integer
                || raw instanceof Short
                || raw instanceof Byte) {
            return ((Number) raw).longValue();
        }
        if (raw instanceof Double || raw instanceof Float) {
            double value = ((Number) raw).doubleValue();
            if (Double.isFinite(value)
                    && value == Math.rint(value)
                    && Math.abs(value) <= 9.007_199_254_740_992E15) {
                return (long) value;
            }
        }
        return null;
    }

    private static boolean enumContains(Spec spec, String name) {
        Object[] constants = spec.enumType() == null ? new Object[0] : spec.enumType().getEnumConstants();
        if (constants == null) {
            return false;
        }
        for (Object constant : constants) {
            if (((Enum<?>) constant).name().equals(name)) {
                return true;
            }
        }
        return false;
    }

    /** Writes the configuration atomically to its file. */
    public synchronized void save() throws IOException {
        if (file == null) {
            throw new IOException("Configuration has no backing file");
        }
        JsonObject root = new JsonObject();
        root.put(KEY_VERSION, (long) schemaVersion);
        if (currentProfile != null) {
            root.put(KEY_PROFILE, currentProfile);
        }
        for (Spec spec : specs.values()) {
            root.put(spec.key(), values.get(spec.key()));
        }
        for (Map.Entry<String, Object> extra : extras.entrySet()) {
            String key = extra.getKey();
            if (specs.containsKey(key) || key.equals(KEY_VERSION) || key.equals(KEY_PROFILE)) {
                continue;
            }
            root.put(key, extra.getValue());
        }
        AtomicFiles.writeString(file, Json.writePretty(root) + "\n");
    }

    public synchronized boolean getBoolean(String key) {
        return (Boolean) requireValue(key, Type.BOOLEAN);
    }

    public synchronized int getInt(String key) {
        return ((Long) requireValue(key, Type.INTEGER)).intValue();
    }

    public synchronized double getDouble(String key) {
        return (Double) requireValue(key, Type.DOUBLE);
    }

    public synchronized String getString(String key) {
        return (String) requireValue(key, Type.STRING);
    }

    public synchronized <E extends Enum<E>> E getEnum(String key, Class<E> type) {
        Objects.requireNonNull(type, "type");
        Spec spec = specs.get(key);
        if (spec == null) {
            throw new IllegalArgumentException("Unknown config key: " + key);
        }
        if (spec.type() != Type.ENUM || spec.enumType() != type) {
            throw new IllegalArgumentException("Config key '" + key + "' is not an enum of type " + type.getName());
        }
        return Enum.valueOf(type, (String) values.get(key));
    }

    /** Sets a value after validation. Returns {@code true} when the effective value changed. */
    public synchronized boolean set(String key, Object rawValue) {
        Spec spec = specs.get(key);
        if (spec == null) {
            throw new IllegalArgumentException("Unknown config key: " + key);
        }
        Object normalized = normalize(spec, rawValue);
        if (normalized == null) {
            throw new IllegalArgumentException("Invalid value for '" + key + "': " + rawValue);
        }
        Object previous = values.put(key, normalized);
        if (!Objects.equals(previous, normalized)) {
            notifyChange(key, previous, normalized);
            return true;
        }
        return false;
    }

    public synchronized boolean reset(String key) {
        Spec spec = specs.get(key);
        if (spec == null) {
            throw new IllegalArgumentException("Unknown config key: " + key);
        }
        Object previous = values.put(key, spec.defaultValue());
        if (!Objects.equals(previous, spec.defaultValue())) {
            notifyChange(key, previous, spec.defaultValue());
            return true;
        }
        return false;
    }

    /** Restores every key to its default value. Returns the number of values that changed. */
    public synchronized int resetAll() {
        int changed = 0;
        for (Spec spec : specs.values()) {
            Object previous = values.put(spec.key(), spec.defaultValue());
            if (!Objects.equals(previous, spec.defaultValue())) {
                notifyChange(spec.key(), previous, spec.defaultValue());
                changed++;
            }
        }
        currentProfile = null;
        return changed;
    }

    /** Applies a registered profile. Returns {@code true} when at least one value changed. */
    public synchronized boolean applyProfile(String name) {
        Map<String, Object> profile = profiles.get(name);
        if (profile == null) {
            throw new IllegalArgumentException("Unknown profile: " + name);
        }
        boolean changed = false;
        for (Map.Entry<String, Object> entry : profile.entrySet()) {
            Object previous = values.put(entry.getKey(), entry.getValue());
            if (!Objects.equals(previous, entry.getValue())) {
                notifyChange(entry.getKey(), previous, entry.getValue());
                changed = true;
            }
        }
        currentProfile = name;
        return changed;
    }

    public synchronized void addListener(Consumer<ConfigChange> listener) {
        Objects.requireNonNull(listener, "listener");
        listeners.add(listener);
    }

    public synchronized String currentProfile() {
        return currentProfile;
    }

    public synchronized List<String> profileNames() {
        return List.copyOf(profiles.keySet());
    }

    public synchronized List<String> keys() {
        return List.copyOf(specs.keySet());
    }

    public synchronized String description(String key) {
        Spec spec = specs.get(key);
        if (spec == null) {
            throw new IllegalArgumentException("Unknown config key: " + key);
        }
        return spec.description();
    }

    public synchronized Map<String, Object> extras() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(extras));
    }

    public synchronized List<String> warnings() {
        return List.copyOf(warnings);
    }

    public synchronized boolean loadFailed() {
        return loadFailed;
    }

    public Path file() {
        return file;
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    private Object requireValue(String key, Type expected) {
        Spec spec = specs.get(key);
        if (spec == null) {
            throw new IllegalArgumentException("Unknown config key: " + key);
        }
        if (spec.type() != expected) {
            throw new IllegalArgumentException("Config key '" + key + "' is not a " + expected.name().toLowerCase(Locale.ROOT) + " value");
        }
        return values.get(key);
    }

    private void notifyChange(String key, Object previous, Object value) {
        if (listeners.isEmpty()) {
            return;
        }
        ConfigChange change = new ConfigChange(key, previous, value);
        for (Consumer<ConfigChange> listener : List.copyOf(listeners)) {
            listener.accept(change);
        }
    }
}

package org.xaltar.xallib.safety;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.xaltar.xallib.io.AtomicFiles;
import org.xaltar.xallib.json.Json;
import org.xaltar.xallib.json.JsonArray;
import org.xaltar.xallib.json.JsonObject;

/**
 * Crash sentinel for feature safety.
 *
 * <p>When a session starts, {@link #beginSession(List)} records the armed features in a JSON file.
 * If the previous session never called {@link #endSessionClean()}, the sentinel treats it as a
 * crash and auto-disables the last armed feature so the next boot can recover.</p>
 */
public final class SafetyGuard {
    public static final int MAX_INCIDENTS = 20;
    private static final int VERSION = 1;

    private record SentinelState(
            boolean sessionActive,
            List<String> armed,
            List<SafetyIncident> incidents,
            List<String> autoDisabled,
            boolean safeMode,
            boolean corrupted) {
    }

    private final Path file;
    private boolean sessionActive;
    private List<String> armed = new ArrayList<>();
    private List<SafetyIncident> incidents = new ArrayList<>();
    private List<String> autoDisabled = new ArrayList<>();
    private boolean safeMode;
    private boolean loaded;
    private String lastError;

    public SafetyGuard(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    /**
     * Starts a new session. Detects an unclean previous shutdown, persists the newly armed features
     * and returns what happened.
     */
    public synchronized SafetyResult beginSession(List<String> armedFeatures) {
        Objects.requireNonNull(armedFeatures, "armedFeatures");
        SentinelState state = readState();
        incidents = new ArrayList<>(state.incidents());
        autoDisabled = new ArrayList<>(state.autoDisabled());
        safeMode = state.safeMode();
        boolean previousCrash = state.corrupted() || state.sessionActive();
        String culprit = null;
        if (state.corrupted()) {
            incidents.add(new SafetyIncident(System.currentTimeMillis(), null, "Sentinel file unreadable"));
        }
        if (state.sessionActive()) {
            if (!state.armed().isEmpty()) {
                culprit = state.armed().get(state.armed().size() - 1);
                if (!autoDisabled.contains(culprit)) {
                    autoDisabled.add(culprit);
                }
                incidents.add(new SafetyIncident(System.currentTimeMillis(), culprit, "Previous session ended unexpectedly"));
            } else {
                incidents.add(new SafetyIncident(System.currentTimeMillis(), null, "Previous session ended unexpectedly"));
            }
        }
        trimIncidents();
        armed = new ArrayList<>(armedFeatures);
        sessionActive = true;
        loaded = true;
        persist();
        return new SafetyResult(
                previousCrash,
                culprit,
                List.copyOf(incidents),
                List.copyOf(autoDisabled),
                safeMode);
    }

    /** Marks the current session as cleanly ended. */
    public synchronized void endSessionClean() {
        ensureLoaded();
        sessionActive = false;
        armed = new ArrayList<>();
        persist();
    }

    public synchronized void setSafeMode(boolean enabled) {
        ensureLoaded();
        safeMode = enabled;
        persist();
    }

    public synchronized boolean safeMode() {
        ensureLoaded();
        return safeMode;
    }

    public synchronized List<String> autoDisabled() {
        ensureLoaded();
        return List.copyOf(autoDisabled);
    }

    public synchronized List<SafetyIncident> incidents() {
        ensureLoaded();
        return List.copyOf(incidents);
    }

    public synchronized void clearAutoDisabled() {
        ensureLoaded();
        autoDisabled = new ArrayList<>();
        persist();
    }

    public Path file() {
        return file;
    }

    /** Last persistence error, or {@code null}. Persistence is best effort and never throws. */
    public synchronized String lastError() {
        return lastError;
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        SentinelState state = readState();
        sessionActive = state.sessionActive();
        incidents = new ArrayList<>(state.incidents());
        autoDisabled = new ArrayList<>(state.autoDisabled());
        safeMode = state.safeMode();
        loaded = true;
    }

    private void trimIncidents() {
        while (incidents.size() > MAX_INCIDENTS) {
            incidents.remove(0);
        }
    }

    private void persist() {
        JsonObject root = new JsonObject();
        root.put("version", (long) VERSION);
        root.put("sessionActive", sessionActive);
        JsonArray armedArray = new JsonArray();
        for (String key : armed) {
            armedArray.add(key);
        }
        root.put("armed", armedArray);
        JsonArray incidentArray = new JsonArray();
        for (SafetyIncident incident : incidents) {
            JsonObject entry = new JsonObject();
            entry.put("time", incident.timestampMillis());
            if (incident.feature() != null) {
                entry.put("feature", incident.feature());
            }
            entry.put("reason", incident.reason());
            incidentArray.add(entry);
        }
        root.put("incidents", incidentArray);
        JsonArray disabledArray = new JsonArray();
        for (String key : autoDisabled) {
            disabledArray.add(key);
        }
        root.put("autoDisabled", disabledArray);
        root.put("safeMode", safeMode);
        try {
            AtomicFiles.writeString(file, Json.writePretty(root) + "\n");
            lastError = null;
        } catch (IOException e) {
            lastError = e.getMessage();
        }
    }

    private SentinelState readState() {
        if (!Files.exists(file)) {
            return new SentinelState(false, List.of(), List.of(), List.of(), false, false);
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = Json.parseObject(text);
            List<String> armed = new ArrayList<>();
            JsonArray armedArray = root.getArray("armed");
            if (armedArray != null) {
                for (Object value : armedArray.asList()) {
                    if (value instanceof String string && !string.isBlank()) {
                        armed.add(string);
                    }
                }
            }
            List<SafetyIncident> incidents = new ArrayList<>();
            JsonArray incidentArray = root.getArray("incidents");
            if (incidentArray != null) {
                for (Object value : incidentArray.asList()) {
                    if (value instanceof JsonObject entry) {
                        long time = entry.getLong("time", System.currentTimeMillis());
                        String feature = entry.getString("feature", null);
                        String reason = entry.getString("reason", "");
                        incidents.add(new SafetyIncident(time, feature, reason));
                    }
                }
            }
            List<String> autoDisabled = new ArrayList<>();
            JsonArray disabledArray = root.getArray("autoDisabled");
            if (disabledArray != null) {
                for (Object value : disabledArray.asList()) {
                    if (value instanceof String string
                            && !string.isBlank()
                            && !autoDisabled.contains(string)) {
                        autoDisabled.add(string);
                    }
                }
            }
            boolean safeMode = root.getBoolean("safeMode", false);
            return new SentinelState(
                    root.getBoolean("sessionActive", false),
                    List.copyOf(armed),
                    List.copyOf(incidents),
                    List.copyOf(autoDisabled),
                    safeMode,
                    false);
        } catch (IOException | RuntimeException e) {
            return new SentinelState(false, List.of(), List.of(), List.of(), false, true);
        }
    }
}

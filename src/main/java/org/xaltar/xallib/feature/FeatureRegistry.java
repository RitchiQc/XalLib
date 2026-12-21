package org.xaltar.xallib.feature;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Registry that enables features in dependency order, isolates failures and disables dependents
 * before their dependencies.
 */
public final class FeatureRegistry {
    private final Map<String, Feature> features = new LinkedHashMap<>();
    private final Map<String, FeatureState> states = new LinkedHashMap<>();
    private final Map<String, String> errors = new LinkedHashMap<>();
    private final List<Consumer<FeatureChange>> listeners = new ArrayList<>();

    /** Registers a feature. Keys must be unique. */
    public synchronized void register(Feature feature) {
        Objects.requireNonNull(feature, "feature");
        String key = feature.key();
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Feature key must not be blank");
        }
        if (features.containsKey(key)) {
            throw new IllegalArgumentException("Feature already registered: " + key);
        }
        if (feature.dependencies().contains(key)) {
            throw new IllegalArgumentException("Feature '" + key + "' cannot depend on itself");
        }
        features.put(key, feature);
        states.put(key, FeatureState.REGISTERED);
    }

    public synchronized FeatureState state(String key) {
        FeatureState state = states.get(key);
        if (state == null) {
            throw new IllegalArgumentException("Unknown feature: " + key);
        }
        return state;
    }

    public synchronized boolean isEnabled(String key) {
        return states.get(key) == FeatureState.ENABLED;
    }

    public synchronized List<String> keys() {
        return List.copyOf(features.keySet());
    }

    public synchronized Set<String> enabledKeys() {
        Set<String> enabled = new LinkedHashSet<>();
        for (Map.Entry<String, FeatureState> entry : states.entrySet()) {
            if (entry.getValue() == FeatureState.ENABLED) {
                enabled.add(entry.getKey());
            }
        }
        return Set.copyOf(enabled);
    }

    public synchronized Map<String, String> failures() {
        return Map.copyOf(errors);
    }

    public synchronized void addListener(Consumer<FeatureChange> listener) {
        Objects.requireNonNull(listener, "listener");
        listeners.add(listener);
    }

    /**
     * Starts the registry, enabling the requested features in dependency order.
     * Dependencies are not enabled implicitly. Returns the list of warnings.
     */
    public synchronized List<String> start(Collection<String> requestedKeys) {
        Objects.requireNonNull(requestedKeys, "requestedKeys");
        List<String> warnings = new ArrayList<>();
        Set<String> requested = new LinkedHashSet<>(requestedKeys);
        for (String key : requested) {
            if (!features.containsKey(key)) {
                warnings.add("Unknown feature: " + key);
            }
        }
        List<String> order = topologicalOrder(warnings);
        for (String key : order) {
            if (!requested.contains(key)) {
                FeatureState current = states.get(key);
                if (current == FeatureState.REGISTERED) {
                    transition(key, current, FeatureState.DISABLED, null);
                }
                continue;
            }
            if (states.get(key) == FeatureState.ENABLED || states.get(key) == FeatureState.FAILED) {
                continue;
            }
            List<String> missing = missingDependencies(key);
            if (!missing.isEmpty()) {
                warnings.add("Skipped '" + key + "': missing dependencies " + missing);
                FeatureState current = states.get(key);
                if (current == FeatureState.REGISTERED) {
                    transition(key, current, FeatureState.DISABLED, null);
                }
                continue;
            }
            enableInternal(key);
        }
        return List.copyOf(warnings);
    }

    /** Attempts to enable a single feature. Dependencies must already be enabled. */
    public synchronized boolean enable(String key) {
        if (!features.containsKey(key)) {
            throw new IllegalArgumentException("Unknown feature: " + key);
        }
        if (states.get(key) == FeatureState.ENABLED) {
            return true;
        }
        if (!missingDependencies(key).isEmpty()) {
            return false;
        }
        return enableInternal(key);
    }

    /** Disables a feature and all enabled features that depend on it. */
    public synchronized boolean disable(String key) {
        if (!features.containsKey(key)) {
            throw new IllegalArgumentException("Unknown feature: " + key);
        }
        boolean changed = false;
        Set<String> dependents = new LinkedHashSet<>(enabledDependents(key));
        List<String> order = topologicalOrder(new ArrayList<>());
        for (int index = order.size() - 1; index >= 0; index--) {
            String candidate = order.get(index);
            if (dependents.contains(candidate)
                    && states.get(candidate) == FeatureState.ENABLED
                    && disableInternal(candidate)) {
                changed = true;
            }
        }
        if (states.get(key) == FeatureState.ENABLED && disableInternal(key)) {
            changed = true;
        }
        return changed;
    }

    /** Disables every enabled feature in reverse dependency order. */
    public synchronized void stopAll() {
        List<String> warnings = new ArrayList<>();
        List<String> order = topologicalOrder(warnings);
        for (int index = order.size() - 1; index >= 0; index--) {
            String key = order.get(index);
            if (states.get(key) == FeatureState.ENABLED) {
                disableInternal(key);
            }
        }
    }

    private boolean enableInternal(String key) {
        Feature feature = features.get(key);
        FeatureState previous = states.get(key);
        try {
            feature.enable();
            errors.remove(key);
            transition(key, previous, FeatureState.ENABLED, null);
            return true;
        } catch (Exception e) {
            String message = describeException(e);
            errors.put(key, message);
            transition(key, previous, FeatureState.FAILED, message);
            return false;
        }
    }

    private boolean disableInternal(String key) {
        Feature feature = features.get(key);
        FeatureState previous = states.get(key);
        try {
            feature.disable();
            transition(key, previous, FeatureState.DISABLED, null);
            return true;
        } catch (Exception e) {
            String message = describeException(e);
            errors.put(key, message);
            transition(key, previous, FeatureState.FAILED, message);
            return false;
        }
    }

    private List<String> topologicalOrder(List<String> warnings) {
        List<String> order = new ArrayList<>();
        Map<String, Integer> marks = new HashMap<>();
        Deque<String> stack = new ArrayDeque<>();
        for (String key : features.keySet()) {
            visit(key, marks, order, stack, warnings);
        }
        return order;
    }

    private void visit(
            String key,
            Map<String, Integer> marks,
            List<String> order,
            Deque<String> stack,
            List<String> warnings) {
        Integer mark = marks.get(key);
        if (mark != null && mark == 2) {
            return;
        }
        if (mark != null && mark == 1) {
            List<String> cycle = new ArrayList<>();
            boolean started = false;
            for (Iterator<String> iterator = stack.descendingIterator(); iterator.hasNext(); ) {
                String current = iterator.next();
                if (current.equals(key)) {
                    started = true;
                }
                if (started) {
                    cycle.add(current);
                }
            }
            cycle.add(key);
            throw new IllegalStateException("Feature dependency cycle: " + String.join(" -> ", cycle));
        }
        marks.put(key, 1);
        stack.push(key);
        for (String dependency : features.get(key).dependencies()) {
            if (!features.containsKey(dependency)) {
                warnings.add("Feature '" + key + "' depends on unknown feature '" + dependency + "'");
                continue;
            }
            visit(dependency, marks, order, stack, warnings);
        }
        stack.pop();
        marks.put(key, 2);
        order.add(key);
    }

    private List<String> missingDependencies(String key) {
        List<String> missing = new ArrayList<>();
        for (String dependency : features.get(key).dependencies()) {
            if (states.get(dependency) != FeatureState.ENABLED) {
                missing.add(dependency);
            }
        }
        return missing;
    }

    private List<String> enabledDependents(String key) {
        Set<String> dependents = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(key);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (Feature feature : features.values()) {
                if (feature.dependencies().contains(current) && dependents.add(feature.key())) {
                    queue.add(feature.key());
                }
            }
        }
        dependents.remove(key);
        return List.copyOf(dependents);
    }

    private void transition(String key, FeatureState previous, FeatureState next, String error) {
        if (previous == next) {
            return;
        }
        states.put(key, next);
        if (listeners.isEmpty()) {
            return;
        }
        FeatureChange change = new FeatureChange(key, previous, next, error);
        for (Consumer<FeatureChange> listener : List.copyOf(listeners)) {
            listener.accept(change);
        }
    }

    private static String describeException(Exception error) {
        String message = error.getMessage();
        return message == null || message.isBlank()
                ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + message;
    }
}

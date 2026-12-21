package org.xaltar.xallib.json;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Insertion-ordered JSON object. */
public final class JsonObject {
    private final Map<String, Object> values;

    public JsonObject() {
        this.values = new LinkedHashMap<>();
    }

    /** Creates an object from alternating key/value arguments. */
    public static JsonObject of(Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("Expected key/value pairs");
        }
        JsonObject object = new JsonObject();
        for (int index = 0; index < keyValues.length; index += 2) {
            if (!(keyValues[index] instanceof String key)) {
                throw new IllegalArgumentException("Key at position " + index + " must be a string");
            }
            object.put(key, keyValues[index + 1]);
        }
        return object;
    }

    public JsonObject put(String key, Object value) {
        if (key == null) {
            throw new IllegalArgumentException("JSON object key must not be null");
        }
        values.put(key, value);
        return this;
    }

    public Object get(String key) {
        return values.get(key);
    }

    public boolean containsKey(String key) {
        return values.containsKey(key);
    }

    public Object remove(String key) {
        return values.remove(key);
    }

    public Set<String> keys() {
        return Collections.unmodifiableSet(values.keySet());
    }

    public Map<String, Object> asMap() {
        return Collections.unmodifiableMap(values);
    }

    public int size() {
        return values.size();
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public JsonObject getObject(String key) {
        return values.get(key) instanceof JsonObject object ? object : null;
    }

    public JsonArray getArray(String key) {
        return values.get(key) instanceof JsonArray array ? array : null;
    }

    public String getString(String key, String fallback) {
        return values.get(key) instanceof String string ? string : fallback;
    }

    public boolean getBoolean(String key, boolean fallback) {
        return values.get(key) instanceof Boolean bool ? bool : fallback;
    }

    public long getLong(String key, long fallback) {
        Object value = values.get(key);
        if (value instanceof Long
                || value instanceof Integer
                || value instanceof Short
                || value instanceof Byte) {
            return ((Number) value).longValue();
        }
        if (value instanceof Double || value instanceof Float) {
            double number = ((Number) value).doubleValue();
            if (Double.isFinite(number)
                    && number == Math.rint(number)
                    && Math.abs(number) <= 9.007_199_254_740_992E15) {
                return (long) number;
            }
        }
        return fallback;
    }

    public int getInt(String key, int fallback) {
        long value = getLong(key, Long.MIN_VALUE);
        if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
            return (int) value;
        }
        return fallback;
    }

    public double getDouble(String key, double fallback) {
        return values.get(key) instanceof Number number ? number.doubleValue() : fallback;
    }

    @Override
    public String toString() {
        return Json.write(this);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof JsonObject object && values.equals(object.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }
}

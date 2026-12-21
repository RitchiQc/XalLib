package org.xaltar.xallib.json;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** JSON array. */
public final class JsonArray {
    private final List<Object> values = new ArrayList<>();

    public JsonArray() {
    }

    public static JsonArray of(Object... values) {
        JsonArray array = new JsonArray();
        array.values.addAll(Arrays.asList(values));
        return array;
    }

    public JsonArray add(Object value) {
        values.add(value);
        return this;
    }

    public Object get(int index) {
        return values.get(index);
    }

    public String getString(int index, String fallback) {
        return values.get(index) instanceof String string ? string : fallback;
    }

    public int size() {
        return values.size();
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public List<Object> asList() {
        return Collections.unmodifiableList(values);
    }

    @Override
    public String toString() {
        return Json.write(this);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof JsonArray array && values.equals(array.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }
}

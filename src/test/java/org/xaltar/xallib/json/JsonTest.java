package org.xaltar.xallib.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {
    @Test
    void parsesObjectsArraysAndPrimitives() {
        JsonObject object = Json.parseObject("""
                {
                  "name": "XalLib",
                  "enabled": true,
                  "count": 42,
                  "ratio": 1.5,
                  "nothing": null,
                  "list": [1, "two", false, {"nested": [2.5]}]
                }
                """);
        assertEquals("XalLib", object.getString("name", ""));
        assertTrue(object.getBoolean("enabled", false));
        assertEquals(42L, object.getLong("count", 0));
        assertEquals(1.5, object.getDouble("ratio", 0.0));
        assertTrue(object.containsKey("nothing"));
        assertNull(object.get("nothing"));
        JsonArray list = object.getArray("list");
        assertNotNull(list);
        assertEquals(4, list.size());
        assertEquals(1L, list.get(0));
        assertEquals("two", list.get(1));
        assertEquals(Boolean.FALSE, list.get(2));
        JsonObject nested = (JsonObject) list.get(3);
        Object nestedValue = ((JsonArray) nested.get("nested")).get(0);
        assertEquals(2.5, ((Number) nestedValue).doubleValue());
    }

    @Test
    void roundTripsSpecialCharactersAndUnicode() {
        JsonObject object = new JsonObject();
        object.put("text", "quote \" slash \\ newline \n tab \t unicode \u00e9 \u2603");
        object.put("control", "\u0001");
        String encoded = Json.write(object);
        JsonObject decoded = Json.parseObject(encoded);
        assertEquals(object.getString("text", ""), decoded.getString("text", ""));
        assertEquals(object.getString("control", ""), decoded.getString("control", ""));
        assertEquals("\u00e9", Json.parse("\"\\u00e9\""));
    }

    @Test
    void writesCompactAndPrettyJson() {
        JsonObject object =
                JsonObject.of("a", 1L, "b", JsonArray.of("x", true), "c", JsonObject.of());
        assertEquals("{\"a\":1,\"b\":[\"x\",true],\"c\":{}}", Json.write(object));
        String pretty = Json.writePretty(object);
        assertTrue(pretty.contains("\n  \"a\": 1,"));
        assertTrue(pretty.contains("\n  \"b\": ["));
        assertEquals(object, Json.parseObject(pretty));
    }

    @Test
    void preservesDoubleTypingOnRoundTrip() {
        JsonObject object = new JsonObject().put("value", 1.0);
        Object parsed = Json.parseObject(Json.write(object)).get("value");
        assertInstanceOf(Double.class, parsed);
        assertEquals(1.0, parsed);
        Object integer = Json.parseObject("{\"value\": 1}").get("value");
        assertInstanceOf(Long.class, integer);
    }

    @Test
    void parsesExponentsAndNegativeNumbers() {
        assertEquals(-12L, Json.parse("-12"));
        assertEquals(1500.0, Json.parse("1.5e3"));
        assertEquals(-0.5, Json.parse("-0.5"));
    }

    @Test
    void rejectsInvalidDocuments() {
        assertThrows(JsonParseException.class, () -> Json.parse(""));
        assertThrows(JsonParseException.class, () -> Json.parse("{\"a\": }"));
        assertThrows(JsonParseException.class, () -> Json.parse("{\"a\": 1} trailing"));
        assertThrows(JsonParseException.class, () -> Json.parse("{a: 1}"));
        assertThrows(JsonParseException.class, () -> Json.parse("\"unterminated"));
        assertThrows(JsonParseException.class, () -> Json.parse("[\"bad Escape\\q\"]"));
        assertThrows(JsonParseException.class, () -> Json.parse("{\"a\": 01x}"));
        assertThrows(JsonParseException.class, () -> Json.parseObject("[1,2]"));
        assertThrows(JsonParseException.class, () -> Json.parseArray("{}"));
        assertThrows(JsonParseException.class, () -> Json.parse("nul"));
        assertThrows(JsonParseException.class, () -> Json.parse("-"));
        assertThrows(JsonParseException.class, () -> Json.parse("1e999"));
    }

    @Test
    void rejectsExcessiveNesting() {
        String deep = "[".repeat(Json.MAX_DEPTH + 5) + "]".repeat(Json.MAX_DEPTH + 5);
        assertThrows(JsonParseException.class, () -> Json.parse(deep));
    }

    @Test
    void allowsDeepButValidNesting() {
        String nested = "[".repeat(Json.MAX_DEPTH) + "]".repeat(Json.MAX_DEPTH);
        assertNotNull(Json.parse(nested));
    }

    @Test
    void writesMapsAndCollections() {
        assertEquals("{\"k\":[1,2]}", Json.write(Map.of("k", List.of(1, 2))));
    }

    @Test
    void rejectsNonFiniteNumbersAndUnsupportedValues() {
        assertThrows(IllegalArgumentException.class, () -> Json.write(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> Json.write(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> Json.write(new Object()));
        assertThrows(JsonParseException.class, () -> Json.parse(null));
    }

    @Test
    void objectHelpersReturnFallbacksForWrongTypes() {
        JsonObject object = new JsonObject().put("number", 5L).put("text", "hello");
        assertEquals("fallback", object.getString("number", "fallback"));
        assertFalse(object.getBoolean("text", false));
        assertEquals(7L, object.getLong("text", 7L));
        assertEquals(7, object.getInt("missing", 7));
        assertEquals(2.5, object.getDouble("missing", 2.5));
        assertNull(object.getObject("missing"));
        assertNull(object.getArray("missing"));
        assertEquals(5, object.getInt("number", 0));
        assertEquals(List.of("number", "text"), List.copyOf(object.keys()));
    }
}

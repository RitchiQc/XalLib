package org.xaltar.xallib.json;

import java.math.BigInteger;
import java.util.Collection;
import java.util.Map;

/**
 * Minimal, dependency-free JSON parser and writer.
 *
 * <p>Parsed values are {@link JsonObject}, {@link JsonArray}, {@link String}, {@link Boolean},
 * {@link Long}, {@link Double} or {@code null}. Numbers without a fraction or exponent are parsed as
 * {@link Long} when they fit, otherwise as {@link Double}.</p>
 */
public final class Json {
    /** Maximum nesting depth accepted by the parser. */
    public static final int MAX_DEPTH = 512;

    private Json() {
    }

    /** Parses a complete JSON document. */
    public static Object parse(String text) {
        if (text == null) {
            throw new JsonParseException("JSON text must not be null");
        }
        return new Parser(text).parseDocument();
    }

    /** Parses a JSON document whose root must be an object. */
    public static JsonObject parseObject(String text) {
        Object value = parse(text);
        if (value instanceof JsonObject object) {
            return object;
        }
        throw new JsonParseException("Expected a JSON object at the document root");
    }

    /** Parses a JSON document whose root must be an array. */
    public static JsonArray parseArray(String text) {
        Object value = parse(text);
        if (value instanceof JsonArray array) {
            return array;
        }
        throw new JsonParseException("Expected a JSON array at the document root");
    }

    /** Writes a compact JSON string (no whitespace). */
    public static String write(Object value) {
        StringBuilder builder = new StringBuilder(256);
        writeValue(value, builder, -1, 0);
        return builder.toString();
    }

    /** Writes an indented JSON string using two spaces per level. */
    public static String writePretty(Object value) {
        StringBuilder builder = new StringBuilder(512);
        writeValue(value, builder, 2, 0);
        return builder.toString();
    }

    private static void writeValue(Object value, StringBuilder out, int indentStep, int depth) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof String string) {
            writeString(string, out);
        } else if (value instanceof Character character) {
            writeString(character.toString(), out);
        } else if (value instanceof Boolean bool) {
            out.append(bool ? "true" : "false");
        } else if (value instanceof JsonObject object) {
            writeMap(object.asMap(), out, indentStep, depth);
        } else if (value instanceof JsonArray array) {
            writeCollection(array.asList(), out, indentStep, depth);
        } else if (value instanceof Map<?, ?> map) {
            writeMap(map, out, indentStep, depth);
        } else if (value instanceof Collection<?> collection) {
            writeCollection(collection, out, indentStep, depth);
        } else if (value instanceof Number number) {
            writeNumber(number, out);
        } else {
            throw new IllegalArgumentException(
                    "Unsupported JSON value type: " + value.getClass().getName());
        }
    }

    private static void writeMap(Map<?, ?> map, StringBuilder out, int indentStep, int depth) {
        if (map.isEmpty()) {
            out.append("{}");
            return;
        }
        out.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw new IllegalArgumentException("JSON object keys must be strings");
            }
            if (!first) {
                out.append(',');
            }
            first = false;
            newline(out, indentStep, depth + 1);
            writeString(key, out);
            out.append(':');
            if (indentStep >= 0) {
                out.append(' ');
            }
            writeValue(entry.getValue(), out, indentStep, depth + 1);
        }
        newline(out, indentStep, depth);
        out.append('}');
    }

    private static void writeCollection(
            Collection<?> values, StringBuilder out, int indentStep, int depth) {
        if (values.isEmpty()) {
            out.append("[]");
            return;
        }
        out.append('[');
        boolean first = true;
        for (Object value : values) {
            if (!first) {
                out.append(',');
            }
            first = false;
            newline(out, indentStep, depth + 1);
            writeValue(value, out, indentStep, depth + 1);
        }
        newline(out, indentStep, depth);
        out.append(']');
    }

    private static void newline(StringBuilder out, int indentStep, int depth) {
        if (indentStep < 0) {
            return;
        }
        out.append('\n');
        out.append(" ".repeat(indentStep * depth));
    }

    private static void writeNumber(Number number, StringBuilder out) {
        if (number instanceof Byte
                || number instanceof Short
                || number instanceof Integer
                || number instanceof Long) {
            out.append(number.longValue());
            return;
        }
        if (number instanceof BigInteger big) {
            out.append(big.toString());
            return;
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("JSON cannot represent non-finite numbers");
        }
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            out.append((long) value).append(".0");
        } else {
            out.append(value);
        }
    }

    private static void writeString(String value, StringBuilder out) {
        out.append('"');
        for (int index = 0; index < value.length(); index++) {
            char c = value.charAt(index);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append("\\u");
                        String hex = Integer.toHexString(c);
                        for (int pad = hex.length(); pad < 4; pad++) {
                            out.append('0');
                        }
                        out.append(hex);
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    private static final class Parser {
        private final String text;
        private int index;
        private int depth;

        private Parser(String text) {
            this.text = text;
        }

        private Object parseDocument() {
            skipWhitespace();
            if (index >= text.length()) {
                throw error("Empty JSON document");
            }
            Object value = parseValue();
            skipWhitespace();
            if (index < text.length()) {
                throw error("Unexpected trailing characters");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (index >= text.length()) {
                throw error("Unexpected end of input");
            }
            char c = text.charAt(index);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> {
                    expectLiteral("true");
                    yield Boolean.TRUE;
                }
                case 'f' -> {
                    expectLiteral("false");
                    yield Boolean.FALSE;
                }
                case 'n' -> {
                    expectLiteral("null");
                    yield null;
                }
                default -> {
                    if (c == '-' || isDigit(c)) {
                        yield parseNumber();
                    }
                    throw error("Unexpected character '" + c + "'");
                }
            };
        }

        private JsonObject parseObject() {
            enter();
            index++;
            JsonObject object = new JsonObject();
            skipWhitespace();
            if (peek('}')) {
                index++;
                leave();
                return object;
            }
            while (true) {
                skipWhitespace();
                if (!peek('"')) {
                    throw error("Expected a string key");
                }
                String key = parseString();
                skipWhitespace();
                if (!peek(':')) {
                    throw error("Expected ':' after object key");
                }
                index++;
                Object value = parseValue();
                object.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    continue;
                }
                if (peek('}')) {
                    index++;
                    leave();
                    return object;
                }
                throw error("Expected ',' or '}' in object");
            }
        }

        private JsonArray parseArray() {
            enter();
            index++;
            JsonArray array = new JsonArray();
            skipWhitespace();
            if (peek(']')) {
                index++;
                leave();
                return array;
            }
            while (true) {
                array.add(parseValue());
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    continue;
                }
                if (peek(']')) {
                    index++;
                    leave();
                    return array;
                }
                throw error("Expected ',' or ']' in array");
            }
        }

        private String parseString() {
            index++;
            StringBuilder builder = new StringBuilder();
            while (index < text.length()) {
                char c = text.charAt(index++);
                if (c == '"') {
                    return builder.toString();
                }
                if (c == '\\') {
                    if (index >= text.length()) {
                        throw error("Unterminated escape sequence");
                    }
                    char escape = text.charAt(index++);
                    switch (escape) {
                        case '"' -> builder.append('"');
                        case '\\' -> builder.append('\\');
                        case '/' -> builder.append('/');
                        case 'b' -> builder.append('\b');
                        case 'f' -> builder.append('\f');
                        case 'n' -> builder.append('\n');
                        case 'r' -> builder.append('\r');
                        case 't' -> builder.append('\t');
                        case 'u' -> builder.append(parseUnicodeEscape());
                        default -> throw error("Invalid escape sequence '\\" + escape + "'");
                    }
                } else if (c < 0x20) {
                    throw error("Unescaped control character in string");
                } else {
                    builder.append(c);
                }
            }
            throw error("Unterminated string");
        }

        private char parseUnicodeEscape() {
            if (index + 4 > text.length()) {
                throw error("Incomplete unicode escape");
            }
            String hex = text.substring(index, index + 4);
            try {
                char value = (char) Integer.parseInt(hex, 16);
                index += 4;
                return value;
            } catch (NumberFormatException e) {
                throw error("Invalid unicode escape '\\u" + hex + "'");
            }
        }

        private Object parseNumber() {
            int start = index;
            if (peek('-')) {
                index++;
            }
            int digitsStart = index;
            while (index < text.length() && isDigit(text.charAt(index))) {
                index++;
            }
            if (index == digitsStart) {
                throw error("Invalid number");
            }
            boolean floating = false;
            if (peek('.')) {
                floating = true;
                index++;
                int fractionStart = index;
                while (index < text.length() && isDigit(text.charAt(index))) {
                    index++;
                }
                if (index == fractionStart) {
                    throw error("Expected digits after decimal point");
                }
            }
            if (peek('e') || peek('E')) {
                floating = true;
                index++;
                if (peek('+') || peek('-')) {
                    index++;
                }
                int exponentStart = index;
                while (index < text.length() && isDigit(text.charAt(index))) {
                    index++;
                }
                if (index == exponentStart) {
                    throw error("Expected digits in exponent");
                }
            }
            String token = text.substring(start, index);
            if (!floating) {
                try {
                    return Long.parseLong(token);
                } catch (NumberFormatException ignored) {
                    // Fall through to double for values outside the long range.
                }
            }
            try {
                double value = Double.parseDouble(token);
                if (!Double.isFinite(value)) {
                    throw error("Number out of range");
                }
                return value;
            } catch (NumberFormatException e) {
                throw error("Invalid number '" + token + "'");
            }
        }

        private void expectLiteral(String literal) {
            if (!text.startsWith(literal, index)) {
                throw error("Expected '" + literal + "'");
            }
            index += literal.length();
        }

        private void enter() {
            depth++;
            if (depth > MAX_DEPTH) {
                throw error("Maximum nesting depth (" + MAX_DEPTH + ") exceeded");
            }
        }

        private void leave() {
            depth--;
        }

        private boolean peek(char expected) {
            return index < text.length() && text.charAt(index) == expected;
        }

        private void skipWhitespace() {
            while (index < text.length()) {
                char c = text.charAt(index);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    index++;
                } else {
                    break;
                }
            }
        }

        private JsonParseException error(String message) {
            return new JsonParseException(message + " at index " + index);
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }
    }
}

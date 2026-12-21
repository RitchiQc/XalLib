package org.xaltar.xallib.json;

/** Thrown when a JSON document cannot be parsed. */
public class JsonParseException extends RuntimeException {
    public JsonParseException(String message) {
        super(message);
    }
}

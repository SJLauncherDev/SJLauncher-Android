package com.eka.sjlauncher.engine.sjhe;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.Strictness;

import java.io.IOException;
import java.io.StringReader;

/** Strict, complete-document JSON parser shared by SJHE resource validation. */
final class SJHEJsonDocumentParser {
    private SJHEJsonDocumentParser() { }

    static JsonElement parse(String json) throws IOException {
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setStrictness(Strictness.STRICT);
            JsonElement value = JsonParser.parseReader(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new JsonParseException("Trailing data after JSON document.");
            }
            return value;
        }
    }
}

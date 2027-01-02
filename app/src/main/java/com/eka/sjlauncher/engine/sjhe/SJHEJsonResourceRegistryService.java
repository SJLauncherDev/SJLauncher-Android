package com.eka.sjlauncher.engine.sjhe;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.IOException;

/**
 * Read-only registry lookup over an installed Horizon resource directory.
 * The source JSON is treated as data; this class never modifies resource files.
 */
public final class SJHEJsonResourceRegistryService
        implements SJHEResourceRegistryService {
    private static final String REGISTRIES_FILE = "registries.json";
    private static final String ATTRIBUTES_FILE = "attributes.json";
    private static final int MAX_JSON_BYTES = 8 * 1024 * 1024;

    private final String gameVersion;
    private final File resourceRoot;
    private Object registriesDocument;
    private Object attributesDocument;

    public SJHEJsonResourceRegistryService(String gameVersion, File resourceRoot) {
        if (gameVersion == null || gameVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("gameVersion is required");
        }
        this.gameVersion = gameVersion.trim();
        this.resourceRoot = resourceRoot;
    }

    @Override
    public String getGameVersion() {
        return gameVersion;
    }

    @Override
    public LookupResult lookup(String registryId, String entryId) {
        if (!isValidIdentifier(registryId) || !isValidIdentifier(entryId)) {
            return new LookupResult(LookupResult.Status.INVALID_ID, null);
        }
        if (resourceRoot == null) {
            return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
        }

        try {
            File root = resourceRoot.getAbsoluteFile();
            if (!root.isDirectory() || !root.getCanonicalFile().equals(root)) {
                return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
            }
            File registries = new File(root, REGISTRIES_FILE);
            if (!registries.isFile()
                    || !registries.getCanonicalFile().getParentFile().equals(root)) {
                return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
            }
            if (registries.length() <= 0 || registries.length() > MAX_JSON_BYTES) {
                return new LookupResult(LookupResult.Status.INVALID_DATA, null);
            }

            Object document = loadDocument(registries, false);
            Object registry = findNode(document, registryId);
            if (registry == null) {
                return new LookupResult(LookupResult.Status.NOT_FOUND, null);
            }
            Object entry = findNode(registry, entryId);
            if (entry == null) {
                return new LookupResult(LookupResult.Status.NOT_FOUND, null);
            }
            return new LookupResult(LookupResult.Status.FOUND, toJson(entry));
        } catch (IOException | JSONException error) {
            return new LookupResult(LookupResult.Status.INVALID_DATA, null);
        }
    }

    @Override
    public LookupResult lookupAttribute(String attributeId) {
        if (!isValidAttributeId(attributeId)) {
            return new LookupResult(LookupResult.Status.INVALID_ID, null);
        }
        if (resourceRoot == null) {
            return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
        }
        try {
            File root = resourceRoot.getAbsoluteFile();
            if (!root.isDirectory() || !root.getCanonicalFile().equals(root)) {
                return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
            }
            File attributes = new File(root, ATTRIBUTES_FILE);
            if (!attributes.isFile()
                    || !attributes.getCanonicalFile().getParentFile().equals(root)) {
                return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
            }
            if (attributes.length() <= 0 || attributes.length() > MAX_JSON_BYTES) {
                return new LookupResult(LookupResult.Status.INVALID_DATA, null);
            }
            Object value = findNode(loadDocument(attributes, true), attributeId);
            return value == null
                    ? new LookupResult(LookupResult.Status.NOT_FOUND, null)
                    : new LookupResult(LookupResult.Status.FOUND, toJson(value));
        } catch (IOException | JSONException error) {
            return new LookupResult(LookupResult.Status.INVALID_DATA, null);
        }
    }

    private synchronized Object loadDocument(File file, boolean attributes)
            throws IOException, JSONException {
        Object cached = attributes ? attributesDocument : registriesDocument;
        if (cached != null) return cached;
        Object parsed = readJson(file);
        if (attributes) attributesDocument = parsed;
        else registriesDocument = parsed;
        return parsed;
    }

    private static Object readJson(File file) throws IOException, JSONException {
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), "UTF-8"))) {
            char[] buffer = new char[4096];
            int read;
            int total = 0;
            while ((read = reader.read(buffer)) != -1) {
                total += read;
                if (total > MAX_JSON_BYTES) throw new IOException("Registry JSON is too large.");
                content.append(buffer, 0, read);
            }
        }
        JSONTokener tokener = new JSONTokener(content.toString());
        Object value = tokener.nextValue();
        if (tokener.nextClean() != 0) {
            throw new JSONException("Unexpected trailing registry JSON content.");
        }
        if (!(value instanceof JSONObject) && !(value instanceof JSONArray)) {
            throw new JSONException("Registry root must be an object or array.");
        }
        return value;
    }

    /**
     * Supports both id-keyed objects and arrays/objects carrying an "id" field.
     * The lookup is read-only and returns the matching JSON node as text.
     */
    private static Object findNode(Object node, String identifier) throws JSONException {
        return findNode(node, identifier, 0, new int[]{0});
    }

    private static Object findNode(Object node, String identifier,
                                   int depth, int[] visited) throws JSONException {
        if (depth > 64 || ++visited[0] > 100000) {
            throw new JSONException("Registry JSON structure exceeds lookup limits.");
        }
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            if (identifier.equals(object.optString("id", null))) return object;
            if (object.has(identifier)) return object.get(identifier);

            java.util.Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                Object found = findNode(object.get(keys.next()), identifier, depth + 1, visited);
                if (found != null) return found;
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                Object found = findNode(array.get(i), identifier, depth + 1, visited);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static String toJson(Object value) {
        if (value instanceof JSONObject || value instanceof JSONArray) return value.toString();
        if (value instanceof String) return JSONObject.quote((String) value);
        return String.valueOf(value);
    }

    private static boolean isValidIdentifier(String value) {
        return value != null && value.matches(
                "[a-z0-9_.-]+:[a-z0-9_./-]+");
    }

    private static boolean isValidAttributeId(String value) {
        return value != null && value.length() <= 256
                && value.matches("[A-Za-z0-9_.:-]+");
    }
}

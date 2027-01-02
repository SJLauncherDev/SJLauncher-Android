package com.eka.sjlauncher.engine.sjhe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;

/** Read-only registry and attribute lookup over installed Horizon resource JSON. */
public final class SJHEJsonResourceRegistryService
        implements SJHEResourceRegistryService {
    private static final String REGISTRIES_FILE = "registries.json";
    private static final String ATTRIBUTES_FILE = "attributes.json";
    private static final int MAX_JSON_BYTES = 8 * 1024 * 1024;

    private final String gameVersion;
    private final File resourceRoot;
    private JsonElement registriesDocument;
    private JsonElement attributesDocument;

    public SJHEJsonResourceRegistryService(String gameVersion, File resourceRoot) {
        if (gameVersion == null || gameVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("gameVersion is required");
        }
        this.gameVersion = gameVersion.trim();
        this.resourceRoot = resourceRoot;
    }

    @Override public String getGameVersion() { return gameVersion; }

    @Override
    public LookupResult lookup(String registryId, String entryId) {
        if (!isNamespacedId(registryId) || !isNamespacedId(entryId)) {
            return new LookupResult(LookupResult.Status.INVALID_ID, null);
        }
        File file = resolveRequiredFile(REGISTRIES_FILE);
        if (file == null) {
            return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
        }
        try {
            JsonElement registry = findNode(loadDocument(file, false), registryId);
            if (registry == null) {
                return new LookupResult(LookupResult.Status.NOT_FOUND, null);
            }
            JsonElement entry = findNode(registry, entryId);
            return entry == null
                    ? new LookupResult(LookupResult.Status.NOT_FOUND, null)
                    : new LookupResult(LookupResult.Status.FOUND, entry.toString());
        } catch (IOException | RuntimeException error) {
            return new LookupResult(LookupResult.Status.INVALID_DATA, null);
        }
    }

    @Override
    public LookupResult lookupAttribute(String attributeId) {
        if (attributeId == null || attributeId.length() > 256
                || !attributeId.matches("[A-Za-z0-9_.:-]+")) {
            return new LookupResult(LookupResult.Status.INVALID_ID, null);
        }
        File file = resolveRequiredFile(ATTRIBUTES_FILE);
        if (file == null) {
            return new LookupResult(LookupResult.Status.RESOURCE_UNAVAILABLE, null);
        }
        try {
            JsonElement value = findNode(loadDocument(file, true), attributeId);
            return value == null
                    ? new LookupResult(LookupResult.Status.NOT_FOUND, null)
                    : new LookupResult(LookupResult.Status.FOUND, value.toString());
        } catch (IOException | RuntimeException error) {
            return new LookupResult(LookupResult.Status.INVALID_DATA, null);
        }
    }

    private File resolveRequiredFile(String name) {
        if (resourceRoot == null) return null;
        try {
            File root = resourceRoot.getAbsoluteFile();
            if (!root.isDirectory() || !root.getCanonicalFile().equals(root)) return null;
            File file = new File(root, name);
            if (!file.isFile() || !file.getCanonicalFile().getParentFile().equals(root)
                    || file.length() <= 0 || file.length() > MAX_JSON_BYTES) return null;
            return file;
        } catch (IOException error) {
            return null;
        }
    }

    private synchronized JsonElement loadDocument(File file, boolean attributes)
            throws IOException {
        JsonElement cached = attributes ? attributesDocument : registriesDocument;
        if (cached != null) return cached;
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), "UTF-8"))) {
            char[] buffer = new char[4096];
            int read;
            int total = 0;
            while ((read = reader.read(buffer)) != -1) {
                total += read;
                if (total > MAX_JSON_BYTES) throw new IOException("Resource JSON exceeds size limit.");
                content.append(buffer, 0, read);
            }
        }
        JsonElement parsed = SJHEJsonDocumentParser.parse(content.toString());
        if (parsed == null || (!parsed.isJsonObject() && !parsed.isJsonArray())) {
            throw new IOException("Resource JSON root must be an object or array.");
        }
        if (attributes) attributesDocument = parsed;
        else registriesDocument = parsed;
        return parsed;
    }

    private static JsonElement findNode(JsonElement node, String identifier) {
        return findNode(node, identifier, 0, new int[]{0});
    }

    private static JsonElement findNode(JsonElement node, String identifier,
                                        int depth, int[] visited) {
        if (node == null || node.isJsonNull()) return null;
        if (depth > 64 || ++visited[0] > 100000) {
            throw new IllegalStateException("Resource JSON traversal limit exceeded.");
        }
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            JsonElement id = object.get("id");
            if (id != null && id.isJsonPrimitive() && identifier.equals(id.getAsString())) {
                return object;
            }
            if (object.has(identifier)) return object.get(identifier);
            for (java.util.Map.Entry<String, JsonElement> entry : object.entrySet()) {
                JsonElement found = findNode(entry.getValue(), identifier, depth + 1, visited);
                if (found != null) return found;
            }
        } else if (node.isJsonArray()) {
            JsonArray array = node.getAsJsonArray();
            for (JsonElement child : array) {
                JsonElement found = findNode(child, identifier, depth + 1, visited);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean isNamespacedId(String value) {
        return value != null && value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }
}

package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public final class MinecraftVersionMetadataResolver {

    private MinecraftVersionMetadataResolver() {
    }

    public static JSONObject resolve(
            File versionJson,
            File versionsDirectory
    ) throws IOException {

        if (versionJson == null || !versionJson.isFile()) {
            throw new IOException("Minecraft version JSON not found.");
        }

        if (versionsDirectory == null
                || !versionsDirectory.isDirectory()) {
            throw new IOException("Versions directory not found.");
        }

        File canonicalVersions = versionsDirectory.getCanonicalFile();
        File canonicalVersionJson = versionJson.getCanonicalFile();
        if (!isInside(canonicalVersionJson, canonicalVersions)) {
            throw new IOException("Version JSON is outside the selected versions directory.");
        }

        return resolveInternal(
                canonicalVersionJson,
                canonicalVersions,
                new HashSet<String>()
        );
    }

    private static JSONObject resolveInternal(
            File versionJson,
            File versionsDirectory,
            Set<String> visited
    ) throws IOException {

        String path = versionJson.getCanonicalPath();

        if (!visited.add(path)) {
            throw new IOException(
                    "Circular version inheritance: " + path
            );
        }

        JSONObject child = readJson(versionJson);

        String parentId = child.optString(
                "inheritsFrom",
                ""
        ).trim();

        if (parentId.isEmpty()) {
            return child;
        }

        if (!parentId.matches("[A-Za-z0-9._-]+")
                || ".".equals(parentId)
                || "..".equals(parentId)) {
            throw new IOException("Invalid parent version ID.");
        }

        File parentJson = new File(
                new File(versionsDirectory, parentId),
                parentId + ".json"
        ).getCanonicalFile();

        if (!isInside(parentJson, versionsDirectory)) {
            throw new IOException("Parent version JSON is outside the versions directory.");
        }

        if (!parentJson.isFile()) {
            throw new IOException(
                    "Parent version JSON not found: " + parentId
            );
        }

        JSONObject parent = resolveInternal(
                parentJson,
                versionsDirectory,
                visited
        );

        JSONObject merged = merge(parent, child);

        putSafely(merged, "inheritsFrom", parentId);

        return merged;
    }

    private static boolean isInside(File file, File directory)
            throws IOException {
        String root = directory.getCanonicalPath() + File.separator;
        return file.getCanonicalPath().startsWith(root);
    }

    private static JSONObject merge(
            JSONObject parent,
            JSONObject child
    ) throws IOException {

        JSONObject result = copyObject(parent);

        Iterator<String> keys = child.keys();

        while (keys.hasNext()) {
            String key = keys.next();
            Object value = child.opt(key);

            if ("libraries".equals(key)) {
                putSafely(
                        result,
                        key,
                        mergeArrays(
                                parent.optJSONArray(key),
                                child.optJSONArray(key)
                        )
                );
            } else if ("arguments".equals(key)
                    && value instanceof JSONObject) {

                putSafely(
                        result,
                        key,
                        mergeArguments(
                                parent.optJSONObject(key),
                                child.optJSONObject(key)
                        )
                );
            } else {
                putSafely(result, key, value);
            }
        }

        return result;
    }

    private static JSONObject mergeArguments(
            JSONObject parent,
            JSONObject child
    ) throws IOException {

        if (parent == null) {
            return child == null
                    ? new JSONObject()
                    : copyObject(child);
        }

        if (child == null) {
            return copyObject(parent);
        }

        JSONObject result = copyObject(parent);
        Iterator<String> keys = child.keys();

        while (keys.hasNext()) {
            String key = keys.next();
            Object value = child.opt(key);

            if (("game".equals(key) || "jvm".equals(key))
                    && value instanceof JSONArray) {

                putSafely(
                        result,
                        key,
                        mergeArrays(
                                parent.optJSONArray(key),
                                child.optJSONArray(key)
                        )
                );
            } else {
                putSafely(result, key, value);
            }
        }

        return result;
    }

    private static JSONArray mergeArrays(
            JSONArray parent,
            JSONArray child
    ) {
        JSONArray result = new JSONArray();

        if (parent != null) {
            for (int i = 0; i < parent.length(); i++) {
                result.put(parent.opt(i));
            }
        }

        if (child != null) {
            for (int i = 0; i < child.length(); i++) {
                result.put(child.opt(i));
            }
        }

        return result;
    }

    private static void putSafely(
            JSONObject object,
            String key,
            Object value
    ) throws IOException {

        try {
            object.put(key, value);
        } catch (JSONException e) {
            throw new IOException(
                    "Unable to merge metadata field: " + key,
                    e
            );
        }
    }

    private static JSONObject copyObject(
            JSONObject source
    ) throws IOException {

        try {
            return new JSONObject(source.toString());
        } catch (JSONException e) {
            throw new IOException(
                    "Unable to copy version metadata.",
                    e
            );
        }
    }

    private static JSONObject readJson(
            File file
    ) throws IOException {

        try {
            return new JSONObject(readFile(file));
        } catch (JSONException e) {
            throw new IOException(
                    "Invalid Minecraft version JSON: "
                            + file.getName(),
                    e
            );
        }
    }

    private static String readFile(
            File file
    ) throws IOException {

        try (
                FileInputStream input = new FileInputStream(file);
                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {
            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }

            return output.toString("UTF-8");
        }
    }
}

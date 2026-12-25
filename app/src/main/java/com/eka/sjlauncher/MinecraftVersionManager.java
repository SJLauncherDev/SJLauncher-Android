package com.eka.sjlauncher;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class MinecraftVersionManager {

    private static final long MAX_JSON_SIZE = 10L * 1024L * 1024L;

    private MinecraftVersionManager() {
    }

    /**
     * Searches supported game directories for:
     * versions/<version>/<version>.json
     */
    public static File findVersionJson(
            Context context,
            String version) {

        if (context == null || !isSafeVersion(version)) {
            return null;
        }

        String id = version.trim();

        File filesDir = context.getFilesDir();
        File noBackupDir = context.getNoBackupFilesDir();

        File[] gameDirectories = {
                new File(filesDir, ".minecraft"),
                new File(filesDir, "minecraft"),
                new File(filesDir, "game"),
                new File(noBackupDir, ".minecraft")
        };

        for (File gameDir : gameDirectories) {
            File versionsDir = new File(gameDir, "versions");
            File versionDir = new File(versionsDir, id);
            File jsonFile = new File(versionDir, id + ".json");

            if (isInsideDirectory(jsonFile, versionsDir)
                    && jsonFile.isFile()
                    && jsonFile.canRead()) {
                return jsonFile;
            }
        }

        return null;
    }

    /**
     * Reads Minecraft version metadata and validates its basic fields.
     */
    public static JSONObject readVersionMetadata(
            File jsonFile)
            throws IOException, JSONException {

        if (jsonFile == null
                || !jsonFile.isFile()
                || !jsonFile.canRead()) {
            throw new IOException(
                    "Minecraft version JSON not found or unreadable."
            );
        }

        long length = jsonFile.length();

        if (length <= 0 || length > MAX_JSON_SIZE) {
            throw new IOException(
                    "Minecraft version JSON has an invalid size."
            );
        }

        byte[] data;

        try (InputStream input = new FileInputStream(jsonFile);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);

                if (output.size() > MAX_JSON_SIZE) {
                    throw new IOException(
                            "Minecraft version JSON is too large."
                    );
                }
            }

            data = output.toByteArray();
        }

        JSONObject metadata = new JSONObject(
                new String(data, StandardCharsets.UTF_8)
        );

        String id = metadata.optString("id", "").trim();
        String mainClass = metadata.optString("mainClass", "").trim();

        if (!isSafeVersion(id) || mainClass.isEmpty()) {
            throw new JSONException(
                    "Version metadata has an invalid id or is missing mainClass."
            );
        }

        return metadata;
    }

    public static String getMainClass(JSONObject metadata) {
        if (metadata == null) {
            return null;
        }

        String value = metadata.optString("mainClass", "").trim();
        return value.isEmpty() ? null : value;
    }

    public static String getVersionId(JSONObject metadata) {
        if (metadata == null) {
            return null;
        }

        String value = metadata.optString("id", "").trim();
        return value.isEmpty() ? null : value;
    }

    private static boolean isSafeVersion(String version) {
        if (version == null) {
            return false;
        }

        String value = version.trim();

        if (value.isEmpty()
                || !value.matches("[A-Za-z0-9._-]+")
                || value.equals(".")
                || value.equals("..")) {
            return false;
        }

        return true;
    }

    private static boolean isInsideDirectory(
            File file,
            File parentDirectory) {

        try {
            String filePath = file.getCanonicalPath();
            String parentPath = parentDirectory.getCanonicalPath();

            return filePath.startsWith(
                    parentPath + File.separator
            );
        } catch (IOException e) {
            return false;
        }
    }
}

package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import java.util.UUID;

/**
 * Central persistence for Java Minecraft instances.
 *
 * Loader installers use this class so instance IDs, game directories,
 * profile paths and selected-instance preferences stay consistent.
 */
public final class MinecraftInstanceStore {

    private static final String PREFS_NAME = "SJLauncher";
    private static final String INSTANCES_KEY = "instances_json";

    private MinecraftInstanceStore() {
    }

    public static JSONObject saveJavaInstance(
            Context context,
            JSONObject incoming) throws Exception {

        if (context == null || incoming == null) {
            throw new IOException("Context or instance data is missing.");
        }

        String name = incoming.optString("name", "").trim();
        String profileId = incoming.optString("version", "").trim();
        if (name.isEmpty()) {
            throw new IOException("Instance name is missing.");
        }
        validateProfileId(profileId);

        File filesRoot = context.getFilesDir().getCanonicalFile();
        String requestedGamePath =
                incoming.optString("game_directory_path", "").trim();
        File gameDirectory = requestedGamePath.isEmpty()
                ? new File(filesRoot, ".minecraft")
                : new File(requestedGamePath);
        gameDirectory = gameDirectory.getCanonicalFile();

        String rootPath = filesRoot.getPath();
        String gamePath = gameDirectory.getPath();
        if (!gamePath.startsWith(rootPath + File.separator)) {
            throw new IOException(
                    "Instance game directory is outside app-private storage: "
                            + gamePath);
        }

        File versionsRoot = new File(gameDirectory, "versions").getCanonicalFile();
        File expectedProfile = new File(
                new File(versionsRoot, profileId),
                profileId + ".json").getCanonicalFile();
        if (!expectedProfile.getPath().startsWith(
                versionsRoot.getPath() + File.separator)) {
            throw new IOException("Profile path escapes the versions directory.");
        }

        String suppliedProfilePath =
                incoming.optString("profile_json", "").trim();
        if (!suppliedProfilePath.isEmpty()
                && !expectedProfile.equals(new File(suppliedProfilePath).getCanonicalFile())) {
            throw new IOException(
                    "Stored profile_json does not match profile ID: " + profileId);
        }
        if (!expectedProfile.isFile() || !expectedProfile.canRead()) {
            throw new IOException(
                    "Installed profile JSON is missing: "
                            + expectedProfile.getAbsolutePath());
        }

        SharedPreferences prefs = context.getSharedPreferences(
                PREFS_NAME, Context.MODE_PRIVATE);

        JSONObject previous = null;
        String previousJson = prefs.getString("instance_" + name, null);
        if (previousJson != null && !previousJson.trim().isEmpty()) {
            try {
                previous = new JSONObject(previousJson);
            } catch (Exception ignored) {
                previous = null;
            }
        }

        JSONObject saved = previous == null
                ? new JSONObject()
                : new JSONObject(previous.toString());

        Iterator<String> keys = incoming.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            saved.put(key, incoming.opt(key));
        }

        String stableId = saved.optString("id", "").trim();
        if (stableId.isEmpty()) {
            stableId = UUID.randomUUID().toString();
        }

        saved.put("id", stableId);
        saved.put("schema_version", Math.max(2, saved.optInt("schema_version", 1)));
        saved.put("name", name);
        saved.put("game_directory_path", gamePath);
        saved.put("profile_json", expectedProfile.getCanonicalPath());
        if (!saved.has("java_runtime")) saved.put("java_runtime", "Auto");
        if (!saved.has("renderer")) saved.put("renderer", "GL4ES");
        if (!saved.has("shared_data")) saved.put("shared_data", "Default");
        if (!saved.has("jvm_arguments")) saved.put("jvm_arguments", "");

        JSONArray existing = new JSONArray(
                prefs.getString(INSTANCES_KEY, "[]"));
        JSONArray updated = new JSONArray();
        boolean inserted = false;

        for (int i = 0; i < existing.length(); i++) {
            JSONObject item = existing.optJSONObject(i);
            if (item == null) continue;

            boolean sameId = stableId.equals(item.optString("id", ""));
            boolean sameName = name.equals(item.optString("name", ""));
            if (sameId || sameName) {
                if (!inserted) {
                    updated.put(saved);
                    inserted = true;
                }
            } else {
                updated.put(item);
            }
        }
        if (!inserted) updated.put(saved);

        SharedPreferences.Editor editor = prefs.edit()
                .putString("instance_" + name, saved.toString())
                .putString(INSTANCES_KEY, updated.toString())
                .putString("selected_instance", name)
                .putString("selected_instance_id", stableId)
                .putString("selected_game_directory", gamePath)
                .putString("game_directory_path", gamePath)
                .putString("instance_version",
                        saved.optString("instance_version", profileId))
                .putString("instance_type", saved.optString("type", "Vanilla"))
                .putString("instance_java",
                        saved.optString("java_runtime", "Auto"))
                .putString("instance_renderer",
                        saved.optString("renderer", "GL4ES"))
                .putString("instance_shared_data",
                        saved.optString("shared_data", "Default"))
                .putString("jvm_arguments",
                        saved.optString("jvm_arguments", ""))
                .putString("selected_engine", "Java");

        editor.apply();
        return saved;
    }

    public static void validateProfileId(String value) throws IOException {
        if (!isSafeId(value)) {
            throw new IOException("Instance profile ID is invalid: " + value);
        }
    }

    private static boolean isSafeId(String value) {
        return value != null
                && value.matches("[A-Za-z0-9._-]+")
                && !".".equals(value)
                && !"..".equals(value);
    }
}

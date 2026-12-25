package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.system.Os;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class HorizonSessionManager {

    private static final String PREFS_NAME = "SJLauncher";

    private HorizonSessionManager() {
    }

    public static File createSessionFile(Context context)
            throws Exception {

        Context app = context.getApplicationContext();

        SharedPreferences prefs = app.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
        );

        String type = normalize(
                prefs.getString("selected_account_type", "")
        );

        // Offline account does not need a session file.
        if ("offline".equals(type)) {
            return null;
        }

        if (!"microsoft".equals(type)
                && !"elyby".equals(type)) {
            throw new Exception("Unsupported Horizon account.");
        }

        String selectedName = prefs.getString(
                "selected_account_name", ""
        );

        if (selectedName == null || selectedName.trim().isEmpty()) {
            throw new Exception("Selected account is missing.");
        }

        JSONArray accounts = new JSONArray(
                prefs.getString("accounts", "[]")
        );

        JSONObject selected = null;

        for (int i = 0; i < accounts.length(); i++) {

            JSONObject item = accounts.optJSONObject(i);

            if (item == null) continue;

            String itemType = normalize(
                    item.optString("type", "")
            );

            if (!type.equals(itemType)) continue;

            String name = item.optString("name", "");

            String login = item.optString(
                    "microsoft_username",
                    item.optString("login", "")
            );

            if (selectedName.equalsIgnoreCase(name)
                    || selectedName.equalsIgnoreCase(login)) {
                selected = item;
                break;
            }
        }

        if (selected == null) {
            throw new Exception("Account data not found.");
        }

        String username;
        String uuid;
        String tokenKey;
        String userType;

        if ("microsoft".equals(type)) {

            username = selected.optString(
                    "minecraft_username", ""
            );

            uuid = selected.optString(
                    "minecraft_uuid", ""
            );

            tokenKey = uuid;
            userType = "msa";

        } else {

            username = selected.optString("name", "");
            uuid = selected.optString("uuid", "");

            // Ely.by stores the token under the raw profile UUID.
            tokenKey = uuid;
            userType = "legacy";
        }

        if (username.trim().isEmpty()) {
            throw new Exception("Minecraft username is missing.");
        }

        if (uuid.trim().isEmpty()) {
            throw new Exception("Minecraft UUID is missing.");
        }

        String accessToken = SecureTokenStore.get(
                app,
                tokenKey
        );

        if (accessToken == null || accessToken.trim().isEmpty()) {
            throw new Exception(
                    "Account token is missing. Please sign in again."
            );
        }

        JSONObject session = new JSONObject();

        session.put("name", username);
        session.put("uuid", uuid);
        session.put("access_token", accessToken);
        session.put("user_type", userType);

        if ("microsoft".equals(type)) {
            String xuid = selected.optString(
                    "minecraft_xuid",
                    selected.optString("xuid", "")
            );

            if (!xuid.isEmpty()) {
                session.put("xuid", xuid);
            }
        }

        HorizonInstanceStorage.prepareEngineDirectories(app);

        File directory =
                HorizonInstanceStorage.getSessionDirectory(app);

        if (directory == null) {
            throw new Exception("Session directory unavailable.");
        }

        if (!directory.exists() && !directory.mkdirs()) {
            throw new Exception("Cannot create session directory.");
        }

        File file = new File(
                directory,
                "session-" + UUID.randomUUID() + ".json"
        );

        if (!file.createNewFile()) {
            throw new Exception("Cannot create session file.");
        }

        try {
            Os.chmod(file.getAbsolutePath(), 0600);

            try (FileOutputStream output =
                         new FileOutputStream(file)) {

                output.write(
                        session.toString().getBytes(
                                StandardCharsets.UTF_8
                        )
                );

                output.flush();
                output.getFD().sync();
            }

            return file;

        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            throw e;
        }
    }

    private static String normalize(String value) {

        if (value == null) return "";

        value = value.trim().toLowerCase(
                java.util.Locale.US
        );

        value = value.replace(".", "")
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "");

        if ("ely".equals(value) || "elyby".equals(value)) {
            return "elyby";
        }

        if ("msa".equals(value)
                || "microsoftaccount".equals(value)) {
            return "microsoft";
        }

        return value;
    }

    private static String normalizeUuid(String uuid) {
        return uuid == null
                ? ""
                : uuid.replace("-", "").toLowerCase(
                        java.util.Locale.US
                );
    }
}
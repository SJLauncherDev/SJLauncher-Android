package com.eka.sjlauncher;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class MinecraftLogin {

    private static final String LOGIN_URL =
            "https://api.minecraftservices.com/authentication/login_with_xbox";

    private static final String PROFILE_URL =
            "https://api.minecraftservices.com/minecraft/profile";

    private static final String ENTITLEMENTS_URL =
            "https://api.minecraftservices.com/entitlements/mcstore";

    public static final class MinecraftAccount {

        public final String accessToken;
        public final String username;
        public final String uuid;
        public final String xuid;

        public MinecraftAccount(
                String accessToken,
                String username,
                String uuid,
                String xuid) {

            this.accessToken = accessToken;
            this.username = username;
            this.uuid = uuid;
            this.xuid = xuid;
        }
    }

    public static MinecraftAccount login(
            XboxLiveAuth.XboxTokens xboxTokens) throws Exception {

        if (xboxTokens == null
                || xboxTokens.userHash == null
                || xboxTokens.userHash.trim().isEmpty()
                || xboxTokens.xstsToken == null
                || xboxTokens.xstsToken.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Valid Xbox XSTS tokens are required");
        }

        JSONObject request = new JSONObject();

        request.put(
                "identityToken",
                "XBL3.0 x="
                        + xboxTokens.userHash
                        + ";"
                        + xboxTokens.xstsToken
        );

        JSONObject response = postJson(
                LOGIN_URL,
                request
        );

        String accessToken =
                response.optString("access_token", "");

        if (accessToken.isEmpty()) {
            throw new Exception(
                    "Minecraft access token missing in response");
        }

        // MojoLauncher performs this entitlement request before resolving the
        // Java profile. Keep the same sequence; the profile endpoint remains
        // the authoritative check that a Java profile is available.
        checkEntitlements(accessToken);
        JSONObject profile = getProfile(accessToken);

        String username =
                profile.optString("name", "");

        String uuid =
                profile.optString("id", "");

        if (username.isEmpty() || uuid.isEmpty()) {
            throw new Exception(
                    "Minecraft profile missing. "
                    + "The account may not own Minecraft Java Edition.");
        }

        return new MinecraftAccount(
                accessToken,
                username,
                uuid,
                xboxTokens.xuid
        );
    }

    private static void checkEntitlements(String accessToken) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection)
                    new URL(ENTITLEMENTS_URL).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setUseCaches(false);
            connection.setRequestProperty("Authorization", "Bearer " + accessToken);
            connection.setRequestProperty("Accept", "application/json");

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();
            StringBuilder response = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) response.append(line);
                }
            }
            if (status < 200 || status >= 300) {
                // Keep authentication response bodies out of diagnostics.
                throw new Exception("Minecraft entitlement request failed: HTTP "
                        + status);
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static JSONObject getProfile(
            String accessToken) throws Exception {

        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(PROFILE_URL).openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setUseCaches(false);

            connection.setRequestProperty(
                    "Authorization",
                    "Bearer " + accessToken);

            connection.setRequestProperty(
                    "Accept",
                    "application/json");

            return readResponse(connection);

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static JSONObject postJson(
            String urlString,
            JSONObject body) throws Exception {

        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(urlString).openConnection();

            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setUseCaches(false);
            connection.setDoInput(true);
            connection.setDoOutput(true);

            connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8");

            connection.setRequestProperty(
                    "Accept",
                    "application/json");

            byte[] data = body.toString()
                    .getBytes(StandardCharsets.UTF_8);

            try (OutputStream output =
                         connection.getOutputStream()) {

                output.write(data);
            }

            return readResponse(connection);

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static JSONObject readResponse(
            HttpURLConnection connection) throws Exception {

        int status = connection.getResponseCode();

        InputStream stream =
                status >= 200 && status < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();

        StringBuilder response =
                new StringBuilder();

        if (stream != null) {

            try (BufferedReader reader =
                         new BufferedReader(
                                 new InputStreamReader(
                                         stream,
                                         StandardCharsets.UTF_8))) {

                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }
        }

        if (status < 200 || status >= 300) {
            // Keep authentication response bodies out of diagnostics.
            throw new Exception(
                    "Minecraft authentication failed: HTTP "
                            + status);
        }

        return new JSONObject(response.toString());
    }

    private MinecraftLogin() {
    }
}

package com.eka.sjlauncher;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class MinecraftAuth {

    public static JSONObject getMinecraftProfile(String mcToken)
            throws Exception {

        URL url = new URL(
                "https://api.minecraftservices.com/minecraft/profile"
        );

        HttpURLConnection conn =
                (HttpURLConnection) url.openConnection();

        conn.setRequestMethod("GET");
        conn.setRequestProperty(
                "Authorization", "Bearer " + mcToken
        );
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);

        try {
            int status = conn.getResponseCode();

            if (status != 200) {
                throw new Exception(
                        "Minecraft profile check failed: HTTP " + status
                );
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream()))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            return new JSONObject(response.toString());

        } finally {
            conn.disconnect();
        }
    }

    private MinecraftAuth() {
    }
}
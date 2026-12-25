package com.eka.sjlauncher;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Explicit, user-triggered log upload client for mclo.gs.
 * Uploaded logs become publicly accessible; the UI must warn before calling upload().
 */
public final class McLogsApi {
    private static final String UPLOAD_URL = "https://api.mclo.gs/1/log";
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 25000;
    private static final int MAX_UPLOAD_BYTES = 4 * 1024 * 1024;

    private McLogsApi() {}

    public static String upload(File logFile) throws IOException {
        if (logFile == null || !logFile.isFile() || logFile.length() <= 0L) {
            throw new IOException("Log file is empty or missing.");
        }
        if (logFile.length() > MAX_UPLOAD_BYTES) {
            throw new IOException("Log file is larger than 4 MB.");
        }

        ByteArrayOutputStream fileBytes = new ByteArrayOutputStream();
        try (InputStream input = new FileInputStream(logFile)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                fileBytes.write(buffer, 0, count);
            }
        }

        String logText = new String(fileBytes.toByteArray(), StandardCharsets.UTF_8);
        JSONObject payload = new JSONObject();
        try {
            payload.put("content", logText);
            payload.put("source", "SJ Launcher");
        } catch (org.json.JSONException e) {
            throw new IOException("Could not prepare log upload.", e);
        }

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(UPLOAD_URL).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");

            byte[] request = payload.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(request.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(request);
                output.flush();
            }

            int status = connection.getResponseCode();
            InputStream responseStream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (responseStream == null) {
                throw new IOException("mclo.gs returned HTTP " + status + ".");
            }

            ByteArrayOutputStream responseBytes = new ByteArrayOutputStream();
            try (InputStream input = responseStream) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    responseBytes.write(buffer, 0, count);
                }
            }

            JSONObject response = new JSONObject(
                    new String(responseBytes.toByteArray(), StandardCharsets.UTF_8));
            if (status < 200 || status >= 300 || !response.optBoolean("success", false)) {
                String reason = response.optString("error", "Upload failed (HTTP " + status + ").");
                throw new IOException(reason);
            }

            String shareUrl = response.optString("url", "");
            if (shareUrl.isEmpty() || !shareUrl.startsWith("https://mclo.gs/")) {
                throw new IOException("mclo.gs returned an invalid share link.");
            }
            return shareUrl;
        } catch (org.json.JSONException e) {
            throw new IOException("Invalid response from mclo.gs.", e);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}

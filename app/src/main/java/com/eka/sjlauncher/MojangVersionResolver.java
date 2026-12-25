package com.eka.sjlauncher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Resolves a Minecraft Java version using Mojang's official version manifest.
 * Both manifest and version metadata are cached only after a complete download;
 * version JSON is checked against the manifest SHA-1 before it is accepted.
 */
public final class MojangVersionResolver {
    private static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 60000;
    private static final int MAX_DOWNLOAD_ATTEMPTS = 3;
    private static final long MAX_METADATA_BYTES = 16L * 1024L * 1024L;

    private MojangVersionResolver() {
    }

    public static JSONObject resolve(Context context, String versionId)
            throws Exception {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }
        String requestedId = versionId == null ? "" : versionId.trim();
        File cache = new File(context.getCacheDir(), "mojang-version-metadata");
        if (!cache.isDirectory() && !cache.mkdirs()) {
            throw new java.io.IOException("Cannot create Mojang metadata cache.");
        }

        JSONObject manifest = loadManifest(cache);
        String id = requestedId;
        if ("Latest release".equalsIgnoreCase(requestedId)
                || "Latest snapshot".equalsIgnoreCase(requestedId)) {
            JSONObject latest = manifest.optJSONObject("latest");
            String key = "Latest release".equalsIgnoreCase(requestedId)
                    ? "release" : "snapshot";
            id = latest == null ? "" : latest.optString(key, "").trim();
        }
        if (!id.matches("[A-Za-z0-9._-]+") || ".".equals(id) || "..".equals(id)) {
            throw new IllegalArgumentException("Invalid Minecraft version ID: " + requestedId);
        }
        JSONArray versions = manifest.optJSONArray("versions");
        if (versions == null) {
            throw new java.io.IOException("Mojang manifest has no versions array.");
        }

        String metadataUrl = null;
        String expectedSha1 = null;
        for (int i = 0; i < versions.length(); i++) {
            JSONObject entry = versions.optJSONObject(i);
            if (entry == null || !id.equals(entry.optString("id", ""))) {
                continue;
            }
            metadataUrl = entry.optString("url", "").trim();
            expectedSha1 = entry.optString("sha1", "").trim();
            break;
        }

        if (metadataUrl == null) {
            throw new java.io.IOException("Minecraft version not found in Mojang manifest: " + id);
        }
        requireHttps(metadataUrl);
        if (expectedSha1 == null || !expectedSha1.matches("(?i)[0-9a-f]{40}")) {
            throw new java.io.IOException("Mojang manifest has an invalid SHA-1 for " + id);
        }

        File target = new File(cache, id + ".json");
        if (target.isFile() && expectedSha1.equalsIgnoreCase(sha1(target))) {
            JSONObject cached = readJson(target);
            if (id.equals(cached.optString("id", ""))) {
                return cached;
            }
        }

        File part = new File(cache, id + ".json.part");
        downloadWithRetries(metadataUrl, part);
        if (!part.isFile() || part.length() <= 0L
                || !expectedSha1.equalsIgnoreCase(sha1(part))) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw new java.io.IOException("Mojang version metadata SHA-1 validation failed: " + id);
        }

        JSONObject metadata = readJson(part);
        if (!id.equals(metadata.optString("id", ""))) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw new java.io.IOException("Mojang version metadata ID mismatch: " + id);
        }

        if (target.exists() && !target.delete()) {
            throw new java.io.IOException("Cannot replace cached version metadata.");
        }
        if (!part.renameTo(target)) {
            throw new java.io.IOException("Cannot save verified version metadata.");
        }
        return metadata;
    }

    private static JSONObject loadManifest(File cache) throws Exception {
        File target = new File(cache, "version_manifest_v2.json");
        File part = new File(cache, "version_manifest_v2.json.part");

        // The manifest is refreshed on each resolution so newly released versions appear.
        downloadWithRetries(MANIFEST_URL, part);
        JSONObject manifest = readJson(part);
        JSONArray versions = manifest.optJSONArray("versions");
        if (versions == null) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw new java.io.IOException("Downloaded Mojang manifest is invalid.");
        }
        if (target.exists() && !target.delete()) {
            throw new java.io.IOException("Cannot replace cached Mojang manifest.");
        }
        if (!part.renameTo(target)) {
            throw new java.io.IOException("Cannot save Mojang manifest.");
        }
        return manifest;
    }

    /** Retries transient metadata failures without ever accepting a partial JSON file. */
    private static void downloadWithRetries(String address, File destination) throws Exception {
        Exception lastFailure = null;
        for (int attempt = 1; attempt <= MAX_DOWNLOAD_ATTEMPTS; attempt++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Mojang metadata download interrupted.");
            }
            try {
                download(address, destination);
                return;
            } catch (Exception failure) {
                lastFailure = failure;
                // A failed response must not be appended to or mistaken for a later response.
                //noinspection ResultOfMethodCallIgnored
                destination.delete();
                if (attempt == MAX_DOWNLOAD_ATTEMPTS) {
                    break;
                }
                try {
                    Thread.sleep(500L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw interrupted;
                }
            }
        }
        throw new java.io.IOException(
                "Mojang metadata download failed after " + MAX_DOWNLOAD_ATTEMPTS + " attempts.",
                lastFailure
        );
    }

    private static void download(String address, File destination) throws Exception {
        requireHttps(address);
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "SJLauncher/1.0");
            int status = connection.getResponseCode();
            requireHttps(connection.getURL().toString());
            if (status != HttpURLConnection.HTTP_OK) {
                throw new java.io.IOException("Mojang server returned HTTP " + status);
            }
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(destination, false)) {
                byte[] buffer = new byte[32768];
                int count;
                long downloaded = 0L;
                while ((count = input.read(buffer)) != -1) {
                    downloaded += count;
                    if (downloaded > MAX_METADATA_BYTES) {
                        throw new java.io.IOException("Mojang metadata response exceeds the size limit.");
                    }
                    output.write(buffer, 0, count);
                }
                output.flush();
                output.getFD().sync();
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static void requireHttps(String address) throws Exception {
        URL url = new URL(address);
        if (!"https".equalsIgnoreCase(url.getProtocol())
                || url.getHost() == null || url.getHost().isEmpty()) {
            throw new java.io.IOException("Refusing non-HTTPS Mojang URL.");
        }
    }

    private static JSONObject readJson(File file) throws Exception {
        try (FileInputStream input = new FileInputStream(file);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            return new JSONObject(output.toString("UTF-8"));
        }
    }

    private static String sha1(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }
        StringBuilder result = new StringBuilder(40);
        for (byte value : digest.digest()) {
            result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        }
        return result.toString();
    }
}

package com.eka.sjlauncher;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.Locale;

public final class MinecraftAssetsManager {

    private static final String RESOURCES_URL =
            "https://resources.download.minecraft.net/";

    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 30000;

    private MinecraftAssetsManager() {
    }

    public interface ProgressListener {
        void onProgress(int completed, int total, String assetName);
    }

    public static final class Result {
        public final File assetsDirectory;
        public final File indexesDirectory;
        public final File objectsDirectory;
        public final String assetIndexId;
        public final int totalAssets;
        public final int downloadedAssets;

        Result(
                File assetsDirectory,
                File indexesDirectory,
                File objectsDirectory,
                String assetIndexId,
                int totalAssets,
                int downloadedAssets
        ) {
            this.assetsDirectory = assetsDirectory;
            this.indexesDirectory = indexesDirectory;
            this.objectsDirectory = objectsDirectory;
            this.assetIndexId = assetIndexId;
            this.totalAssets = totalAssets;
            this.downloadedAssets = downloadedAssets;
        }
    }

    /**
     * Downloads the asset index and any missing or invalid asset objects.
     *
     * Call this method from a background thread, not the Android UI thread.
     */
    public static Result prepare(
            Context context,
            JSONObject versionMetadata,
            ProgressListener listener
    ) throws IOException {

        File defaultGameDirectory = context == null
                ? null : new File(context.getFilesDir(), ".minecraft");

        return prepare(
                context,
                defaultGameDirectory,
                versionMetadata,
                listener
        );
    }

    public static Result prepare(
            Context context,
            File gameDirectory,
            JSONObject versionMetadata,
            ProgressListener listener
    ) throws IOException {

        if (context == null || gameDirectory == null || versionMetadata == null) {
            throw new IOException("Context or version metadata is missing.");
        }

        JSONObject assetIndex = versionMetadata.optJSONObject("assetIndex");

        if (assetIndex == null) {
            throw new IOException("Version metadata has no assetIndex.");
        }

        String indexId = assetIndex.optString("id", "").trim();
        String indexUrl = assetIndex.optString("url", "").trim();
        String expectedIndexSha1 = assetIndex.optString("sha1", "").trim();

        // The index ID becomes a filename under assets/indexes.
        // Reject path separators and traversal tokens before creating it.
        if (indexId.isEmpty()
                || !indexId.matches("[A-Za-z0-9._-]+")
                || ".".equals(indexId)
                || "..".equals(indexId)) {
            throw new IOException("Invalid asset index ID.");
        }

        if (indexUrl.isEmpty()) {
            throw new IOException("Asset index URL is missing.");
        }

        if (!expectedIndexSha1.matches("(?i)[0-9a-f]{40}")) {
            throw new IOException("Asset index SHA-1 is missing or invalid.");
        }

        requireHttps(indexUrl);

        File canonicalGameDirectory = gameDirectory.getCanonicalFile();
        File privateRoot = context.getFilesDir().getCanonicalFile();
        String privatePath = privateRoot.getPath() + File.separator;
        String requestedPath = canonicalGameDirectory.getPath();

        if (!requestedPath.equals(privateRoot.getPath())
                && !requestedPath.startsWith(privatePath)) {
            throw new IOException(
                    "Assets directory must stay inside app storage."
            );
        }

        File assetsDirectory = new File(canonicalGameDirectory, "assets");
        File indexesDirectory = new File(assetsDirectory, "indexes");
        File objectsDirectory = new File(assetsDirectory, "objects");

        ensureDirectory(indexesDirectory);
        ensureDirectory(objectsDirectory);

        File indexFile = new File(indexesDirectory, indexId + ".json");

        if (!indexFile.isFile()
                || !isSha1Valid(indexFile, expectedIndexSha1)) {

            File tempIndex = new File(
                    indexesDirectory, indexId + ".json.tmp"
            );

            downloadToFile(indexUrl, tempIndex, -1L);

            if (!isSha1Valid(tempIndex, expectedIndexSha1)) {
                tempIndex.delete();
                throw new IOException("Downloaded asset index SHA-1 is invalid.");
            }

            if (indexFile.exists() && !indexFile.delete()) {
                tempIndex.delete();
                throw new IOException("Could not replace asset index.");
            }

            if (!tempIndex.renameTo(indexFile)) {
                tempIndex.delete();
                throw new IOException("Could not save asset index.");
            }
        }

        JSONObject indexJson = readJson(indexFile);
        JSONObject objects = indexJson.optJSONObject("objects");

        if (objects == null) {
            throw new IOException("Asset index contains no objects map.");
        }

        int total = objects.length();
        int completed = 0;
        Iterator<String> keys = objects.keys();

        while (keys.hasNext()) {
            String logicalName = keys.next();
            JSONObject object = objects.optJSONObject(logicalName);

            if (object == null) {
                throw new IOException("Invalid asset entry: " + logicalName);
            }

            String hash = object.optString("hash", "")
                    .toLowerCase(Locale.ROOT);

            if (!hash.matches("[0-9a-f]{40}")) {
                throw new IOException(
                        "Invalid SHA-1 for asset: " + logicalName
                );
            }

            File objectFile = new File(
                    new File(objectsDirectory, hash.substring(0, 2)),
                    hash
            );

            long expectedSize = object.optLong("size", -1L);
            if (expectedSize < 0L) {
                throw new IOException(
                        "Missing or invalid size for asset: " + logicalName
                );
            }

            if (!objectFile.isFile()
                    || objectFile.length() != expectedSize
                    || !isSha1Valid(objectFile, hash)) {
                ensureDirectory(objectFile.getParentFile());

                String objectUrl = RESOURCES_URL
                        + hash.substring(0, 2) + "/" + hash;

                File tempObject = new File(
                        objectFile.getParentFile(), hash + ".tmp"
                );

                downloadToFile(objectUrl, tempObject, expectedSize);

                if (!isSha1Valid(tempObject, hash)) {
                    tempObject.delete();
                    throw new IOException(
                            "Asset SHA-1 verification failed: " + logicalName
                    );
                }

                if (objectFile.exists() && !objectFile.delete()) {
                    tempObject.delete();
                    throw new IOException(
                            "Could not replace asset: " + logicalName
                    );
                }

                if (!tempObject.renameTo(objectFile)) {
                    tempObject.delete();
                    throw new IOException(
                            "Could not save asset: " + logicalName
                    );
                }
            }

            completed++;

            if (listener != null) {
                listener.onProgress(completed, total, logicalName);
            }
        }

        return new Result(
                assetsDirectory,
                indexesDirectory,
                objectsDirectory,
                indexId,
                total,
                completed
        );
    }

    private static JSONObject readJson(File file) throws IOException {
        try (InputStream input = new FileInputStream(file)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }

            try {
                return new JSONObject(
                        new String(
                                output.toByteArray(),
                                java.nio.charset.StandardCharsets.UTF_8
                        )
                );
            } catch (JSONException e) {
                throw new IOException("Invalid asset index JSON.", e);
            }
        }
    }

    private static void downloadToFile(
            String urlString,
            File destination,
            long expectedSize
    ) throws IOException {

        requireHttps(urlString);
        File parent = destination.getParentFile();
        ensureDirectory(parent);

        final int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            HttpURLConnection connection = null;
            try {
                long resumeFrom = destination.isFile() ? destination.length() : 0L;
                if (expectedSize >= 0L && resumeFrom > expectedSize) {
                    if (!destination.delete()) {
                        throw new IOException("Could not reset oversized partial download.");
                    }
                    resumeFrom = 0L;
                }

                URL url = new URL(urlString);
                connection = openHttpsConnection(url, resumeFrom);
                int status = connection.getResponseCode();

                if (status == 416 && resumeFrom > 0L) {
                    connection.disconnect();
                    connection = openHttpsConnection(url, 0L);
                    resumeFrom = 0L;
                    status = connection.getResponseCode();
                }

                boolean append = status == HttpURLConnection.HTTP_PARTIAL;
                long rangeTotal = -1L;
                if (append) {
                    String contentRange = connection.getHeaderField("Content-Range");
                    if (resumeFrom <= 0L || contentRange == null
                            || !contentRange.startsWith("bytes ")) {
                        throw new IOException("Invalid asset Content-Range.");
                    }
                    try {
                        String[] parts = contentRange.substring(6).trim().split("/", 2);
                        String[] bounds = parts[0].split("-", 2);
                        long rangeStart = Long.parseLong(bounds[0]);
                        long rangeEnd = Long.parseLong(bounds[1]);
                        rangeTotal = Long.parseLong(parts[1]);
                        long responseLength = connection.getContentLengthLong();

                        if (rangeStart != resumeFrom || rangeEnd < rangeStart
                                || rangeTotal <= rangeEnd
                                || (expectedSize >= 0L && rangeTotal != expectedSize)
                                || (responseLength >= 0L
                                && responseLength != rangeEnd - rangeStart + 1L)) {
                            throw new NumberFormatException("Inconsistent range values");
                        }
                    } catch (RuntimeException malformedRange) {
                        throw new IOException("Invalid asset Content-Range.", malformedRange);
                    }
                } else if (status == HttpURLConnection.HTTP_OK) {
                    resumeFrom = 0L;
                } else {
                    throw new IOException("Asset download failed with HTTP " + status);
                }

                try (InputStream input = connection.getInputStream();
                     FileOutputStream output = new FileOutputStream(destination, append)) {
                    byte[] buffer = new byte[16384];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                    }
                    output.flush();
                    output.getFD().sync();
                }

                long requiredSize = expectedSize >= 0L ? expectedSize : rangeTotal;
                if (!destination.isFile() || destination.length() <= 0L
                        || (requiredSize >= 0L && destination.length() != requiredSize)) {
                    throw new IOException("Downloaded asset size mismatch.");
                }
                return;

            } catch (IOException failure) {
                android.util.Log.w("MinecraftAssetsManager",
                        "Asset download attempt " + attempt + "/" + maxAttempts
                                + " failed: " + failure.getMessage());

                if (attempt == maxAttempts) {
                    throw failure;
                }
                try {
                    Thread.sleep(500L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Asset download retry interrupted.", interrupted);
                }
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
    }

    private static HttpURLConnection openHttpsConnection(URL initialUrl)
            throws IOException {
        return openHttpsConnection(initialUrl, 0L);
    }

    private static HttpURLConnection openHttpsConnection(URL initialUrl, long rangeStart)
            throws IOException {
        URL currentUrl = initialUrl;

        for (int redirects = 0; redirects <= 5; redirects++) {
            if (!"https".equalsIgnoreCase(currentUrl.getProtocol())) {
                throw new IOException("Asset redirect must remain HTTPS.");
            }

            HttpURLConnection current =
                    (HttpURLConnection) currentUrl.openConnection();
            current.setConnectTimeout(CONNECT_TIMEOUT);
            current.setReadTimeout(READ_TIMEOUT);
            current.setRequestMethod("GET");
            current.setInstanceFollowRedirects(false);
            current.setRequestProperty("User-Agent", "SJLauncher/1.0");
            if (rangeStart > 0L) {
                current.setRequestProperty("Range", "bytes=" + rangeStart + "-");
            }

            int status = current.getResponseCode();
            boolean redirect = status == HttpURLConnection.HTTP_MOVED_PERM
                    || status == HttpURLConnection.HTTP_MOVED_TEMP
                    || status == HttpURLConnection.HTTP_SEE_OTHER
                    || status == 307
                    || status == 308;

            if (!redirect) {
                return current;
            }

            String location = current.getHeaderField("Location");
            current.disconnect();
            if (location == null || location.trim().isEmpty()) {
                throw new IOException("Asset redirect has no destination.");
            }
            if (redirects == 5) {
                throw new IOException("Too many asset redirects.");
            }

            URL nextUrl = new URL(currentUrl, location);
            if (!"https".equalsIgnoreCase(nextUrl.getProtocol())) {
                throw new IOException("Asset redirect to non-HTTPS URL blocked.");
            }
            currentUrl = nextUrl;
        }

        throw new IOException("Too many asset redirects.");
    }

    private static boolean isSha1Valid(File file, String expected)
            throws IOException {

        if (expected == null || expected.isEmpty()) {
            // Without a trusted expected digest, this method cannot
            // establish that the downloaded file is valid.
            return false;
        }

        String actual = sha1(file);

        return expected.equalsIgnoreCase(actual);
    }

    private static String sha1(File file) throws IOException {
        final MessageDigest digest;

        try {
            digest = MessageDigest.getInstance("SHA-1");
        } catch (Exception e) {
            throw new IOException("SHA-1 is unavailable.", e);
        }

        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int count;

            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }

        byte[] bytes = digest.digest();
        StringBuilder result = new StringBuilder(bytes.length * 2);

        for (byte value : bytes) {
            result.append(String.format(
                    Locale.ROOT, "%02x", value & 0xff
            ));
        }

        return result.toString();
    }

    private static void ensureDirectory(File directory)
            throws IOException {

        if (directory == null) {
            throw new IOException("Directory path is missing.");
        }

        if (!directory.isDirectory()
                && !directory.mkdirs()
                && !directory.isDirectory()) {
            throw new IOException(
                    "Could not create directory: " + directory
            );
        }
    }

    private static void requireHttps(String urlString) throws IOException {
        try {
            URL url = new URL(urlString);

            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new IOException("Only HTTPS download URLs are allowed.");
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid download URL.", e);
        }
    }
}

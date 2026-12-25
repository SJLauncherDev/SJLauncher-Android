package com.eka.sjlauncher;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public final class MinecraftLibraryDownloader {

    private static final String TAG = "MinecraftLibraryDownloader";

    private MinecraftLibraryDownloader() {
    }

    public interface ProgressListener {
        void onProgress(int completed, int total, String name);

        /** Per-file byte progress. totalBytes is -1 when the server omits it. */
        default void onBytes(long downloadedBytes, long totalBytes, String name) {
            // Optional for callers that only need task-level progress.
        }
    }

    public static final class Result {
        public int total;
        public int downloaded;
        public int skipped;
        public int failed;
        public String lastError;

        public boolean isSuccessful() {
            return failed == 0;
        }
    }

    public static synchronized Result download(
            JSONObject metadata,
            File librariesDirectory,
            ProgressListener listener) {

        Result result = new Result();

        if (metadata == null || librariesDirectory == null) {
            result.failed = 1;
            result.lastError =
                    "Metadata or libraries directory is null";
            return result;
        }

        JSONArray libraries =
                metadata.optJSONArray("libraries");

        if (libraries == null || libraries.length() == 0) {
            result.failed = 1;
            result.lastError =
                    "Minecraft metadata has no library entries to prepare";
            return result;
        }

        if (!ensureDirectory(librariesDirectory)) {
            result.failed = 1;
            result.lastError =
                    "Cannot create libraries directory";
            return result;
        }

        JSONArray tasks = new JSONArray();
        Set<String> seenPaths = new HashSet<>();

        for (int i = 0; i < libraries.length(); i++) {

            JSONObject library =
                    libraries.optJSONObject(i);

            if (library == null || !isAllowed(library)) {
                continue;
            }

            JSONObject downloads =
                    library.optJSONObject("downloads");

            JSONObject artifact = downloads == null
                    ? null
                    : downloads.optJSONObject("artifact");

            JSONObject classifiers = downloads == null
                    ? null
                    : downloads.optJSONObject("classifiers");

            String libraryName =
                    library.optString("name", "library");

            /*
             * Download normal artifact only when metadata
             * explicitly provides it.
             */
            if (artifact != null) {

                addTask(
                        tasks,
                        seenPaths,
                        artifact,
                        libraryName
                );

            } else if (classifiers == null
                    || classifiers.length() == 0) {

                /*
                 * lwjgl-platform is a special Maven dependency.
                 * Legacy Fabric publishes its native classifiers
                 * and POM, but not a normal unclassified JAR.
                 *
                 * Do not generate a fallback JAR URL for it.
                 */
                if (isLwjglPlatform(library)) {

                    result.skipped++;

                    Log.i(
                            TAG,
                            "Skipping lwjgl-platform without default JAR: "
                                    + libraryName
                    );

                } else {

                    /*
                     * Maven fallback for ordinary libraries
                     * that do not provide explicit artifact data.
                     */
                    JSONObject fallback =
                            makeMavenArtifact(library);

                    if (fallback != null) {
                        addTask(
                                tasks,
                                seenPaths,
                                fallback,
                                libraryName
                        );
                    }
                }
            }

            /*
             * Desktop native classifiers are not downloaded
             * as Android ARM64 native libraries.
             * Android-compatible native libraries must be
             * supplied separately by the launcher.
             */
        }

        result.total = tasks.length();

        int completed = 0;

        for (int i = 0; i < tasks.length(); i++) {

            JSONObject task =
                    tasks.optJSONObject(i);

            if (task == null) {
                continue;
            }

            String name = task.optString(
                    "_taskName",
                    "library"
            );

            boolean ok = downloadEntryWithRetries(
                    task,
                    librariesDirectory,
                    name,
                    result,
                    listener
            );

            completed++;

            notifyProgress(
                    listener,
                    completed,
                    result.total,
                    name
            );

            if (!ok) {
                result.failed++;

                Log.e(
                        TAG,
                        "Download failed: " + name
                                + " - " + result.lastError
                );
            }
        }

        return result;
    }

    private static boolean isLwjglPlatform(JSONObject library) {

        if (library == null) {
            return false;
        }

        String coordinate =
                library.optString("name", "").trim();

        if (coordinate.isEmpty()) {
            return false;
        }

        int at = coordinate.lastIndexOf('@');

        if (at >= 0) {
            coordinate = coordinate.substring(0, at);
        }

        String[] parts = coordinate.split(":");

        return parts.length >= 3
                && "org.lwjgl.lwjgl".equals(parts[0])
                && "lwjgl-platform".equals(parts[1]);
    }

    private static void addTask(
            JSONArray tasks,
            Set<String> seenPaths,
            JSONObject source,
            String name) {

        if (tasks == null
                || seenPaths == null
                || source == null) {
            return;
        }

        String path = source.optString("path", "");

        if (path.isEmpty() || !seenPaths.add(path)) {
            return;
        }

        try {
            JSONObject task =
                    new JSONObject(source.toString());

            task.put("_taskName", name);
            tasks.put(task);

        } catch (JSONException e) {
            seenPaths.remove(path);

            Log.e(
                    TAG,
                    "Cannot prepare download task: " + name,
                    e
            );
        }
    }

    private static JSONObject makeMavenArtifact(
            JSONObject library) {

        String coordinate =
                library.optString("name", "").trim();

        if (coordinate.isEmpty()) {
            return null;
        }

        /*
         * Defensive protection:
         * Never create a default JAR for lwjgl-platform.
         */
        if (isLwjglPlatform(library)) {
            return null;
        }

        String extension = "jar";

        int at = coordinate.lastIndexOf('@');

        if (at >= 0) {
            extension = coordinate.substring(at + 1);
            coordinate = coordinate.substring(0, at);
        }

        String[] parts = coordinate.split(":");

        if (parts.length < 3 || parts.length > 4) {
            return null;
        }

        String group = parts[0];
        String artifact = parts[1];
        String version = parts[2];

        String classifier = parts.length == 4
                ? parts[3]
                : "";

        String relativePath =
                group.replace('.', '/')
                        + "/"
                        + artifact
                        + "/"
                        + version
                        + "/"
                        + artifact
                        + "-"
                        + version
                        + (classifier.isEmpty()
                        ? ""
                        : "-" + classifier)
                        + "."
                        + extension;

        String baseUrl =
                library.optString("url", "").trim();

        if (baseUrl.isEmpty()) {
            baseUrl =
                    "https://libraries.minecraft.net/";
        }

        if (!baseUrl.endsWith("/")) {
            baseUrl += "/";
        }

        try {
            JSONObject result = new JSONObject();

            result.put("path", relativePath);
            result.put("url", baseUrl + relativePath);

            return result;

        } catch (JSONException e) {
            Log.e(TAG, "Cannot create Maven artifact", e);
            return null;
        }
    }

    private static boolean isAllowed(JSONObject library) {
        return MinecraftLibraryRules.isAllowed(library);
    }

    private static boolean downloadEntryWithRetries(
            JSONObject entry,
            File librariesDirectory,
            String name,
            Result result,
            ProgressListener listener) {

        final int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            if (downloadEntry(entry, librariesDirectory, name, result, listener)) {
                return true;
            }

            if (attempt == maxAttempts) {
                result.lastError = name + " failed after " + maxAttempts
                        + " attempts: " + result.lastError;
                return false;
            }

            Log.w(TAG, "Retrying library download (" + (attempt + 1)
                    + "/" + maxAttempts + "): " + name
                    + " - " + result.lastError);

            try {
                Thread.sleep(500L * attempt);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                result.lastError = name + ": retry interrupted";
                return false;
            }
        }
        return false;
    }

    private static boolean downloadEntry(
            JSONObject entry,
            File librariesDirectory,
            String name,
            Result result,
            ProgressListener listener) {

        String relativePath =
                entry.optString("path", "");

        String url =
                entry.optString("url", "");

        String expectedSha1 =
                entry.optString("sha1", "").trim();

        long expectedSize = entry.optLong("size", -1L);

        if (relativePath.isEmpty() || url.isEmpty()) {
            result.lastError =
                    "Missing library path or URL: " + name;
            return false;
        }

        // Reject malformed integrity metadata instead of silently
        // accepting a download that cannot be verified.
        if (!expectedSha1.isEmpty()
                && !expectedSha1.matches("(?i)[0-9a-f]{40}")) {
            result.lastError = "Invalid SHA-1 metadata: " + name;
            return false;
        }

        File temp = null;
        HttpURLConnection connection = null;

        try {

            File destination = new File(
                    librariesDirectory,
                    relativePath
            );

            String root =
                    librariesDirectory.getCanonicalPath()
                            + File.separator;

            String target =
                    destination.getCanonicalPath();

            if (!target.startsWith(root)) {
                result.lastError =
                        "Unsafe library path: " + relativePath;
                return false;
            }

            File parent = destination.getParentFile();

            if (parent == null || !ensureDirectory(parent)) {
                result.lastError =
                        "Cannot create library folder: "
                                + relativePath;
                return false;
            }

            if (destination.isFile()
                    && destination.length() > 0
                    && (expectedSize < 0L
                    || destination.length() == expectedSize)
                    && (expectedSha1.isEmpty()
                    || expectedSha1.equalsIgnoreCase(
                    sha1(destination)))) {

                result.skipped++;
                return true;
            }

            // Keep a stable partial file so a later bounded retry can resume it.
            temp = new File(parent, destination.getName() + ".sjdownload.part");
            if (temp.isDirectory()) {
                result.lastError = "Partial download path is a directory: " + name;
                return false;
            }

            URL downloadUrl = new URL(url);
            if (!"https".equalsIgnoreCase(downloadUrl.getProtocol())) {
                result.lastError = "Only HTTPS library downloads are allowed: " + name;
                return false;
            }

            long resumeFrom = temp.isFile() ? temp.length() : 0L;
            if (expectedSize >= 0L && resumeFrom > expectedSize) {
                if (!temp.delete()) {
                    result.lastError = "Cannot reset oversized partial download: " + name;
                    return false;
                }
                resumeFrom = 0L;
            }

            connection = openHttpsConnection(downloadUrl, resumeFrom);

            int status = connection.getResponseCode();
            if (status == 416 && resumeFrom > 0L) {
                connection.disconnect();
                connection = openHttpsConnection(downloadUrl, 0L);
                resumeFrom = 0L;
                status = connection.getResponseCode();
            }

            boolean append = status == HttpURLConnection.HTTP_PARTIAL;
            long rangeTotalBytes = -1L;
            if (append) {
                String contentRange = connection.getHeaderField("Content-Range");
                if (resumeFrom <= 0L || contentRange == null
                        || !contentRange.startsWith("bytes ")) {
                    result.lastError = "Invalid HTTP range response for " + name;
                    return false;
                }

                try {
                    String[] rangeAndTotal = contentRange.substring(6).trim().split("/", 2);
                    if (rangeAndTotal.length != 2) {
                        throw new NumberFormatException("Missing range total");
                    }
                    String[] bounds = rangeAndTotal[0].split("-", 2);
                    if (bounds.length != 2) {
                        throw new NumberFormatException("Missing range bounds");
                    }
                    long rangeStart = Long.parseLong(bounds[0]);
                    long rangeEnd = Long.parseLong(bounds[1]);
                    rangeTotalBytes = Long.parseLong(rangeAndTotal[1]);

                    if (rangeStart != resumeFrom || rangeEnd < rangeStart
                            || rangeTotalBytes <= rangeEnd
                            || (expectedSize >= 0L && rangeTotalBytes != expectedSize)) {
                        throw new NumberFormatException("Inconsistent range values");
                    }

                    long responseLength = connection.getContentLengthLong();
                    long declaredRangeLength = rangeEnd - rangeStart + 1L;
                    if (responseLength >= 0L && responseLength != declaredRangeLength) {
                        throw new NumberFormatException("Range length mismatch");
                    }
                } catch (NumberFormatException invalidRange) {
                    result.lastError = "Invalid Content-Range for " + name
                            + ": " + contentRange;
                    return false;
                }
            } else if (status == HttpURLConnection.HTTP_OK) {
                resumeFrom = 0L;
            } else {
                result.lastError = "HTTP " + status + ": " + name;
                return false;
            }

            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(temp, append)) {

                byte[] buffer = new byte[32 * 1024];
                int count;
                long downloadedBytes = resumeFrom;
                long responseLength = connection.getContentLengthLong();
                long totalBytes = expectedSize >= 0L
                        ? expectedSize
                        : (rangeTotalBytes >= 0L ? rangeTotalBytes
                        : (responseLength >= 0L ? resumeFrom + responseLength : -1L));
                long lastCallbackAt = 0L;

                if (listener != null) {
                    listener.onBytes(downloadedBytes, totalBytes, name);
                }

                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                    downloadedBytes += count;

                    long now = android.os.SystemClock.elapsedRealtime();
                    if (now - lastCallbackAt >= 150L
                            || (totalBytes > 0L && downloadedBytes >= totalBytes)) {
                        if (listener != null) {
                            listener.onBytes(downloadedBytes, totalBytes, name);
                        }
                        lastCallbackAt = now;
                    }
                }

                if (listener != null) {
                    listener.onBytes(downloadedBytes, totalBytes, name);
                }

                output.flush();
                output.getFD().sync();
            }

            if (!temp.isFile() || temp.length() == 0) {
                result.lastError =
                        "Downloaded file is empty: " + name;
                return false;
            }

            long requiredSize = expectedSize >= 0L
                    ? expectedSize : rangeTotalBytes;
            if (requiredSize >= 0L && temp.length() != requiredSize) {
                result.lastError =
                        "Download size mismatch: " + name
                                + " (expected " + requiredSize
                                + ", received " + temp.length() + ")";
                return false;
            }

            if (!expectedSha1.isEmpty()
                    && !expectedSha1.equalsIgnoreCase(
                    sha1(temp))) {

                result.lastError =
                        "SHA-1 mismatch: " + name;
                if (!temp.delete()) {
                    Log.w(TAG, "Could not remove invalid partial file: " + temp);
                }
                return false;
            }

            // Keep the previous working JAR until the replacement has
            // been fully downloaded and verified.
            try {
                Files.move(
                        temp.toPath(),
                        destination.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                );
            } catch (java.nio.file.AtomicMoveNotSupportedException
                     | UnsupportedOperationException atomicUnsupported) {
                Files.move(
                        temp.toPath(),
                        destination.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            result.downloaded++;
            return true;

        } catch (Exception e) {

            result.lastError =
                    name + ": " + e.getMessage();

            Log.e(TAG, result.lastError, e);

            return false;

        } finally {

            if (connection != null) {
                connection.disconnect();
            }

            // Preserve verified-size-incomplete data for the next retry.
            // Invalid or completed partials are removed below after integrity checks.
        }
    }

    private static HttpURLConnection openHttpsConnection(URL initialUrl)
            throws Exception {
        return openHttpsConnection(initialUrl, 0L);
    }

    private static HttpURLConnection openHttpsConnection(URL initialUrl, long rangeStart)
            throws Exception {
        URL currentUrl = initialUrl;

        for (int redirects = 0; redirects <= 5; redirects++) {
            if (!"https".equalsIgnoreCase(currentUrl.getProtocol())) {
                throw new java.io.IOException("Library redirect must remain HTTPS.");
            }

            HttpURLConnection current =
                    (HttpURLConnection) currentUrl.openConnection();
            current.setRequestMethod("GET");
            current.setConnectTimeout(15000);
            current.setReadTimeout(120000);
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
                throw new java.io.IOException("Library redirect has no destination.");
            }
            if (redirects == 5) {
                throw new java.io.IOException("Too many library redirects.");
            }

            URL nextUrl = new URL(currentUrl, location);
            if (!"https".equalsIgnoreCase(nextUrl.getProtocol())) {
                throw new java.io.IOException("Library redirect to non-HTTPS URL blocked.");
            }
            currentUrl = nextUrl;
        }

        throw new java.io.IOException("Too many library redirects.");
    }

    private static boolean ensureDirectory(File directory) {

        return directory != null
                && (directory.isDirectory()
                || directory.mkdirs()
                || directory.isDirectory());
    }

    private static String sha1(File file) throws Exception {

        MessageDigest digest =
                MessageDigest.getInstance("SHA-1");

        try (InputStream input =
                     new FileInputStream(file)) {

            byte[] buffer = new byte[16 * 1024];

            int count;

            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }

        StringBuilder output = new StringBuilder();

        for (byte b : digest.digest()) {
            output.append(String.format(
                    Locale.ROOT,
                    "%02x",
                    b & 0xff
            ));
        }

        return output.toString();
    }

    private static void notifyProgress(
            ProgressListener listener,
            int completed,
            int total,
            String name) {

        if (listener != null) {
            listener.onProgress(
                    completed,
                    total,
                    name
            );
        }
    }
}

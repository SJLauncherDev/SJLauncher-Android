package com.eka.sjlauncher;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

public final class MinecraftVersionInstaller {

    private MinecraftVersionInstaller() {
    }

    public interface ProgressListener {
        void onProgress(String stage, String message);
    }

    public static final class Result {
        public boolean success;
        public String message;

        public File gameDirectory;
        public File versionDirectory;
        public File clientJar;
        public File librariesDirectory;
        public File nativesDirectory;
        public File assetsDirectory;

        public String versionId;
        public String classPath;

        public MinecraftAssetsManager.Result assetsResult;
        public MinecraftNativesExtractor.Result nativesResult;
    }

    /**
     * Installs base Minecraft files.
     *
     * Pass vanilla base metadata here.
     * Loader libraries are handled separately.
     */
    public static Result install(
            Context context,
            JSONObject versionMetadata,
            ProgressListener listener) {

        File defaultGameDirectory = context == null
                ? null : new File(context.getFilesDir(), ".minecraft");

        return install(
                context,
                defaultGameDirectory,
                versionMetadata,
                listener
        );
    }

    public static Result install(
            Context context,
            File gameDirectory,
            JSONObject versionMetadata,
            ProgressListener listener) {

        Result result = new Result();

        if (context == null || gameDirectory == null || versionMetadata == null) {
            result.message =
                    "Context or version metadata is missing";
            return result;
        }

        try {
            report(listener, "Preparing",
                    "Checking base Minecraft metadata");

            String id = versionMetadata
                    .optString("id", "").trim();

            if (id.isEmpty()
                    || !id.matches("[A-Za-z0-9._-]+")
                    || ".".equals(id)
                    || "..".equals(id)) {
                result.message =
                        "Version metadata has an invalid version ID";
                return result;
            }

            JSONObject downloads =
                    versionMetadata.optJSONObject("downloads");

            JSONObject client = downloads == null
                    ? null
                    : downloads.optJSONObject("client");

            if (client == null
                    || client.optString("url", "")
                    .trim().isEmpty()) {

                result.message =
                        "This metadata has no downloadable vanilla "
                                + "client JAR. Install the inherited "
                                + "base Minecraft version first.";

                return result;
            }

            File gameDir = gameDirectory.getCanonicalFile();
            File privateRoot = context.getFilesDir().getCanonicalFile();
            String privatePath = privateRoot.getPath() + File.separator;
            String requestedPath = gameDir.getPath();

            if (!requestedPath.equals(privateRoot.getPath())
                    && !requestedPath.startsWith(privatePath)) {
                result.message =
                        "Minecraft game directory must stay inside app storage";
                return result;
            }

            File versionsDir =
                    new File(gameDir, "versions");

            File versionDir =
                    new File(versionsDir, id);

            File librariesDir =
                    new File(gameDir, "libraries");

            File nativesDir = new File(
                    gameDir,
                    "sj_natives" + File.separator + id);

            File assetsDir =
                    new File(gameDir, "assets");

            if (!ensureDirectory(versionDir)
                    || !ensureDirectory(librariesDir)
                    || !ensureDirectory(nativesDir)
                    || !ensureDirectory(assetsDir)) {

                result.message =
                        "Cannot create Minecraft directories under "
                                + gameDir.getAbsolutePath();

                return result;
            }

            File clientJar =
                    new File(versionDir, id + ".jar");

            result.gameDirectory = gameDir;
            result.versionDirectory = versionDir;
            result.clientJar = clientJar;
            result.librariesDirectory = librariesDir;
            result.nativesDirectory = nativesDir;
            result.assetsDirectory = assetsDir;
            result.versionId = id;

            // Client JAR validation
            report(listener, "Client",
                    "Validating Minecraft client JAR");

            MinecraftClientJarValidator.ValidationResult validation =
                    MinecraftClientJarValidator.validate(
                            clientJar, versionMetadata);

            if (validation == null || !validation.valid) {

                report(listener, "Client",
                        "Downloading Minecraft client JAR");

                if (!downloadClientJar(
                        versionMetadata, clientJar)) {

                    result.message =
                            "Client JAR download failed. "
                                    + "Check your network connection "
                                    + "and version metadata.";

                    return result;
                }

                validation =
                        MinecraftClientJarValidator.validate(
                                clientJar, versionMetadata);

                if (validation == null || !validation.valid) {

                    result.message =
                            "Client JAR validation failed: "
                                    + (validation == null
                                    ? "No validation result"
                                    : validation.message);

                    return result;
                }
            }

            // Libraries
            report(listener, "Libraries",
                    "Downloading Minecraft libraries");

            MinecraftLibraryDownloader.Result libraryResult =
                    MinecraftLibraryDownloader.download(
                            versionMetadata,
                            librariesDir,
                            (completed, total, name) ->
                                    report(
                                            listener,
                                            "Libraries",
                                            completed + "/" + total
                                                    + "  " + name
                                    )
                    );

            if (libraryResult == null
                    || !libraryResult.isSuccessful()) {

                result.message =
                        "Library download failed: "
                                + (libraryResult == null
                                ? "No download result"
                                : libraryResult.lastError);

                return result;
            }

            // Assets
            report(listener, "Assets",
                    "Preparing game assets");

            result.assetsResult =
                    MinecraftAssetsManager.prepare(
                            context,
                            gameDir,
                            versionMetadata,
                            (completed, total, name) ->
                                    report(
                                            listener,
                                            "Assets",
                                            completed + "/" + total
                                                    + "  " + name
                                    )
                    );

            if (result.assetsResult == null) {
                result.message =
                        "Assets preparation returned no result";
                return result;
            }

            // Native extraction
            report(listener, "Natives",
                    "Extracting native library files");

            result.nativesResult =
                    MinecraftNativesExtractor.extract(
                            versionMetadata,
                            librariesDir,
                            nativesDir
                    );

            if (result.nativesResult == null) {
                result.message =
                        "Native extraction returned no result";
                return result;
            }

            if (!nativesDir.isDirectory()) {
                result.message = "Native extraction directory is missing";
                return result;
            }

            // Classpath
            report(listener, "Classpath",
                    "Building base classpath");

            result.classPath =
                    MinecraftClasspathBuilder.build(
                            versionMetadata,
                            librariesDir,
                            clientJar
                    );

            if (result.classPath == null
                    || result.classPath.trim().isEmpty()) {

                result.message =
                        "Could not build Minecraft classpath";

                return result;
            }

            // Complete
            report(listener, "Complete",
                    "Base Minecraft files are ready");

            result.success = true;

            result.message =
                    "Base Minecraft files prepared successfully. "
                            + "Loader libraries and Android rendering "
                            + "compatibility must also be checked.";

            return result;

        } catch (Exception e) {

            result.success = false;
            result.message =
                    "Install error: " + e.getMessage();

            return result;
        }
    }

    private static boolean downloadClientJar(
            JSONObject metadata,
            File destination) {

        JSONObject downloads = metadata.optJSONObject("downloads");
        JSONObject client = downloads == null
                ? null : downloads.optJSONObject("client");
        if (client == null) {
            return false;
        }

        String url = client.optString("url", "").trim();
        String expectedSha1 = client.optString("sha1", "").trim();
        long expectedSize = client.optLong("size", -1L);
        if (!expectedSha1.matches("(?i)[0-9a-f]{40}") || expectedSize <= 0L) {
            return false;
        }

        try {
            URL parsed = new URL(url);
            if (!"https".equalsIgnoreCase(parsed.getProtocol())
                    || parsed.getHost() == null || parsed.getHost().isEmpty()) {
                return false;
            }
        } catch (Exception invalidUrl) {
            return false;
        }

        File parent = destination.getParentFile();
        if (parent == null || !ensureDirectory(parent)) {
            return false;
        }

        File temp = new File(destination.getAbsolutePath() + ".part");
        final int maxAttempts = 3;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            HttpURLConnection connection = null;
            try {
                long resumeFrom = temp.isFile() ? temp.length() : 0L;
                if (resumeFrom > expectedSize) {
                    if (!temp.delete()) {
                        return false;
                    }
                    resumeFrom = 0L;
                }

                URL downloadUrl = new URL(url);
                connection = (HttpURLConnection) downloadUrl.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(120000);
                connection.setUseCaches(false);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "SJLauncher/1.0");
                if (resumeFrom > 0L) {
                    connection.setRequestProperty("Range", "bytes=" + resumeFrom + "-");
                }

                int status = connection.getResponseCode();
                if (!"https".equalsIgnoreCase(connection.getURL().getProtocol())) {
                    return false;
                }

                if (status == 416 && resumeFrom > 0L) {
                    connection.disconnect();
                    connection = null;
                    if (!temp.delete()) {
                        return false;
                    }
                    resumeFrom = 0L;
                    connection = (HttpURLConnection) downloadUrl.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(15000);
                    connection.setReadTimeout(120000);
                    connection.setUseCaches(false);
                    connection.setInstanceFollowRedirects(true);
                    connection.setRequestProperty("User-Agent", "SJLauncher/1.0");
                    status = connection.getResponseCode();
                    if (!"https".equalsIgnoreCase(connection.getURL().getProtocol())) {
                        return false;
                    }
                }

                boolean append = status == HttpURLConnection.HTTP_PARTIAL;
                if (append) {
                    String contentRange = connection.getHeaderField("Content-Range");
                    if (resumeFrom <= 0L || contentRange == null
                            || !contentRange.startsWith("bytes ")) {
                        return false;
                    }
                    try {
                        String[] parts = contentRange.substring(6).trim().split("/", 2);
                        String[] bounds = parts[0].split("-", 2);
                        long rangeStart = Long.parseLong(bounds[0]);
                        long rangeEnd = Long.parseLong(bounds[1]);
                        long rangeTotal = Long.parseLong(parts[1]);
                        long responseLength = connection.getContentLengthLong();
                        if (rangeStart != resumeFrom || rangeEnd < rangeStart
                                || rangeTotal != expectedSize || rangeEnd >= rangeTotal
                                || (responseLength >= 0L
                                && responseLength != rangeEnd - rangeStart + 1L)) {
                            return false;
                        }
                    } catch (RuntimeException malformedRange) {
                        return false;
                    }
                } else if (status == HttpURLConnection.HTTP_OK) {
                    resumeFrom = 0L;
                } else {
                    throw new java.io.IOException("HTTP " + status);
                }

                try (InputStream input = connection.getInputStream();
                     FileOutputStream output = new FileOutputStream(temp, append)) {
                    byte[] buffer = new byte[32 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                    }
                    output.flush();
                    output.getFD().sync();
                }

                if (!temp.isFile() || temp.length() != expectedSize) {
                    throw new java.io.IOException("Client JAR size mismatch");
                }
                if (!expectedSha1.equalsIgnoreCase(sha1(temp))) {
                    if (!temp.delete()) {
                        android.util.Log.w("MinecraftVersionInstaller",
                                "Could not remove client JAR with invalid SHA-1");
                    }
                    throw new java.io.IOException("Client JAR SHA-1 mismatch");
                }

                try {
                    java.nio.file.Files.move(
                            temp.toPath(),
                            destination.toPath(),
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException
                         | UnsupportedOperationException atomicUnsupported) {
                    java.nio.file.Files.move(
                            temp.toPath(),
                            destination.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                return true;

            } catch (Exception failure) {
                android.util.Log.w("MinecraftVersionInstaller",
                        "Client JAR download attempt " + attempt
                                + "/" + maxAttempts + " failed: "
                                + failure.getMessage());

                if (attempt == maxAttempts) {
                    return false;
                }
                try {
                    Thread.sleep(500L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
        return false;
    }

    private static boolean ensureDirectory(
            File directory) {

        return directory != null
                && (directory.isDirectory()
                || directory.mkdirs()
                || directory.isDirectory());
    }

    private static String sha1(File file)
            throws Exception {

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

        StringBuilder output =
                new StringBuilder();

        for (byte b : digest.digest()) {
            output.append(
                    String.format(
                            Locale.ROOT,
                            "%02x",
                            b & 0xff
                    )
            );
        }

        return output.toString();
    }

    private static void report(
            ProgressListener listener,
            String stage,
            String message) {

        if (listener != null) {
            listener.onProgress(stage, message);
        }
    }
}

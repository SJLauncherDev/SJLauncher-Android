package com.eka.sjlauncher.engine.sjhe;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Installs the Horizon game-resource archive (not the native runtime payload).
 * Native runtime installation is handled separately by
 * SJHERuntimeInstallationManager.
 */
public final class SJHEResourceInstallationManager {
    public interface Callback {
        void onComplete(boolean success, String message);
    }

    public interface ProgressCallback {
        void onProgress(String message);
    }

    private static final String ARCHIVE = "horizon-resources.zip";
    private static final String MARKER = ".sj_horizon_resources_installed";
    private static final long MAX_UNPACKED_BYTES = 256L * 1024L * 1024L;
    private static final int MAX_ENTRIES = 100000;
    private static final int BUFFER_SIZE = 8192;

    private SJHEResourceInstallationManager() { }

    public static boolean isInstalled(File directory) {
        if (directory == null || !directory.isDirectory()) return false;
        File marker = new File(directory, MARKER);
        File attributes = new File(directory, "attributes.json");
        File registries = new File(directory, "registries.json");
        return marker.isFile() && attributes.isFile() && attributes.length() > 0
                && registries.isFile() && registries.length() > 0;
    }

    public static void installAsync(Context context, File destination,
                                    Callback callback, ProgressCallback progress) {
        if (context == null) {
            if (callback != null) callback.onComplete(false, "Android context is unavailable.");
            return;
        }
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        Thread worker = new Thread(() -> {
            boolean success = false;
            String message;
            try {
                report(main, progress, "Checking Horizon resources...");
                install(app, destination, main, progress);
                success = isInstalled(destination);
                if (!success) throw new IOException("Horizon resource verification failed.");
                message = "Horizon resources are ready.";
            } catch (Exception error) {
                message = error.getMessage() == null
                        ? "Horizon resource installation failed." : error.getMessage();
            }
            final boolean done = success;
            final String result = message;
            main.post(() -> {
                if (callback != null) callback.onComplete(done, result);
            });
        }, "sjhe-resource-installer");
        worker.start();
    }

    public static void install(Context context, File destination) throws IOException {
        install(context, destination, null, null);
    }

    public static void install(Context context, File destination,
                               ProgressCallback progress) throws IOException {
        Handler main = progress == null ? null : new Handler(Looper.getMainLooper());
        install(context, destination, main, progress);
    }

    private static void install(Context context, File destination, Handler main,
                                ProgressCallback progress) throws IOException {
        if (context == null || destination == null) {
            throw new IOException("Horizon resource installation path is unavailable.");
        }
        if (isInstalled(destination)) return;
        File parent = destination.getAbsoluteFile().getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            throw new IOException("Cannot create Horizon resource parent directory.");
        }

        File staging = new File(parent,
                ".sjhe-resource-staging-" + Long.toHexString(System.nanoTime()));
        if (!staging.mkdir()) throw new IOException("Cannot create resource staging directory.");

        try {
            report(main, progress, "Extracting Horizon resources...");
            extract(context, staging);
            verifyRequired(staging);

            report(main, progress, "Publishing Horizon resources...");
            boolean destinationCreated = false;
            if (!destination.exists()) {
                if (!destination.mkdir()) {
                    throw new IOException("Cannot create Horizon resource destination.");
                }
                destinationCreated = true;
            } else if (!destination.isDirectory()) {
                throw new IOException("Horizon resource destination is not a directory.");
            }

            Set<File> created = new HashSet<>();
            try {
                mergeWithoutOverwrite(staging, destination, created);
                verifyRequired(destination);

                File marker = new File(destination, MARKER);
                if (!marker.exists()) {
                    created.add(marker);
                    try (FileOutputStream output = new FileOutputStream(marker)) {
                        output.write("installed".getBytes("UTF-8"));
                        output.flush();
                        output.getFD().sync();
                    }
                } else if (!marker.isFile()) {
                    throw new IOException("Horizon resource marker path is not a file.");
                }
                if (!isInstalled(destination)) {
                    throw new IOException("Horizon resource marker verification failed.");
                }
            } catch (IOException error) {
                rollbackCreated(created);
                if (destinationCreated) {
                    // The directory is removed only when it is still empty.
                    //noinspection ResultOfMethodCallIgnored
                    destination.delete();
                }
                throw error;
            }
        } finally {
            deleteRecursively(staging);
        }
    }

    private static void extract(Context context, File destination) throws IOException {
        try (InputStream raw = context.getAssets().open(ARCHIVE)) {
            extractArchive(raw, destination);
        }
    }

    // Package-private so archive safety rules can be exercised by local JVM tests.
    static void extractArchive(InputStream archive, File destination) throws IOException {
        if (archive == null || destination == null) {
            throw new IOException("Horizon resource archive input is unavailable.");
        }
        String root = destination.getCanonicalPath() + File.separator;
        Set<String> names = new HashSet<>();
        long unpacked = 0;
        int entries = 0;
        byte[] buffer = new byte[BUFFER_SIZE];

        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) throw new IOException("Too many archive entries.");
                String name = entry.getName();
                if (name == null || name.isEmpty() || name.startsWith("/")
                        || name.indexOf('\\') >= 0 || name.indexOf('\0') >= 0) {
                    throw new IOException("Invalid Horizon resource archive path.");
                }
                String normalized = entry.isDirectory() && name.endsWith("/")
                        ? name.substring(0, name.length() - 1) : name;
                for (String part : normalized.split("/", -1)) {
                    if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                        throw new IOException("Unsafe Horizon resource archive path.");
                    }
                }
                if (!names.add(normalized)) throw new IOException("Duplicate archive entry: " + normalized);
                File output = new File(destination, normalized);
                if (!output.getCanonicalPath().startsWith(root)) {
                    throw new IOException("Horizon resource archive path escapes staging.");
                }
                if (entry.isDirectory()) {
                    if (!output.mkdirs() && !output.isDirectory()) {
                        throw new IOException("Cannot create extracted directory.");
                    }
                } else {
                    File folder = output.getParentFile();
                    if (!folder.isDirectory() && !folder.mkdirs()) {
                        throw new IOException("Cannot create extracted resource folder.");
                    }
                    try (BufferedOutputStream stream = new BufferedOutputStream(
                            new FileOutputStream(output))) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) {
                            unpacked += read;
                            if (unpacked > MAX_UNPACKED_BYTES) {
                                throw new IOException("Horizon resource archive exceeds size limit.");
                            }
                            stream.write(buffer, 0, read);
                        }
                    }
                }
                zip.closeEntry();
            }
        }
    }

    static void verifyRequired(File directory) throws IOException {
        for (String required : new String[]{"attributes.json", "registries.json"}) {
            File file = new File(directory, required);
            if (!file.isFile() || file.length() == 0) {
                throw new IOException("Horizon archive is incomplete: " + required + " is missing.");
            }
        }
    }

    static void mergeWithoutOverwrite(File source, File destination,
                                              Set<File> created) throws IOException {
        if (source == null || destination == null
                || !destination.isDirectory()
                || !destination.getCanonicalPath().equals(destination.getAbsolutePath())) {
            throw new IOException("Horizon resource destination is invalid or uses a symbolic link.");
        }
        File[] children = source.listFiles();
        if (children == null) throw new IOException("Cannot read staged Horizon resources.");
        for (File child : children) {
            File target = new File(destination, child.getName());
            String expectedPath = new File(destination.getCanonicalFile(),
                    child.getName()).getAbsolutePath();
            if (!target.getCanonicalPath().equals(expectedPath)) {
                throw new IOException("Horizon resource destination contains a symbolic link.");
            }
            if (child.isDirectory()) {
                if (target.exists() && !target.isDirectory()) {
                    throw new IOException("Resource path conflicts with an existing file: " + child.getName());
                }
                if (!target.exists()) {
                    if (!target.mkdir()) {
                        throw new IOException("Cannot create resource directory: " + child.getName());
                    }
                    created.add(target);
                }
                mergeWithoutOverwrite(child, target, created);
            } else if (target.exists()) {
                if (!target.isFile() || !sameContent(child, target)) {
                    throw new IOException("Existing resource differs: " + child.getName());
                }
            } else {
                created.add(target);
                copy(child, target);
            }
        }
    }

    static void rollbackCreated(Set<File> created) {
        File[] paths = created.toArray(new File[0]);
        // Delete files before their parent directories.
        java.util.Arrays.sort(paths, (a, b) ->
                Integer.compare(b.getAbsolutePath().length(), a.getAbsolutePath().length()));
        for (File path : paths) {
            if (path.isDirectory()) {
                File[] children = path.listFiles();
                if (children != null && children.length != 0) continue;
            }
            //noinspection ResultOfMethodCallIgnored
            path.delete();
        }
    }

    private static boolean sameContent(File a, File b) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digestFile(digest, a).equals(digestFile(
                    MessageDigest.getInstance("SHA-256"), b));
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IOException("SHA-256 is unavailable.", error);
        }
    }

    private static String digestFile(MessageDigest digest, File file) throws IOException {
        digest.reset();
        try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        StringBuilder value = new StringBuilder();
        for (byte item : digest.digest()) value.append(String.format("%02x", item & 0xff));
        return value.toString();
    }

    private static void copy(File source, File target) throws IOException {
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             BufferedOutputStream output = new BufferedOutputStream(new FileOutputStream(target))) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            output.flush();
        }
    }

    private static void report(Handler main, ProgressCallback callback, String message) {
        if (main != null && callback != null) main.post(() -> callback.onProgress(message));
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}

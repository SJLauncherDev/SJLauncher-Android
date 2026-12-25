package com.eka.sjlauncher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;

import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class HorizonInstaller {

    private static final String TAG = "SJHorizonInstaller";

    private static final String ASSET_ARCHIVE =
            "engine-data.zip";

    private static final String MARKER =
            ".sj_horizon_resources_installed";

    private static final long MAX_UNPACKED_SIZE =
            256L * 1024L * 1024L;

    private static final int MAX_ARCHIVE_ENTRIES = 100000;

    private static final int BUFFER_SIZE = 8192;

    private HorizonInstaller() {
    }

    public interface Callback {
        void onComplete(boolean success, String message);
    }

    public interface ProgressCallback {
        void onProgress(String message);
    }

    /*
     * Compatibility method.
     */
    public static void installAsync(
            Context context,
            Callback callback
    ) {
        File destination =
                HorizonInstanceStorage.getEngineHome(context);

        installAsync(context, destination, callback);
    }

    /*
     * Existing MainActivity compatibility method.
     */
    public static void installAsync(
            Context context,
            File resourcesDirectory,
            Callback callback
    ) {
        installAsync(
                context,
                resourcesDirectory,
                callback,
                null
        );
    }

    /*
     * Installation with progress callback.
     */
    public static void installAsync(
            Context context,
            File resourcesDirectory,
            Callback callback,
            ProgressCallback progressCallback
    ) {

        if (context == null) {
            if (callback != null) {
                callback.onComplete(
                        false,
                        "Android context is unavailable."
                );
            }
            return;
        }

        final Context appContext =
                context.getApplicationContext();

        final Handler mainHandler =
                new Handler(Looper.getMainLooper());

        new Thread(() -> {

            boolean success = false;
            String message;

            try {

                reportProgress(
                        mainHandler,
                        progressCallback,
                        "Checking Horizon resources..."
                );

                if (!isInstalled(resourcesDirectory)) {

                    reportProgress(
                            mainHandler,
                            progressCallback,
                            "Preparing installation..."
                    );

                    install(
                            appContext,
                            resourcesDirectory,
                            mainHandler,
                            progressCallback
                    );

                } else {

                    Log.i(
                            TAG,
                            "Horizon resources already installed."
                    );
                }

                reportProgress(
                        mainHandler,
                        progressCallback,
                        "Verifying Horizon resources..."
                );

                if (!isInstalled(resourcesDirectory)) {
                    throw new IOException(
                            "Horizon resource verification failed."
                    );
                }

                success = true;

                message =
                        "Horizon resources are ready.";

            } catch (Exception e) {

                message = e.getMessage() == null
                        ? "Unknown installation error."
                        : e.getMessage();

                Log.e(
                        TAG,
                        "Horizon installation failed",
                        e
                );
            }

            final boolean result = success;
            final String resultMessage = message;

            mainHandler.post(() -> {

                if (callback != null) {
                    callback.onComplete(
                            result,
                            resultMessage
                    );
                }
            });

        }, "sj-horizon-installer").start();
    }

    /*
     * Old installation status check.
     */
    public static boolean isInstalled(Context context) {

        try {

            File home =
                    HorizonInstanceStorage.getEngineHome(context);

            return isInstalled(home);

        } catch (Exception e) {

            Log.e(TAG, "Installation check failed", e);

            return false;
        }
    }

    /*
     * Resource directory status check.
     */
    public static boolean isInstalled(
            Context context,
            File resourcesDirectory
    ) {
        return isInstalled(resourcesDirectory);
    }

    private static boolean isInstalled(File directory) {

        if (directory == null || !directory.isDirectory()) {
            return false;
        }

        File marker = new File(directory, MARKER);

        File attributes = new File(
                directory,
                "attributes.json"
        );

        File registries = new File(
                directory,
                "registries.json"
        );

        return marker.isFile()
                && attributes.isFile()
                && attributes.length() > 0
                && registries.isFile()
                && registries.length() > 0;
    }

    /*
     * Compatibility installation method.
     */
    public static void install(Context context)
            throws Exception {

        if (context == null) {
            throw new IOException(
                    "Android context is unavailable."
            );
        }

        HorizonInstanceStorage.prepareEngineDirectories(
                context
        );

        File engineHome =
                HorizonInstanceStorage.getEngineHome(context);

        install(context, engineHome);
    }

    /*
     * Main resource installation method.
     */
    public static void install(
            Context context,
            File resourcesDirectory
    ) throws Exception {

        install(
                context,
                resourcesDirectory,
                null,
                null
        );
    }

    /*
     * Installation implementation with progress.
     */
    private static void install(
            Context context,
            File resourcesDirectory,
            Handler handler,
            ProgressCallback progressCallback
    ) throws Exception {

        if (context == null) {
            throw new IOException(
                    "Android context is unavailable."
            );
        }

        if (resourcesDirectory == null) {
            throw new IOException(
                    "Horizon resources directory is unavailable."
            );
        }

        String deviceProblem =
                HorizonEngineSupport.deviceProblem(context);

        if (deviceProblem != null) {
            throw new IOException(deviceProblem);
        }

        HorizonInstanceStorage.prepareEngineDirectories(
                context
        );

        if (!resourcesDirectory.exists()
                && !resourcesDirectory.mkdirs()) {

            throw new IOException(
                    "Could not create Horizon resources directory."
            );
        }

        if (!resourcesDirectory.isDirectory()) {
            throw new IOException(
                    "Horizon resources path is not a directory."
            );
        }

        if (isInstalled(resourcesDirectory)) {
            Log.i(
                    TAG,
                    "Horizon resources already installed."
            );
            return;
        }

        File parent =
                resourcesDirectory.getParentFile();

        if (parent == null) {
            throw new IOException(
                    "Invalid Horizon resources directory."
            );
        }

        File temporaryDirectory = new File(
                parent,
                ".sj-horizon-resources-installing"
        );

        deleteRecursively(temporaryDirectory);

        if (!temporaryDirectory.mkdirs()
                && !temporaryDirectory.isDirectory()) {

            throw new IOException(
                    "Could not create temporary installation directory."
            );
        }

        try {

            reportProgress(
                    handler,
                    progressCallback,
                    "Extracting engine data..."
            );

            extractAsset(
                    context,
                    ASSET_ARCHIVE,
                    temporaryDirectory
            );

            reportProgress(
                    handler,
                    progressCallback,
                    "Checking extracted files..."
            );

            verifyExtractedResources(
                    temporaryDirectory
            );

            reportProgress(
                    handler,
                    progressCallback,
                    "Installing Horizon resources..."
            );

            mergeDirectory(
                    temporaryDirectory,
                    resourcesDirectory
            );

            verifyExtractedResources(
                    resourcesDirectory
            );

            File marker = new File(
                    resourcesDirectory,
                    MARKER
            );

            try (FileOutputStream output =
                         new FileOutputStream(marker)) {

                output.write(
                        "installed".getBytes("UTF-8")
                );

                output.flush();
            }

            Log.i(
                    TAG,
                    "Horizon resources installed at: "
                            + resourcesDirectory.getAbsolutePath()
            );

        } finally {

            deleteRecursively(temporaryDirectory);
        }
    }

    /*
     * Main-thread progress update.
     */
    private static void reportProgress(
            Handler handler,
            ProgressCallback callback,
            String message
    ) {

        if (handler == null || callback == null) {
            return;
        }

        handler.post(() -> callback.onProgress(message));
    }

    /*
     * Verify required resource files.
     */
    private static void verifyExtractedResources(
            File directory
    ) throws IOException {

        File attributes = new File(
                directory,
                "attributes.json"
        );

        File registries = new File(
                directory,
                "registries.json"
        );

        if (!attributes.isFile()
                || attributes.length() == 0) {

            throw new IOException(
                    "Engine data archive is incomplete: attributes.json is missing."
            );
        }

        if (!registries.isFile()
                || registries.length() == 0) {

            throw new IOException(
                    "Engine data archive is incomplete: registries.json is missing."
            );
        }
    }

    /*
     * Extract ZIP from assets.
     */
    private static void extractAsset(
            Context context,
            String assetName,
            File destination
    ) throws IOException {

        long totalBytes = 0;
        int entryCount = 0;
        java.util.Set<String> seenPaths = new java.util.HashSet<>();
        String rootPath = destination.getCanonicalPath() + File.separator;

        try (InputStream raw = context.getAssets().open(assetName);
             ZipInputStream zip = new ZipInputStream(
                     new BufferedInputStream(raw))) {
            ZipEntry entry;
            byte[] buffer = new byte[BUFFER_SIZE];

            while ((entry = zip.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > MAX_ARCHIVE_ENTRIES) {
                    throw new IOException("Engine data archive contains too many entries.");
                }

                String entryName = entry.getName();
                if (entryName == null || entryName.trim().isEmpty()
                        || entryName.startsWith("/")
                        || entryName.indexOf('\\') >= 0
                        || entryName.indexOf('\0') >= 0
                        || entryName.matches("^[A-Za-z]:.*")) {
                    throw new IOException("Invalid engine data archive entry.");
                }

                String normalizedName = entry.isDirectory()
                        && entryName.endsWith("/")
                        ? entryName.substring(0, entryName.length() - 1)
                        : entryName;
                String[] pathParts = normalizedName.split("/", -1);
                for (String part : pathParts) {
                    if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                        throw new IOException("Unsafe engine data archive path.");
                    }
                }
                if (!seenPaths.add(normalizedName)) {
                    throw new IOException(
                            "Duplicate engine data archive entry: " + normalizedName);
                }

                File outputFile = new File(destination, normalizedName);
                String outputPath = outputFile.getCanonicalPath();
                if (!outputPath.startsWith(rootPath)) {
                    throw new IOException("Unsafe path found in engine data archive.");
                }

                if (entry.isDirectory()) {
                    if (outputFile.exists() && !outputFile.isDirectory()) {
                        throw new IOException(
                                "Archive directory conflicts with an existing file.");
                    }
                    if (!outputFile.mkdirs() && !outputFile.isDirectory()) {
                        throw new IOException("Could not create directory: " + normalizedName);
                    }
                    zip.closeEntry();
                    continue;
                }

                if (outputFile.exists()) {
                    throw new IOException(
                            "Archive file conflicts with an existing path: " + normalizedName);
                }

                File parent = outputFile.getParentFile();
                if (parent != null && !parent.mkdirs() && !parent.isDirectory()) {
                    throw new IOException("Could not create engine data folder.");
                }

                try (BufferedOutputStream output = new BufferedOutputStream(
                        new FileOutputStream(outputFile))) {
                    int count;
                    while ((count = zip.read(buffer)) != -1) {
                        totalBytes += count;
                        if (totalBytes > MAX_UNPACKED_SIZE) {
                            throw new IOException(
                                    "Engine data archive exceeds the size limit.");
                        }
                        output.write(buffer, 0, count);
                    }
                    output.flush();
                }
                zip.closeEntry();
            }
        }
    }

    private static void mergeDirectory(
            File source,
            File destination
    ) throws IOException {

        File[] children = source.listFiles();

        if (children == null) {
            throw new IOException(
                    "Could not read extracted engine data."
            );
        }

        for (File child : children) {

            File target = new File(
                    destination,
                    child.getName()
            );

            if (child.isDirectory()) {

                if (!target.exists()
                        && !target.mkdirs()) {

                    throw new IOException(
                            "Could not create "
                                    + target.getName()
                    );
                }

                mergeDirectory(
                        child,
                        target
                );

            } else {

                copyFile(
                        child,
                        target
                );
            }
        }
    }

    /*
     * Copy file.
     */
    private static void copyFile(
            File source,
            File destination
    ) throws IOException {

        File parent =
                destination.getParentFile();

        if (parent != null
                && !parent.exists()
                && !parent.mkdirs()) {

            throw new IOException(
                    "Could not create destination folder."
            );
        }

        try (
                InputStream input =
                        new BufferedInputStream(
                                new FileInputStream(source)
                        );

                BufferedOutputStream output =
                        new BufferedOutputStream(
                                new FileOutputStream(destination)
                        )
        ) {

            byte[] buffer = new byte[BUFFER_SIZE];

            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }

            output.flush();
        }
    }

    /*
     * Delete temporary files and directories.
     */
    private static void deleteRecursively(File file) {

        if (file == null || !file.exists()) {
            return;
        }

        if (file.isDirectory()) {

            File[] children = file.listFiles();

            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }

        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
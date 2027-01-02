package com.eka.sjlauncher;

import android.content.Context;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Installs Components, JNA and Java runtime archives from APK assets.
 * No GitHub API or runtime download is performed on the device.
 */
public final class SJBundledAssetInstaller {

    private static final String TAG = "SJBundledAssets";
    private static final int BUFFER_SIZE = 128 * 1024;

    private SJBundledAssetInstaller() {
    }

    public static synchronized File installComponents(Context context)
            throws Exception {

        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null");
        }

        Context app = context.getApplicationContext();
        File filesDir = app.getFilesDir();
        String deviceAbi = JavaRuntimeManager.getAndroidAbi();

        File stagingRoot = new File(filesDir, ".sj-zalith-components");
        deleteRecursively(stagingRoot);
        if (!stagingRoot.mkdirs() && !stagingRoot.isDirectory()) {
            throw new java.io.IOException("Cannot create component staging directory");
        }

        File stagedComponents = new File(stagingRoot, "components");
        if (!stagedComponents.mkdirs() && !stagedComponents.isDirectory()) {
            throw new java.io.IOException("Cannot create staged components directory");
        }

        File stagedJna = new File(stagingRoot, "jna");
        try {
            File componentsManifest = new File(
                    stagedComponents, "COMPONENTS-MANIFEST.md");
            copyBundledAsset(
                    app,
                    "Components/COMPONENTS-MANIFEST.md",
                    componentsManifest);

            String[] componentAssets = {
                    "components/auth_libs/authlib-injector.jar",
                    "components/auth_libs/nide8auth.jar",
                    "components/caciocavallo/ResConfHack.jar",
                    "components/caciocavallo/cacio-androidnw-1.10-SNAPSHOT.jar",
                    "components/caciocavallo/cacio-shared-1.10-SNAPSHOT.jar",
                    "components/caciocavallo17/cacio-agent.jar",
                    "components/caciocavallo17/cacio-shared-1.19.1-SNAPSHOT.jar",
                    "components/caciocavallo17/cacio-tta-1.19.1-SNAPSHOT.jar",
                    "components/launcher/HMCLTransformerDiscoveryService-1.0.jar",
                    "components/launcher/MioLaunchWrapper.jar",
                    "components/launcher/MioLibPatcher.jar",
                    "components/launcher/forge_installer.jar",
                    "components/log4j-1.12.xml",
                    "components/log4j-1.7.xml",
                    "app_runtime/lwjgl/3.3.3/lwjgl-3.3.3-merged-modules.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-freetype.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-lwjglx.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-nanovg.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-openal.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-shaderc.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-spvc.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-stb.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-tinyfd.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-vma.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl-vulkan.jar",
                    "app_runtime/lwjgl/3.3.3/lwjgl.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-3.4.1-merged-modules.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-freetype.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-lwjglx.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-nanovg.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-openal.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-shaderc.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-spng.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-spvc.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-stb.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-tinyfd.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-vma.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl-vulkan.jar",
                    "app_runtime/lwjgl/3.4.1/lwjgl.jar"
            };

            for (String sourcePath : componentAssets) {
                String relativePath;
                if (sourcePath.startsWith("components/")) {
                    relativePath = sourcePath.substring("components/".length());
                } else {
                    relativePath = "lwjgl3/"
                            + sourcePath.substring("app_runtime/lwjgl/".length());
                }

                File stagedAsset = new File(stagedComponents, relativePath);
                copyBundledAsset(
                        app,
                        "Components/" + relativePath,
                        stagedAsset);
                verifyManifestEntry(
                        componentsManifest,
                        "app/src/main/assets/Components/" + relativePath,
                        stagedAsset);
            }

            String[] componentMetadata = {
                    "README.md",
                    "SOURCE-INFO.txt",
                    "UPSTREAM-LICENSE-GPL-3.0.txt",
                    "UPSTREAM-README_EN_US.md"
            };
            for (String filename : componentMetadata) {
                File stagedMetadata = new File(stagedComponents, filename);
                copyBundledAsset(
                        app,
                        "Components/" + filename,
                        stagedMetadata);
                verifyManifestEntry(
                        componentsManifest,
                        "app/src/main/assets/Components/" + filename,
                        stagedMetadata);
            }

            File runtimeManifest = new File(stagedJna, "RUNTIME-MANIFEST.md");
            copyBundledAsset(
                    app,
                    "Runtime/RUNTIME-MANIFEST.md",
                    runtimeManifest);

            String[] jnaVersions = {
                    "5.13.0", "5.14.0", "5.15.0", "5.16.0",
                    "5.17.0", "5.18.0", "5.19.1"
            };
            for (String version : jnaVersions) {
                String relativePath = "jna/" + version
                        + "/natives/" + deviceAbi + "/libjnidispatch.so";
                File stagedLibrary = new File(stagedJna,
                        version + "/natives/" + deviceAbi + "/libjnidispatch.so");
                copyBundledAsset(
                        app,
                        "Runtime/" + relativePath,
                        stagedLibrary);
                verifyManifestEntry(
                        runtimeManifest,
                        "app/src/main/assets/Runtime/" + relativePath,
                        stagedLibrary);
            }
            if (RuntimeCompat.findRuntimeLibrary(
                    stagedJna, "libjnidispatch.so") == null) {
                throw new java.io.IOException(
                        "Bundled JNA library does not match process ABI " + deviceAbi);
            }

            File componentsDestination = new File(filesDir, "components");
            File jnaDestination = new File(filesDir, "runtimes/jna");
            replaceDirectoriesAtomically(
                    new File[] {stagedComponents, stagedJna},
                    new File[] {componentsDestination, jnaDestination});

            Log.i(TAG, "Installed bundled Components and Runtime assets");
            return componentsDestination;
        } finally {
            deleteRecursively(stagingRoot);
        }
    }

    /**
     * Verify an extracted APK asset against its committed local-import manifest.
     * The manifest digest is an integrity baseline, not an upstream signature.
     */
    private static void verifyManifestEntry(
            File manifest, String expectedPath, File extracted) throws Exception {
        if (manifest == null || !manifest.isFile()
                || extracted == null || !extracted.isFile()) {
            throw new java.io.IOException("Asset manifest or extracted file is missing: "
                    + expectedPath);
        }

        String expectedDigest = null;
        java.util.Set<String> seen = new java.util.HashSet<>();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(
                        new FileInputStream(manifest), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")
                        || trimmed.startsWith("Source ")
                        || trimmed.startsWith("Imported ")
                        || trimmed.startsWith("Digest ")
                        || trimmed.startsWith("Manifest scope:")) {
                    continue;
                }
                String[] fields = trimmed.split("\\s+", 2);
                if (fields.length != 2
                        || !fields[0].matches("(?i)[0-9a-f]{64}")) {
                    throw new java.io.IOException(
                            "Malformed asset manifest entry for " + expectedPath);
                }

                String listedPath = fields[1].trim();
                if (listedPath.startsWith("*")) {
                    listedPath = listedPath.substring(1);
                }

                if (listedPath.isEmpty()
                        || listedPath.startsWith("/")
                        || listedPath.indexOf('\\') >= 0
                        || listedPath.matches("^[A-Za-z]:.*")) {
                    throw new java.io.IOException(
                            "Unsafe path in asset manifest: " + listedPath);
                }

                String[] pathParts = listedPath.split("/");
                for (String part : pathParts) {
                    if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                        throw new java.io.IOException(
                                "Unsafe path in asset manifest: " + listedPath);
                    }
                }

                if (!seen.add(listedPath)) {
                    throw new java.io.IOException(
                            "Duplicate path in asset manifest: " + listedPath);
                }
                if (expectedPath.equals(listedPath)) {
                    expectedDigest = fields[0].toLowerCase(Locale.ROOT);
                }
            }
        }

        if (expectedDigest == null) {
            throw new java.io.IOException(
                    "Asset is not covered by manifest: " + expectedPath);
        }
        String actualDigest = sha256File(extracted);
        if (!expectedDigest.equals(actualDigest)) {
            throw new java.io.IOException(
                    "SHA-256 mismatch for " + expectedPath
                            + ": expected " + expectedDigest
                            + ", got " + actualDigest);
        }
    }

    private static void copyBundledAsset(
            Context context,
            String assetPath,
            File destination) throws Exception {

        File parent = destination.getParentFile();
        if (parent == null
                || (!parent.exists() && !parent.mkdirs() && !parent.isDirectory())) {
            throw new java.io.IOException(
                    "Cannot create asset destination: " + destination);
        }

        try (InputStream input = context.getAssets().open(assetPath);
             OutputStream output = new BufferedOutputStream(
                     new FileOutputStream(destination), BUFFER_SIZE)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            output.flush();
        }

        if (!destination.isFile() || destination.length() <= 0) {
            throw new java.io.IOException(
                    "Bundled asset is missing or empty: " + assetPath);
        }
    }

    // ---------------------------------------------------------
    // BUNDLED RUNTIME ASSET EXTRACTION
    // ---------------------------------------------------------

    public static File loadBundledRuntimeArchives(
            Context context, int javaVersion)
            throws Exception {

        if (context == null) {
            throw new IllegalArgumentException(
                    "Context cannot be null");
        }

        if (javaVersion != 8
                && javaVersion != 17
                && javaVersion != 21
                && javaVersion != 25) {
            throw new IllegalArgumentException(
                    "Unsupported Java version: " + javaVersion);
        }

        String abi = JavaRuntimeManager.getAndroidAbi();
        String archiveName = JavaRuntimeManager.getRuntimeArchiveForAbi(javaVersion, abi);

        File cacheDirectory = new File(
                context.getApplicationContext().getFilesDir(),
                "runtimes/bundled-cache/jre-" + javaVersion + "-" + abi);

        if (verifyRuntimeCache(cacheDirectory, archiveName)) {
            Log.i(TAG, "Using verified bundled Java " + javaVersion + " runtime");
            return cacheDirectory;
        }

        deleteRecursively(cacheDirectory);
        if (!cacheDirectory.mkdirs() && !cacheDirectory.isDirectory()) {
            throw new java.io.IOException("Cannot create bundled runtime cache");
        }

        String assetDirectory = "Runtime/jre-" + javaVersion + "/";
        String[] runtimeFiles = {
                "universal.tar.xz",
                archiveName,
                "version",
                "SHA256SUMS"
        };

        try {
            for (String filename : runtimeFiles) {
                copyBundledAsset(
                        context,
                        assetDirectory + filename,
                        new File(cacheDirectory, filename));
            }

            if (!verifyRuntimeCache(cacheDirectory, archiveName)) {
                throw new java.io.IOException(
                        "Bundled Java " + javaVersion
                                + " runtime checksum verification failed");
            }
            Log.i(TAG, "Bundled Java " + javaVersion
                    + " runtime assets copied and verified");
            return cacheDirectory;
        } catch (Exception error) {
            deleteRecursively(cacheDirectory);
            throw error;
        }
    }

    private static boolean verifyRuntimeCache(
            File directory, String architectureArchive) throws Exception {
        if (directory == null || !directory.isDirectory()) {
            return false;
        }

        File sums = new File(directory, "SHA256SUMS");
        if (!sums.isFile()) {
            return false;
        }

        java.util.Set<String> required = new java.util.HashSet<>();
        required.add("universal.tar.xz");
        required.add(architectureArchive);
        java.util.Set<String> seen = new java.util.HashSet<>();

        if (architectureArchive == null
                || !("bin-arm.tar.xz".equals(architectureArchive)
                || "bin-arm64.tar.xz".equals(architectureArchive)
                || "bin-x86.tar.xz".equals(architectureArchive)
                || "bin-x86_64.tar.xz".equals(architectureArchive))) {
            return false;
        }

        try (java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(
                        new FileInputStream(sums), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }

                String[] fields = trimmed.split("\\s+", 2);
                if (fields.length != 2
                        || !fields[0].matches("(?i)[0-9a-f]{64}")) {
                    return false;
                }

                String name = fields[1].trim();
                if (name.startsWith("*")) {
                    name = name.substring(1);
                }
                // sha256sum commonly emits paths as "./filename". Accept
                // that standard prefix while keeping the accepted asset names
                // strictly allow-listed below.
                while (name.startsWith("./")) {
                    name = name.substring(2);
                }
                boolean supportedArchive = "universal.tar.xz".equals(name)
                        || "bin-arm.tar.xz".equals(name)
                        || "bin-arm64.tar.xz".equals(name)
                        || "bin-x86.tar.xz".equals(name)
                        || "bin-x86_64.tar.xz".equals(name);
                if (!supportedArchive || !seen.add(name)) {
                    return false;
                }

                // The APK cache intentionally contains only the universal
                // archive and the selected ABI archive. Validate manifest
                // syntax for every row, but hash-check the required files.
                if (required.contains(name)) {
                    File archive = new File(directory, name);
                    if (!archive.isFile()
                            || archive.length() <= 0
                            || !fields[0].equalsIgnoreCase(sha256File(archive))) {
                        return false;
                    }
                    required.remove(name);
                }
            }
        }

        return required.isEmpty();
    }

    private static String sha256File(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new BufferedInputStream(
                new FileInputStream(file), BUFFER_SIZE)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int count;
            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }
        return toHex(digest.digest());
    }

    /**
     * Publish Components and JNA together, restoring both old trees on failure.
     */
    private static void replaceDirectoriesAtomically(
            File[] stagedDirectories, File[] destinations) throws Exception {
        if (stagedDirectories == null || destinations == null
                || stagedDirectories.length == 0
                || stagedDirectories.length != destinations.length) {
            throw new IllegalArgumentException("Invalid directory transaction");
        }

        File[] backups = new File[destinations.length];
        boolean[] backedUp = new boolean[destinations.length];
        boolean[] installed = new boolean[destinations.length];

        for (int i = 0; i < destinations.length; i++) {
            File staged = stagedDirectories[i];
            File destination = destinations[i];
            if (staged == null || !staged.isDirectory() || destination == null
                    || (destination.exists() && !destination.isDirectory())) {
                throw new java.io.IOException("Invalid staged or destination directory");
            }
            File parent = destination.getParentFile();
            if (parent == null
                    || (!parent.exists() && !parent.mkdirs() && !parent.isDirectory())) {
                throw new java.io.IOException("Cannot create destination parent");
            }
            backups[i] = new File(parent, destination.getName() + ".backup");

            // Recover an interrupted previous install before starting a new
            // transaction. If the destination is missing, the backup is the
            // last known-good installation and must be restored. If both
            // exist, the destination was already published; the stale backup
            // can be removed safely before proceeding.
            if (backups[i].exists()) {
                if (!destination.exists()) {
                    if (!backups[i].renameTo(destination)) {
                        throw new java.io.IOException(
                                "Cannot restore interrupted installation backup: "
                                        + backups[i]);
                    }
                } else if (!deleteRecursivelyChecked(backups[i])) {
                    throw new java.io.IOException(
                            "Cannot clear stale installation backup: " + backups[i]);
                }
            }

        }

        try {
            for (int i = 0; i < destinations.length; i++) {
                if (destinations[i].exists()) {
                    if (!destinations[i].renameTo(backups[i])) {
                        throw new java.io.IOException(
                                "Cannot back up destination: " + destinations[i]);
                    }
                    backedUp[i] = true;
                }
            }
            for (int i = 0; i < destinations.length; i++) {
                if (!stagedDirectories[i].renameTo(destinations[i])) {
                    throw new java.io.IOException(
                            "Cannot install staged directory: " + destinations[i]);
                }
                installed[i] = true;
            }
        } catch (Exception failure) {
            for (int i = destinations.length - 1; i >= 0; i--) {
                if (installed[i] && !deleteRecursivelyChecked(destinations[i])) {
                    failure.addSuppressed(new java.io.IOException(
                            "Cannot remove incomplete destination: " + destinations[i]));
                }
                if (backedUp[i] && backups[i].exists()
                        && !backups[i].renameTo(destinations[i])) {
                    failure.addSuppressed(new java.io.IOException(
                            "Cannot restore previous destination: " + destinations[i]));
                }
            }
            throw failure;
        }

        for (File backup : backups) {
            if (backup.exists() && !deleteRecursivelyChecked(backup)) {
                Log.w(TAG, "Installed successfully but could not remove backup: " + backup);
            }
        }
    }

    private static boolean deleteRecursivelyChecked(File file) {
        if (file == null || !file.exists()) {
            return true;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                if (!deleteRecursivelyChecked(child)) {
                    return false;
                }
            }
        }
        return file.delete() || !file.exists();
    }

    // UTILITIES
    // ---------------------------------------------------------

    private static String toHex(byte[] bytes) {

        StringBuilder result =
                new StringBuilder(bytes.length * 2);

        for (byte value : bytes) {

            result.append(
                    String.format(
                            Locale.US,
                            "%02x",
                            value & 0xff));
        }

        return result.toString();
    }

    private static void deleteRecursively(File file) {

        if (file == null || !file.exists()) {
            return;
        }

        File[] children = file.listFiles();

        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }

        if (!file.delete() && file.exists()) {
            Log.w(TAG,
                    "Cannot delete temporary path: " + file);
        }
    }
}

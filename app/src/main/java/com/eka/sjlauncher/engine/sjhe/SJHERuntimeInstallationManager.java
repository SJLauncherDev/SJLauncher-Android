package com.eka.sjlauncher.engine.sjhe;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/**
 * Installs a staged, manifest-described Horizon runtime into the SJHE runtime
 * directory. Archive extraction and network download are deliberately outside
 * this class; callers must stage files before invoking install().
 *
 * Installation is non-destructive: an existing destination is never replaced.
 * SHA-256 consistency is checked before and after copying. A matching manifest
 * is still untrusted and never authorizes native launch.
 */
public final class SJHERuntimeInstallationManager {
    public enum Status {
        INSTALLED_CHECKSUMS_MATCHED_UNTRUSTED,
        SOURCE_INVALID,
        DESTINATION_INVALID,
        DESTINATION_ALREADY_EXISTS,
        INSTALL_FAILED
    }

    public static final class Result {
        private final Status status;
        private final SJHERuntimeManifestValidator.Result validation;

        private Result(Status status,
                       SJHERuntimeManifestValidator.Result validation) {
            this.status = status;
            this.validation = validation;
        }

        public Status getStatus() { return status; }
        public SJHERuntimeManifestValidator.Result getValidation() {
            return validation;
        }
        public boolean isInstalled() {
            return status == Status.INSTALLED_CHECKSUMS_MATCHED_UNTRUSTED;
        }
        public boolean isNativeLaunchAllowed() { return false; }
    }

    private static final int BUFFER_SIZE = 8192;

    private SJHERuntimeInstallationManager() { }

    /**
     * Copies a staged version/ABI directory into:
     * runtimeRoot/horizon/<version>/<abi>
     */
    public static Result install(File stagedDirectory, File runtimeRoot,
                                 String version, String abi) {
        String cleanVersion = clean(version);
        String cleanAbi = clean(abi);
        if (stagedDirectory == null || cleanVersion == null || cleanAbi == null) {
            return result(Status.SOURCE_INVALID, null);
        }
        if (SJHEVersionProfileRegistry.find(cleanVersion) == null
                || !SJHEAbiSelector.isSupported(cleanAbi)
                || !stagedDirectory.isDirectory() || !stagedDirectory.canRead()) {
            return result(Status.SOURCE_INVALID, null);
        }

        SJHERuntimeManifestValidator.Result sourceValidation =
                SJHERuntimeManifestValidator.validate(
                        stagedDirectory, cleanVersion, cleanAbi);
        if (!sourceValidation.areChecksumsMatched()) {
            return result(Status.SOURCE_INVALID, sourceValidation);
        }

        if (runtimeRoot == null || !runtimeRoot.isDirectory()
                || !runtimeRoot.canRead() || !runtimeRoot.canWrite()) {
            return result(Status.DESTINATION_INVALID, sourceValidation);
        }

        File horizonRoot = new File(runtimeRoot, "horizon");
        File versionRoot = new File(horizonRoot, cleanVersion);
        File destination = new File(versionRoot, cleanAbi);
        if (!isChildOf(runtimeRoot, destination)) {
            return result(Status.DESTINATION_INVALID, sourceValidation);
        }
        if (destination.exists()) {
            return result(Status.DESTINATION_ALREADY_EXISTS, sourceValidation);
        }

        File temporary = new File(versionRoot,
                cleanAbi + ".installing-" + Long.toHexString(System.nanoTime()));
        try {
            if (!versionRoot.isDirectory() && !versionRoot.mkdirs()) {
                return result(Status.INSTALL_FAILED, sourceValidation);
            }
            if (!temporary.mkdir()) {
                return result(Status.INSTALL_FAILED, sourceValidation);
            }

            Properties manifest = loadManifest(stagedDirectory);
            int count = Integer.parseInt(manifest.getProperty("files.count"));
            copyFile(new File(stagedDirectory, "profile.properties"),
                    new File(temporary, "profile.properties"));
            for (int i = 0; i < count; i++) {
                String relative = manifest.getProperty("files." + i + ".path");
                File source = new File(stagedDirectory, relative);
                File target = new File(temporary, relative);
                if (!isChildOf(stagedDirectory, source)
                        || !isChildOf(temporary, target)) {
                    deleteRecursively(temporary);
                    return result(Status.SOURCE_INVALID, sourceValidation);
                }
                File parent = target.getParentFile();
                if (!parent.isDirectory() && !parent.mkdirs()) {
                    deleteRecursively(temporary);
                    return result(Status.INSTALL_FAILED, sourceValidation);
                }
                copyFile(source, target);
            }

            SJHERuntimeManifestValidator.Result copiedValidation =
                    SJHERuntimeManifestValidator.validate(
                            temporary, cleanVersion, cleanAbi);
            if (!copiedValidation.areChecksumsMatched()) {
                deleteRecursively(temporary);
                return result(Status.INSTALL_FAILED, copiedValidation);
            }

            // Rename within the same parent directory to publish atomically.
            if (!temporary.renameTo(destination)) {
                deleteRecursively(temporary);
                return result(Status.INSTALL_FAILED, copiedValidation);
            }
            return result(Status.INSTALLED_CHECKSUMS_MATCHED_UNTRUSTED,
                    copiedValidation);
        } catch (IOException | RuntimeException error) {
            deleteRecursively(temporary);
            return result(Status.INSTALL_FAILED, sourceValidation);
        }
    }

    private static Properties loadManifest(File directory) throws IOException {
        Properties properties = new Properties();
        FileInputStream input = new FileInputStream(
                new File(directory, "profile.properties"));
        try {
            properties.load(input);
        } finally {
            input.close();
        }
        return properties;
    }

    private static void copyFile(File source, File destination) throws IOException {
        FileInputStream input = new FileInputStream(source);
        try {
            FileOutputStream output = new FileOutputStream(destination);
            try {
                byte[] buffer = new byte[BUFFER_SIZE];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
                output.flush();
                output.getFD().sync();
            } finally {
                output.close();
            }
        } finally {
            input.close();
        }
    }

    private static boolean isChildOf(File root, File candidate) {
        try {
            String rootPath = root.getCanonicalPath() + File.separator;
            return candidate.getCanonicalPath().startsWith(rootPath);
        } catch (IOException error) {
            return false;
        }
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) deleteRecursively(child);
        }
        file.delete();
    }

    private static Result result(Status status,
                                 SJHERuntimeManifestValidator.Result validation) {
        return new Result(status, validation);
    }

    private static String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}

package com.eka.sjlauncher.engine.sjhe;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

/**
 * Checks the integrity claims in a Horizon profile.properties manifest.
 *
 * Manifest format (UTF-8 Java properties):
 * schema=1
 * version=26.3
 * abi=arm64-v8a
 * files.count=1
 * files.0.path=lib/example.so
 * files.0.sha256=<64 lowercase/uppercase hex characters>
 *
 * A matching digest only proves consistency with this manifest. It does not
 * authenticate the manifest or approve a native runtime for launch.
 */
public final class SJHERuntimeManifestValidator {

    public enum Status {
        CHECKSUMS_MATCHED_UNTRUSTED,
        PROFILE_METADATA_ONLY,
        INVALID_RUNTIME_DIRECTORY,
        MANIFEST_MISSING,
        INVALID_MANIFEST,
        VERSION_MISMATCH,
        ABI_MISMATCH,
        INVALID_FILE_ENTRY,
        FILE_MISSING,
        CHECKSUM_MISMATCH,
        IO_ERROR
    }

    public static final class Result {
        private final Status status;
        private final int checkedFiles;

        private Result(Status status, int checkedFiles) {
            this.status = status;
            this.checkedFiles = checkedFiles;
        }

        public Status getStatus() { return status; }
        public int getCheckedFiles() { return checkedFiles; }
        public boolean areChecksumsMatched() {
            return status == Status.CHECKSUMS_MATCHED_UNTRUSTED;
        }
        public boolean isLaunchApproved() { return false; }
    }

    private static final int MAX_FILES = 128;
    private static final int BUFFER_SIZE = 8192;

    private SJHERuntimeManifestValidator() { }

    public static Result validate(File runtimeDirectory,
                                  String expectedVersion, String expectedAbi) {
        if (runtimeDirectory == null || !runtimeDirectory.isDirectory()
                || !runtimeDirectory.canRead()) {
            return result(Status.INVALID_RUNTIME_DIRECTORY, 0);
        }

        File manifest = new File(runtimeDirectory, "profile.properties");
        if (!isChildOf(runtimeDirectory, manifest)) {
            return result(Status.INVALID_MANIFEST, 0);
        }
        if (!manifest.isFile() || !manifest.canRead()) {
            return result(Status.MANIFEST_MISSING, 0);
        }

        Properties properties = new Properties();
        FileInputStream input = null;
        try {
            input = new FileInputStream(manifest);
            properties.load(input);
        } catch (IOException error) {
            return result(Status.IO_ERROR, 0);
        } finally {
            if (input != null) {
                try { input.close(); } catch (IOException ignored) { }
            }
        }

        if (!"1".equals(properties.getProperty("schema"))) {
            return result(Status.INVALID_MANIFEST, 0);
        }
        if (expectedVersion == null
                || !expectedVersion.equals(properties.getProperty("version"))) {
            return result(Status.VERSION_MISMATCH, 0);
        }
        if (expectedAbi == null || !expectedAbi.equals(properties.getProperty("abi"))) {
            return result(Status.ABI_MISMATCH, 0);
        }

        int count;
        try {
            count = Integer.parseInt(properties.getProperty("files.count", ""));
        } catch (NumberFormatException error) {
            return result(Status.INVALID_MANIFEST, 0);
        }
        if (count < 0 || count > MAX_FILES) {
            return result(Status.INVALID_MANIFEST, 0);
        }
        // A zero-entry profile describes a supported ABI/version slot only.
        // It is not evidence that a native payload is installed or trusted.
        if (count == 0) {
            return result(Status.PROFILE_METADATA_ONLY, 0);
        }

        Set<String> paths = new HashSet<>();
        int checked = 0;
        for (int i = 0; i < count; i++) {
            String prefix = "files." + i + ".";
            String relativePath = properties.getProperty(prefix + "path");
            String expectedDigest = properties.getProperty(prefix + "sha256");
            if (!isSafeRelativePath(relativePath) || !isSha256(expectedDigest)
                    || !paths.add(relativePath)) {
                return result(Status.INVALID_FILE_ENTRY, checked);
            }

            File payload = new File(runtimeDirectory, relativePath);
            if (!isChildOf(runtimeDirectory, payload)) {
                return result(Status.INVALID_FILE_ENTRY, checked);
            }
            if (!payload.isFile() || !payload.canRead()) {
                return result(Status.FILE_MISSING, checked);
            }

            try {
                String actualDigest = sha256(payload);
                if (!actualDigest.equalsIgnoreCase(expectedDigest)) {
                    return result(Status.CHECKSUM_MISMATCH, checked);
                }
            } catch (IOException error) {
                return result(Status.IO_ERROR, checked);
            }
            checked++;
        }

        return result(Status.CHECKSUMS_MATCHED_UNTRUSTED, checked);
    }

    private static boolean isSafeRelativePath(String path) {
        if (path == null || path.trim().isEmpty() || path.startsWith("/")
                || path.startsWith("\\") || path.indexOf('\\') >= 0
                || path.indexOf(':') >= 0) {
            return false;
        }
        String[] parts = path.split("/", -1);
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return false;
        }
        return true;
    }

    private static boolean isSha256(String digest) {
        if (digest == null || digest.length() != 64) return false;
        for (int i = 0; i < digest.length(); i++) {
            char c = digest.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F'))) return false;
        }
        return true;
    }

    private static boolean isChildOf(File root, File candidate) {
        try {
            String rootPath = root.getCanonicalPath() + File.separator;
            return candidate.getCanonicalPath().startsWith(rootPath);
        } catch (IOException error) {
            return false;
        }
    }

    private static String sha256(File file) throws IOException {
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }

        FileInputStream stream = new FileInputStream(file);
        try {
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        } finally {
            stream.close();
        }

        StringBuilder hex = new StringBuilder(64);
        for (byte value : digest.digest()) {
            hex.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        }
        return hex.toString();
    }

    private static Result result(Status status, int checked) {
        return new Result(status, checked);
    }
}

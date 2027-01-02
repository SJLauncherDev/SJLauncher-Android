package com.eka.sjlauncher.engine.sjhe;

import java.io.File;

/**
 * Resolves an exact Horizon version and Android ABI to its expected native
 * runtime location. It never treats a Java JRE as a Horizon native runtime.
 *
 * Expected on-device layout:
 *   <runtimeRoot>/horizon/<version>/<abi>/profile.properties
 *
 * The profile marker is intentionally required before a runtime is considered
 * present. Validation and launch approval remain separate policy gates.
 */
public final class SJHERuntimeCompatibilityResolver {

    public enum Status {
        READY_FOR_VALIDATION,
        RUNTIME_NOT_INSTALLED,
        PROFILE_METADATA_ONLY,
        INVALID_PROFILE_MANIFEST,
        UNSUPPORTED_VERSION,
        UNSUPPORTED_ABI,
        INVALID_RUNTIME_ROOT
    }

    public static final class Resolution {
        private final Status status;
        private final String version;
        private final String abi;
        private final File runtimeDirectory;
        private final File profileMarker;

        private Resolution(Status status, String version, String abi,
                           File runtimeDirectory, File profileMarker) {
            this.status = status;
            this.version = version;
            this.abi = abi;
            this.runtimeDirectory = runtimeDirectory;
            this.profileMarker = profileMarker;
        }

        public Status getStatus() { return status; }
        public String getVersion() { return version; }
        public String getAbi() { return abi; }
        public File getRuntimeDirectory() { return runtimeDirectory; }
        public File getProfileMarker() { return profileMarker; }
        public boolean isRuntimePresent() {
            return status == Status.READY_FOR_VALIDATION;
        }
    }

    private SJHERuntimeCompatibilityResolver() { }

    public static Resolution resolve(File runtimeRoot, String version, String abi) {
        String cleanVersion = clean(version);
        String cleanAbi = clean(abi);

        if (SJHEVersionProfileRegistry.find(cleanVersion) == null) {
            return result(Status.UNSUPPORTED_VERSION, cleanVersion, cleanAbi, null, null);
        }

        if (!isSupportedAbi(cleanAbi)) {
            return result(Status.UNSUPPORTED_ABI, cleanVersion, cleanAbi, null, null);
        }

        if (runtimeRoot == null || !runtimeRoot.isDirectory()
                || !runtimeRoot.canRead()) {
            return result(Status.INVALID_RUNTIME_ROOT, cleanVersion, cleanAbi, null, null);
        }

        File versionDirectory = new File(new File(
                new File(runtimeRoot, "horizon"), cleanVersion), cleanAbi);
        File marker = new File(versionDirectory, "profile.properties");

        if (!isChildOf(runtimeRoot, versionDirectory)) {
            return result(Status.INVALID_RUNTIME_ROOT, cleanVersion, cleanAbi, null, null);
        }

        if (!versionDirectory.isDirectory() || !marker.isFile() || !marker.canRead()) {
            return result(Status.RUNTIME_NOT_INSTALLED, cleanVersion, cleanAbi,
                    versionDirectory, marker);
        }

        SJHERuntimeManifestValidator.Result validation =
                SJHERuntimeManifestValidator.validate(versionDirectory, cleanVersion, cleanAbi);
        if (validation.getStatus()
                == SJHERuntimeManifestValidator.Status.PROFILE_METADATA_ONLY) {
            return result(Status.PROFILE_METADATA_ONLY, cleanVersion, cleanAbi,
                    versionDirectory, marker);
        }
        if (validation.getStatus()
                != SJHERuntimeManifestValidator.Status.CHECKSUMS_MATCHED_UNTRUSTED) {
            return result(Status.INVALID_PROFILE_MANIFEST, cleanVersion, cleanAbi,
                    versionDirectory, marker);
        }

        return result(Status.READY_FOR_VALIDATION, cleanVersion, cleanAbi,
                versionDirectory, marker);
    }

    private static boolean isSupportedAbi(String abi) {
        return "arm64-v8a".equals(abi) || "armeabi-v7a".equals(abi)
                || "x86".equals(abi) || "x86_64".equals(abi);
    }

    private static boolean isChildOf(File root, File candidate) {
        try {
            String rootPath = root.getCanonicalPath() + File.separator;
            return candidate.getCanonicalPath().startsWith(rootPath);
        } catch (java.io.IOException error) {
            return false;
        }
    }

    private static Resolution result(Status status, String version, String abi,
                                     File directory, File marker) {
        return new Resolution(status, version, abi, directory, marker);
    }

    private static String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}

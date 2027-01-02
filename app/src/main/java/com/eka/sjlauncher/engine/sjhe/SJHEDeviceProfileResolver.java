package com.eka.sjlauncher.engine.sjhe;

import java.io.File;

/**
 * Combines Android ABI selection with exact Horizon runtime profile resolution.
 * This class reports profile state only; it never authorizes native launch.
 */
public final class SJHEDeviceProfileResolver {
    public enum Status {
        NO_COMPATIBLE_DEVICE_ABI,
        PROFILE_RESOLVED
    }

    public static final class Result {
        private final Status status;
        private final String version;
        private final String abi;
        private final SJHERuntimeCompatibilityResolver.Resolution runtimeResolution;

        private Result(Status status, String version, String abi,
                       SJHERuntimeCompatibilityResolver.Resolution runtimeResolution) {
            this.status = status;
            this.version = version;
            this.abi = abi;
            this.runtimeResolution = runtimeResolution;
        }

        public Status getStatus() { return status; }
        public String getVersion() { return version; }
        public String getAbi() { return abi; }
        public SJHERuntimeCompatibilityResolver.Resolution getRuntimeResolution() {
            return runtimeResolution;
        }

        /** True only when a compatible ABI and exact profile were resolved. */
        public boolean hasResolvedProfile() {
            return status == Status.PROFILE_RESOLVED
                    && runtimeResolution != null;
        }

        /** Metadata or checksum presence alone never enables native launch. */
        public boolean isNativeLaunchAllowed() {
            return false;
        }
    }

    private SJHEDeviceProfileResolver() { }

    public static Result resolve(File runtimeRoot, String horizonVersion,
                                 String[] deviceAbis) {
        String selectedAbi = SJHEAbiSelector.selectFirstSupported(deviceAbis);
        if (selectedAbi == null) {
            return new Result(Status.NO_COMPATIBLE_DEVICE_ABI,
                    clean(horizonVersion), null, null);
        }

        SJHERuntimeCompatibilityResolver.Resolution runtime =
                SJHERuntimeCompatibilityResolver.resolve(
                        runtimeRoot, horizonVersion, selectedAbi);
        return new Result(Status.PROFILE_RESOLVED, runtime.getVersion(),
                selectedAbi, runtime);
    }

    private static String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}

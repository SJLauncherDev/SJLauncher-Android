package com.eka.sjlauncher.engine.sjhe;

import java.util.Locale;

/**
 * Central backend-selection policy for SJ Horizon Engine.
 *
 * The native backend stays disabled until a packaged Android runtime, JNI
 * contract, renderer path and exact Minecraft profile have passed validation.
 */
public final class SJHEBackendPolicy {

    public enum Backend { NATIVE_HORIZON, JAVA }

    public enum NativeStatus {
        READY, HOST_UNAVAILABLE, LIBRARY_MISSING, RUNTIME_MISSING,
        VERSION_UNSUPPORTED, GRAPHICS_UNSUPPORTED
    }

    private SJHEBackendPolicy() { }

    /** Unknown or null status always selects the established Java backend. */
    public static Backend select(NativeStatus nativeStatus) {
        return nativeStatus == NativeStatus.READY ? Backend.NATIVE_HORIZON : Backend.JAVA;
    }

    /**
     * No native Minecraft profile is enabled yet. Add an exact version/loader
     * only after the corresponding Horizon runtime and launch path are tested.
     */
    public static boolean supportsNativeProfile(String minecraftVersion, String loader) {
        if (minecraftVersion == null || minecraftVersion.trim().isEmpty()) return false;
        String normalizedLoader = loader == null ? "vanilla"
                : loader.trim().toLowerCase(Locale.ROOT);
        return false;
    }
}

package com.eka.sjlauncher.engine.sjhe;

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
     * Native support is exact-version allowlisted. A known target is not
     * launchable until its runtime, JNI, renderer and launch gates are validated.
     */
    public static boolean supportsNativeProfile(String minecraftVersion, String loader) {
        SJHEVersionProfileRegistry.Profile profile =
                SJHEVersionProfileRegistry.find(minecraftVersion);
        return profile != null && profile.isNativeLaunchEnabled();
    }
}

package com.eka.sjlauncher.engine.sjhe;

import java.util.Locale;

/**
 * Central backend-selection policy for SJ Horizon Engine.
 *
 * Native Horizon is selected only when the Android host, packaged native
 * library, runtime payload, and requested Minecraft profile have all been
 * validated by their respective adapters. Until then, the Java backend
 * remains the safe default.
 *
 * This class deliberately does not load native libraries or start activities.
 * Those operations belong to the concrete backend implementations.
 */
public final class SJHEBackendPolicy {

    public enum Backend {
        NATIVE_HORIZON,
        JAVA
    }

    public enum NativeStatus {
        READY,
        HOST_UNAVAILABLE,
        LIBRARY_MISSING,
        RUNTIME_MISSING,
        VERSION_UNSUPPORTED,
        GRAPHICS_UNSUPPORTED
    }

    private SJHEBackendPolicy() {
    }

    /**
     * Chooses Native Horizon only when every native prerequisite is ready.
     * A null status is treated as unavailable, never as ready.
     */
    public static Backend select(NativeStatus nativeStatus) {
        return nativeStatus == NativeStatus.READY
                ? Backend.NATIVE_HORIZON
                : Backend.JAVA;
    }

    /**
     * Horizon compatibility is intentionally conservative. This initial
     * adapter accepts only the explicitly declared Vanilla profile for 26.3.
     * Future versions/loaders must be added after upstream validation.
     */
    public static boolean supportsNativeProfile(
            String minecraftVersion,
            String loader
    ) {
        if (minecraftVersion == null
                || !"26.3".equals(minecraftVersion.trim())) {
            return false;
        }

        String normalizedLoader = loader == null
                ? ""
                : loader.trim().toLowerCase(Locale.ROOT);

        return normalizedLoader.isEmpty()
                || "vanilla".equals(normalizedLoader);
    }
}

package com.eka.sjlauncher.engine.sjhe;

/**
 * Optional loader for the Starling v0.9.0 metadata bridge.
 *
 * The bridge currently exports a C ABI, not JNI entry points. This class only
 * loads the shared object and reports availability; it deliberately does not
 * claim that protocol packets, sessions, worlds or rendering are implemented.
 */
public final class SJHEStarlingNativeBridge {
    private static final String LIBRARY_NAME = "sjhe_starling_bridge";
    private static final boolean AVAILABLE = loadLibrary();

    private SJHEStarlingNativeBridge() { }

    private static boolean loadLibrary() {
        try {
            System.loadLibrary(LIBRARY_NAME);
            return true;
        } catch (UnsatisfiedLinkError | SecurityException error) {
            return false;
        }
    }

    /** True only when Android successfully loaded the optional native library. */
    public static boolean isAvailable() {
        return AVAILABLE;
    }

    /** Human-readable status suitable for diagnostics. */
    public static String getStatus() {
        return AVAILABLE
                ? "Starling 26.3 native metadata bridge loaded; gameplay integration pending."
                : "Starling 26.3 native metadata bridge not packaged or unavailable.";
    }
}

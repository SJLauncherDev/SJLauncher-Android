package com.eka.sjlauncher.engine.sjhe;

/**
 * Optional JNI metadata bridge for the pinned Starling v0.9.0 / Minecraft 26.3 source.
 *
 * This exposes version identity only. Packet codecs, sessions, worlds, gameplay
 * and rendering are not implemented by this bridge.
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

    private static native int nativeAbiVersion();
    private static native int nativeProtocolVersion();
    private static native int nativeDataVersion();

    /** True when the optional shared library was loaded by Android. */
    public static boolean isAvailable() {
        return AVAILABLE;
    }

    /** True only when the JNI symbols and pinned Starling metadata validate. */
    public static boolean isMetadataValid() {
        if (!AVAILABLE) return false;
        try {
            return nativeAbiVersion() == 1
                    && nativeProtocolVersion() == 777
                    && nativeDataVersion() == 5023;
        } catch (UnsatisfiedLinkError | SecurityException error) {
            return false;
        }
    }

    public static int getProtocolVersion() {
        if (!isMetadataValid()) return -1;
        try {
            return nativeProtocolVersion();
        } catch (UnsatisfiedLinkError | SecurityException error) {
            return -1;
        }
    }

    public static int getDataVersion() {
        if (!isMetadataValid()) return -1;
        try {
            return nativeDataVersion();
        } catch (UnsatisfiedLinkError | SecurityException error) {
            return -1;
        }
    }

    /** Diagnostic status; does not imply gameplay protocol support. */
    public static String getStatus() {
        if (!AVAILABLE) {
            return "Starling 26.3 native metadata bridge not packaged or unavailable.";
        }
        if (!isMetadataValid()) {
            return "Starling native library loaded, but JNI metadata validation failed.";
        }
        return "Starling 26.3 metadata validated (protocol 777, data 5023); gameplay integration pending.";
    }
}

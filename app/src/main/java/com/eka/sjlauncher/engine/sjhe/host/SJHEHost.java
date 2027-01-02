package com.eka.sjlauncher.engine.sjhe.host;

public final class SJHEHost {
    public static final int STATUS_OK = 0;
    public static final int STATUS_LIBRARY_NOT_LOADED = -1000;
    public static final int STATE_UNINITIALIZED = 0;
    public static final int STATE_INITIALIZED = 1;
    public static final int STATE_SHUTDOWN = 2;
    public static final int STATE_UNAVAILABLE = -1;

    private static volatile boolean loaded;
    private static volatile String loadError;

    private SJHEHost() {}

    /** Loads the core dependency before the host library. Does not initialize the engine. */
    public static synchronized boolean load() {
        if (loaded) return true;
        try {
            System.loadLibrary("sjhe_core");
            System.loadLibrary("sjhe_host");
            loaded = true;
            loadError = null;
            return true;
        } catch (LinkageError error) {
            loaded = false;
            loadError = error.getClass().getSimpleName() + ": " + String.valueOf(error.getMessage());
            return false;
        } catch (SecurityException error) {
            loaded = false;
            loadError = error.getClass().getSimpleName() + ": " + String.valueOf(error.getMessage());
            return false;
        }
    }

    /** Initializes the native host only after an explicit caller request. */
    public static int initialize() {
        return load() ? nativeInitialize() : STATUS_LIBRARY_NOT_LOADED;
    }

    /** Shuts down the host without loading libraries as a side effect. */
    public static int shutdown() {
        return loaded ? nativeShutdown() : STATUS_LIBRARY_NOT_LOADED;
    }

    public static int getState() {
        return loaded ? nativeGetState() : STATE_UNAVAILABLE;
    }

    public static int getHostAbiVersion() {
        return loaded ? nativeGetHostAbiVersion() : 0;
    }

    public static int getCoreAbiVersion() {
        return loaded ? nativeGetCoreAbiVersion() : 0;
    }

    public static String getLoadError() {
        return loadError;
    }

    private static native int nativeInitialize();
    private static native int nativeShutdown();
    private static native int nativeGetState();
    private static native int nativeGetHostAbiVersion();
    private static native int nativeGetCoreAbiVersion();
}

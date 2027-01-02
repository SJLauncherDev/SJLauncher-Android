package com.eka.sjlauncher.engine.sjhe;

/**
 * Coordinates SJHE module initialization after an explicit caller request.
 * Capability values must come from a real Android/platform probe.
 */
public final class SJHERuntimeCoordinator {
    public static final int STATUS_OK = 0;
    public static final int STATUS_INVALID_ARGUMENT = 1;
    public static final int STATUS_INVALID_STATE = 2;
    public static final int STATUS_RUNTIME_ERROR = 3;
    public static final int STATUS_PLATFORM_ERROR = 4;
    public static final int STATUS_RENDERER_ERROR = 5;
    public static final int STATUS_EXEC_ERROR = 6;
    public static final int STATUS_ROLLBACK_ERROR = 7;

    public static final int STATE_STOPPED = 0;
    public static final int STATE_STARTING = 1;
    public static final int STATE_RUNNING = 2;
    public static final int STATE_STOPPING = 3;
    public static final int STATE_FAILED = 4;

    private SJHERuntimeCoordinator() {}

    /** Loads the host dependency graph and initializes modules in dependency order. */
    public static int start(Config config) {
        if (config == null || config.gameVersion == null || config.gameVersion.isEmpty()) {
            return STATUS_INVALID_ARGUMENT;
        }
        if (!SJHEHostBridge.ensureLoaded()) return STATUS_INVALID_STATE;
        return nativeStart(config.gameVersion, config.androidApiLevel,
                config.vulkanAvailable ? 1 : 0, config.vulkanApiVersion,
                config.openGlesAvailable ? 1 : 0, config.openGlesMajor,
                config.openGlesMinor, config.eglAvailable ? 1 : 0,
                config.nativeWindowAvailable ? 1 : 0, config.requestedBackend,
                config.compatibilityAvailable ? 1 : 0, config.forceGlesContext ? 1 : 0,
                config.overrideMajorVersion, config.displayWidth, config.displayHeight,
                config.displayRefreshRate);
    }

    public static int shutdown() {
        if (!SJHEHostBridge.ensureLoaded()) return STATUS_INVALID_STATE;
        return nativeShutdown();
    }

    public static int getState() {
        if (!SJHEHostBridge.ensureLoaded()) return STATE_FAILED;
        return nativeGetState();
    }

    private static native int nativeStart(String gameVersion, int androidApiLevel,
            int vulkanAvailable, int vulkanApiVersion, int openGlesAvailable,
            int openGlesMajor, int openGlesMinor, int eglAvailable,
            int nativeWindowAvailable, int requestedBackend, int compatibilityAvailable,
            int forceGlesContext, int overrideMajorVersion, int displayWidth,
            int displayHeight, float displayRefreshRate);
    private static native int nativeShutdown();
    private static native int nativeGetState();

    private static final class SJHEHostBridge {
        private static boolean ensureLoaded() {
            return SJHELibraryLoader.loadHost().isSuccess();
        }
    }

    /** Immutable inputs; all capability flags must be verified, not guessed. */
    public static final class Config {
        public final String gameVersion;
        public final int androidApiLevel;
        public final boolean vulkanAvailable;
        public final int vulkanApiVersion;
        public final boolean openGlesAvailable;
        public final int openGlesMajor;
        public final int openGlesMinor;
        public final boolean eglAvailable;
        public final boolean nativeWindowAvailable;
        public final int requestedBackend;
        public final boolean compatibilityAvailable;
        public final boolean forceGlesContext;
        public final int overrideMajorVersion;
        public final int displayWidth;
        public final int displayHeight;
        public final float displayRefreshRate;

        public Config(String gameVersion, int androidApiLevel,
                boolean vulkanAvailable, int vulkanApiVersion,
                boolean openGlesAvailable, int openGlesMajor, int openGlesMinor,
                boolean eglAvailable, boolean nativeWindowAvailable,
                int requestedBackend, boolean compatibilityAvailable,
                boolean forceGlesContext, int overrideMajorVersion,
                int displayWidth, int displayHeight, float displayRefreshRate) {
            this.gameVersion = gameVersion;
            this.androidApiLevel = androidApiLevel;
            this.vulkanAvailable = vulkanAvailable;
            this.vulkanApiVersion = vulkanApiVersion;
            this.openGlesAvailable = openGlesAvailable;
            this.openGlesMajor = openGlesMajor;
            this.openGlesMinor = openGlesMinor;
            this.eglAvailable = eglAvailable;
            this.nativeWindowAvailable = nativeWindowAvailable;
            this.requestedBackend = requestedBackend;
            this.compatibilityAvailable = compatibilityAvailable;
            this.forceGlesContext = forceGlesContext;
            this.overrideMajorVersion = overrideMajorVersion;
            this.displayWidth = displayWidth;
            this.displayHeight = displayHeight;
            this.displayRefreshRate = displayRefreshRate;
        }
    }
}

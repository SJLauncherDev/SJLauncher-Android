package dev.horizon.android;

import java.io.File;

/**
 * Compatibility facade for the retired native Horizon installer.
 *
 * Resource installation is owned by com.eka.sjlauncher.HorizonInstaller,
 * which extracts the bundled engine-data.zip through Java/Android APIs.
 * This class intentionally contains no JNI declarations or native loads.
 */
@Deprecated
public final class HorizonInstaller {

    public static final int STAGE_COUNT = 6;

    private HorizonInstaller() {
    }

    public interface Listener {
        void onProgress(int stageIndex, String label, long done, long total);
    }

    /** The native installer was retired. */
    @Deprecated
    public static boolean isNativeAvailable() {
        return false;
    }

    /** Check the Java-installed resource payload without loading native code. */
    public static boolean isReady(String home) {
        if (home == null || home.trim().isEmpty()) {
            return false;
        }
        File root = new File(home);
        File marker = new File(root, ".sj_horizon_resources_installed");
        File attributes = new File(root, "attributes.json");
        File registries = new File(root, "registries.json");
        return marker.isFile()
                && attributes.isFile() && attributes.length() > 0
                && registries.isFile() && registries.length() > 0;
    }

    /**
     * Installation requires an Android Context and is provided by
     * com.eka.sjlauncher.HorizonInstaller.installAsync(...).
     */
    public static String install(String home, String cache, Listener listener) {
        if (home == null || home.trim().isEmpty()) {
            return "Horizon home directory is missing.";
        }
        if (cache == null || cache.trim().isEmpty()) {
            return "Horizon cache directory is missing.";
        }
        if (isReady(home)) {
            return null;
        }
        return "The native installer has been retired. Use the Java HorizonInstaller with an Android Context.";
    }
}

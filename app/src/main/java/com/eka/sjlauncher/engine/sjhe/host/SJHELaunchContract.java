package com.eka.sjlauncher.engine.sjhe.host;

import android.content.Intent;

import java.io.File;

/**
 * Stable Android intent contract shared by the launcher and SJHE game host.
 *
 * These keys intentionally preserve the existing Horizon launch extras so
 * this migration does not break the currently packaged NativeActivity.
 */
public final class SJHELaunchContract {

    public static final String EXTRA_ENGINE_HOME = "EXTRA_ENGINE_HOME";
    public static final String EXTRA_GAME_DIR = "EXTRA_GAME_DIR";
    public static final String EXTRA_SESSION_FILE = "EXTRA_SESSION_FILE";
    public static final String EXTRA_RENDERER = "EXTRA_RENDERER";
    public static final String EXTRA_PLAYER_NAME = "EXTRA_PLAYER_NAME";

    private SJHELaunchContract() {
    }

    /**
     * Adds the required launch paths to an intent after checking that each
     * supplied path is a real directory or readable session file.
     * The session path may be null for an offline launch.
     */
    public static void applyRequiredPaths(
            Intent intent,
            File engineHome,
            File gameDirectory,
            File sessionFile
    ) {
        if (intent == null) {
            throw new IllegalArgumentException("Launch intent is required.");
        }
        requireDirectory(engineHome, "Horizon engine home");
        requireDirectory(gameDirectory, "Minecraft game directory");

        if (sessionFile != null
                && (!sessionFile.isFile() || !sessionFile.canRead())) {
            throw new IllegalArgumentException(
                    "Horizon session file is unavailable.");
        }

        intent.putExtra(EXTRA_ENGINE_HOME, engineHome.getAbsolutePath());
        intent.putExtra(EXTRA_GAME_DIR, gameDirectory.getAbsolutePath());

        if (sessionFile == null) {
            intent.removeExtra(EXTRA_SESSION_FILE);
        } else {
            intent.putExtra(
                    EXTRA_SESSION_FILE,
                    sessionFile.getAbsolutePath());
        }
    }

    private static void requireDirectory(File directory, String label) {
        if (directory == null || !directory.isDirectory()
                || !directory.canRead() || !directory.canWrite()) {
            throw new IllegalArgumentException(label + " is not accessible.");
        }
    }
}

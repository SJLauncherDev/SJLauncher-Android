package com.eka.sjlauncher.engine.sjhe.host;

import android.content.Intent;

import java.io.File;

/**
 * Stable Android intent contract shared by the launcher and SJHE game host.
 * Existing extra key values remain unchanged during the native-host migration.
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
     * Applies validated launch paths. A null session is valid for offline play.
     */
    public static void applyRequiredPaths(
            Intent intent,
            File engineHome,
            File gameDirectory,
            File sessionFile
    ) {
        SJHorizonNativeHostConfig config = SJHorizonNativeHostConfig.create(
                engineHome,
                gameDirectory,
                sessionFile,
                null,
                null
        );
        config.applyTo(intent);
    }
}

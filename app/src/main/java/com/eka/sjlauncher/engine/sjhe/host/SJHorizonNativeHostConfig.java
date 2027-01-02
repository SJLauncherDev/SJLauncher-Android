package com.eka.sjlauncher.engine.sjhe.host;

import android.content.Intent;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Validated launch configuration for the future SJ Horizon Native Host.
 *
 * This class deliberately does not load native code or start an Activity.
 * The JNI entry point and Starling callback contract must be migrated before
 * a replacement NativeActivity can safely become the production host.
 */
public final class SJHorizonNativeHostConfig {

    public static final String ENV_HOME = "IRONBRIDGE_HORIZON_HOME";
    public static final String ENV_GAME_DIR = "IRONBRIDGE_HORIZON_GAME_DIR";
    public static final String ENV_SESSION = "IRONBRIDGE_HORIZON_SESSION";
    public static final String ENV_RENDERER = "IRONBRIDGE_HORIZON_RENDERER";
    public static final String ENV_PLAYER_NAME = "HORIZON_PLAYER_NAME";

    private final File engineHome;
    private final File gameDirectory;
    private final File sessionFile;
    private final String renderer;
    private final String playerName;

    private SJHorizonNativeHostConfig(
            File engineHome,
            File gameDirectory,
            File sessionFile,
            String renderer,
            String playerName
    ) {
        this.engineHome = engineHome;
        this.gameDirectory = gameDirectory;
        this.sessionFile = sessionFile;
        this.renderer = clean(renderer);
        this.playerName = clean(playerName);
    }

    public static SJHorizonNativeHostConfig create(
            File engineHome,
            File gameDirectory,
            File sessionFile,
            String renderer,
            String playerName
    ) {
        requireDirectory(engineHome, "Horizon engine home");
        requireDirectory(gameDirectory, "Minecraft game directory");

        if (sessionFile != null
                && (!sessionFile.isFile() || !sessionFile.canRead())) {
            throw new IllegalArgumentException("Horizon session file is unavailable.");
        }

        return new SJHorizonNativeHostConfig(
                engineHome,
                gameDirectory,
                sessionFile,
                renderer,
                playerName
        );
    }

    public void applyTo(Intent intent) {
        if (intent == null) {
            throw new IllegalArgumentException("Launch intent is required.");
        }

        intent.putExtra(SJHELaunchContract.EXTRA_ENGINE_HOME,
                engineHome.getAbsolutePath());
        intent.putExtra(SJHELaunchContract.EXTRA_GAME_DIR,
                gameDirectory.getAbsolutePath());

        putOptional(intent, SJHELaunchContract.EXTRA_SESSION_FILE,
                sessionFile == null ? null : sessionFile.getAbsolutePath());
        putOptional(intent, SJHELaunchContract.EXTRA_RENDERER, renderer);
        putOptional(intent, SJHELaunchContract.EXTRA_PLAYER_NAME, playerName);
    }

    /**
     * Environment values expected by the native host. Null values are omitted
     * so a host can explicitly unset stale process environment variables.
     */
    public Map<String, String> environment() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(ENV_HOME, engineHome.getAbsolutePath());
        values.put(ENV_GAME_DIR, gameDirectory.getAbsolutePath());
        values.put(ENV_SESSION,
                sessionFile == null ? null : sessionFile.getAbsolutePath());
        values.put(ENV_RENDERER, renderer);
        values.put(ENV_PLAYER_NAME, playerName);
        return Collections.unmodifiableMap(values);
    }

    private static void putOptional(Intent intent, String key, String value) {
        if (value == null) {
            intent.removeExtra(key);
        } else {
            intent.putExtra(key, value);
        }
    }

    private static void requireDirectory(File directory, String label) {
        if (directory == null || !directory.isDirectory()
                || !directory.canRead() || !directory.canWrite()) {
            throw new IllegalArgumentException(label + " is not accessible.");
        }
    }

    private static String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}

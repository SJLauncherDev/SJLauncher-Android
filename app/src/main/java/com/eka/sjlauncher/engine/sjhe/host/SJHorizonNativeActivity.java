package com.eka.sjlauncher.engine.sjhe.host;

import io.github.juanluci.starling.StarlingActivity;

/**
 * SJ Horizon Engine Android NativeActivity entry point.
 *
 * StarlingActivity currently owns the verified Android/JNI lifecycle bridge
 * used by the bundled Horizon native library. Keep that bridge intact while
 * moving SJHE launch ownership away from the legacy HorizonGameActivity.
 *
 * The native library entry point remains starling_on_create until the upstream
 * JNI contract is deliberately migrated and validated.
 */
public final class SJHorizonNativeActivity extends StarlingActivity {

    public static final String EXTRA_ENGINE_HOME =
            SJHELaunchContract.EXTRA_ENGINE_HOME;
    public static final String EXTRA_GAME_DIR =
            SJHELaunchContract.EXTRA_GAME_DIR;
    public static final String EXTRA_SESSION_FILE =
            SJHELaunchContract.EXTRA_SESSION_FILE;
    public static final String EXTRA_RENDERER =
            SJHELaunchContract.EXTRA_RENDERER;
    public static final String EXTRA_PLAYER_NAME =
            SJHELaunchContract.EXTRA_PLAYER_NAME;
}

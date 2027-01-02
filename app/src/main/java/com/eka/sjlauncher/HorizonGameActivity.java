package com.eka.sjlauncher;

import android.os.Bundle;

import com.eka.sjlauncher.engine.sjhe.host.SJHELaunchContract;

import io.github.juanluci.starling.StarlingActivity;

/**
 * Compatibility host retained during the SJHE Native Host migration.
 *
 * The existing Starling NativeActivity implementation remains active until
 * the replacement host and native lifecycle have been validated on devices.
 */
public final class HorizonGameActivity extends StarlingActivity {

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }
}

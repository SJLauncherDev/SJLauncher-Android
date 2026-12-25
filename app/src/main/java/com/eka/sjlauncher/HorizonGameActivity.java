package com.eka.sjlauncher;

import android.os.Bundle;

import io.github.juanluci.starling.StarlingActivity;

public final class HorizonGameActivity extends StarlingActivity {

    public static final String EXTRA_ENGINE_HOME = "EXTRA_ENGINE_HOME";
    public static final String EXTRA_GAME_DIR = "EXTRA_GAME_DIR";
    public static final String EXTRA_SESSION_FILE = "EXTRA_SESSION_FILE";
    public static final String EXTRA_RENDERER = "EXTRA_RENDERER";
    public static final String EXTRA_PLAYER_NAME = "EXTRA_PLAYER_NAME";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }
}
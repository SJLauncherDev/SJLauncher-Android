package dev.horizon.android;

import android.app.NativeActivity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.Window;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;

import java.io.File;

public final class HorizonActivity extends NativeActivity {

    private static final String TAG = "SJHorizon";

    public static final String EXTRA_ENGINE_HOME =
            "dev.horizon.android.extra.ENGINE_HOME";

    public static final String EXTRA_GAME_DIR =
            "dev.horizon.android.extra.GAME_DIR";

    public static final String EXTRA_SESSION_FILE =
            "dev.horizon.android.extra.SESSION_FILE";

    public static final String EXTRA_RENDERER =
            "dev.horizon.android.extra.RENDERER";

    public static final String EXTRA_PLAYER_NAME =
            "dev.horizon.android.extra.PLAYER_NAME";

    private static final String ENV_HOME =
            "IRONBRIDGE_HORIZON_HOME";

    private static final String ENV_GAME_DIR =
            "IRONBRIDGE_HORIZON_GAME_DIR";

    private static final String ENV_SESSION =
            "IRONBRIDGE_HORIZON_SESSION";

    private static final String ENV_AUTOPLAY =
            "IRONBRIDGE_HORIZON_AUTOPLAY";

    private static final String ENV_RENDERER =
            "IRONBRIDGE_HORIZON_RENDERER";

    private static final String ENV_LOCK_DIR =
            "IRONBRIDGE_HORIZON_LOCK_DIR";

    private static final String ENV_TELEMETRY_URL =
            "HORIZON_TELEMETRY_URL";

    private static final String ENV_HOST_CONTROLS =
            "IRONBRIDGE_HORIZON_HOST_CONTROLS";

    private static final String STARLING_SESSION_FILE =
            "HORIZON_SESSION_FILE";

    private static final String STARLING_PLAYER_NAME =
            "HORIZON_PLAYER_NAME";

    private native void nativeDocumentResult(
            int request,
            int result,
            String uri
    );

    private boolean quitting = false;
    private boolean firstFrameReceived = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        try {
            requestWindowFeature(Window.FEATURE_NO_TITLE);
            getWindow().setBackgroundDrawable(
                    new ColorDrawable(Color.BLACK)
            );
        } catch (Throwable ignored) {
        }

        Intent intent = getIntent();

        // ENGINE HOME
        String home = extra(intent, EXTRA_ENGINE_HOME);

        if (home == null) {
            home = new File(
                    getFilesDir(),
                    "horizon"
            ).getAbsolutePath();
        }

        File engineHome = new File(home);

        if (!engineHome.exists() && !engineHome.mkdirs()) {
            Log.e(TAG, "Cannot create Horizon engine directory.");
        }

        // GAME DIRECTORY
        String gameDir = extra(intent, EXTRA_GAME_DIR);

        if (gameDir != null) {
            File gameFolder = new File(gameDir);

            if (!gameFolder.exists() && !gameFolder.mkdirs()) {
                Log.e(TAG, "Cannot create game directory.");
            }
        }

        // ACCOUNT SESSION
        String session = extra(intent, EXTRA_SESSION_FILE);

        // OFFLINE PLAYER
        String playerName = extra(intent, EXTRA_PLAYER_NAME);

        // RENDERER
        String renderer = extra(intent, EXTRA_RENDERER);

        // LOCK DIRECTORY
        File lockDir = new File(
                getCacheDir(),
                "horizon-world-locks"
        );

        if (!lockDir.exists()) {
            lockDir.mkdirs();
        }

        // EXISTING HORIZON ENVIRONMENT
        setEnv(ENV_HOME, engineHome.getAbsolutePath());
        setEnv(ENV_GAME_DIR, gameDir);
        setEnv(ENV_SESSION, session);
        setEnv(ENV_AUTOPLAY, "1");
        setEnv(ENV_HOST_CONTROLS, null);
        setEnv(ENV_RENDERER, renderer);
        setEnv(ENV_LOCK_DIR, lockDir.getAbsolutePath());
        setEnv(ENV_TELEMETRY_URL, "off");

        // STARLING ENVIRONMENT
        setEnv(STARLING_SESSION_FILE, session);

        if (session == null) {
            setEnv(STARLING_PLAYER_NAME, playerName);
        } else {
            setEnv(STARLING_PLAYER_NAME, null);
        }

        setEnv("HORIZON_NO_HEARTBEAT", "1");

        Log.i(TAG, "Horizon startup configuration completed.");

        if (session != null) {
            Log.i(TAG, "Starting authenticated session.");
        } else {
            Log.i(TAG, "Starting offline session: " + playerName);
        }

        // LOAD NATIVE ENGINE
        try {
            System.loadLibrary("horizon_android");

            Log.i(TAG, "Horizon native library loaded.");

        } catch (UnsatisfiedLinkError error) {
            Log.e(TAG, "Horizon native library loading failed.", error);
            throw error;
        }

        // START NATIVE ACTIVITY
        super.onCreate(savedInstanceState);
    }

    /*
     * JNI CALLBACK
     *
     * Starling native code looks up:
     * HorizonActivity.firstFrame()V
     *
     * Keep this as a public, non-static method.
     */
    public void firstFrame() {

        if (firstFrameReceived) {
            return;
        }

        firstFrameReceived = true;

        Log.i(
                TAG,
                "Horizon first frame callback received."
        );
    }

    private static String extra(
            Intent intent,
            String key
    ) {

        if (intent == null) {
            return null;
        }

        String value = intent.getStringExtra(key);

        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        return value.trim();
    }

    private static void setEnv(
            String key,
            String value
    ) {

        try {
            if (value == null || value.trim().isEmpty()) {
                Os.unsetenv(key);
            } else {
                Os.setenv(key, value, true);
            }

        } catch (ErrnoException error) {
            Log.e(
                    TAG,
                    "Environment setup failed: " + key,
                    error
            );
        }
    }

    // QUIT HORIZON
    public void quit() {

        if (quitting) {
            return;
        }

        quitting = true;

        runOnUiThread(() -> {

            finishAndRemoveTask();

            new Thread(() -> {

                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }

                Process.killProcess(Process.myPid());

            }, "sj-horizon-exit").start();
        });
    }

    // DOCUMENT PICKER RESULT
    @Override
    protected void onActivityResult(
            int request,
            int result,
            Intent data
    ) {

        super.onActivityResult(request, result, data);

        if (request != 4101) {
            return;
        }

        nativeDocumentResult(
                request,
                result,
                data == null || data.getData() == null
                        ? null
                        : data.getData().toString()
        );
    }
}

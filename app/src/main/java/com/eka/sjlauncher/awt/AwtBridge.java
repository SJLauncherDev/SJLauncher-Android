package com.eka.sjlauncher.awt;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.ClipData;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;

public final class AwtBridge {
    private static final String TAG = "SJAwtBridge";
    private static Context appContext;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static { System.loadLibrary("sjawt"); }

    private AwtBridge() {}

    public static void initialize(Context context) {
        appContext = context.getApplicationContext();
    }

    /**
     * Called only after the Android Surface has been created and the native
     * AWT renderer has accepted it. The installer process waits for this marker
     * before starting the Java installer, avoiding an early-window race.
     */
    public static void markUiReady(Context context) {
        Context app = context == null ? appContext : context.getApplicationContext();
        if (app == null) return;
        appContext = app;
        try {
            java.io.File ready = new java.io.File(app.getCacheDir(), "sj-awt-ui-ready");
            try (java.io.FileOutputStream stream = new java.io.FileOutputStream(ready)) {
                stream.write("ready".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                stream.getFD().sync();
            }
            Log.i(TAG, "Installer AWT surface is ready.");
        } catch (Exception error) {
            Log.e(TAG, "Could not publish AWT UI readiness marker", error);
        }
    }

    @SuppressWarnings("unused")
    public static void queryClipboardString() {
        MAIN.post(() -> {
            String value = "";
            try {
                ClipboardManager manager = (ClipboardManager) appContext.getSystemService(Context.CLIPBOARD_SERVICE);
                if (manager != null && manager.hasPrimaryClip()) {
                    ClipData data = manager.getPrimaryClip();
                    if (data != null && data.getItemCount() > 0) {
                        CharSequence text = data.getItemAt(0).coerceToText(appContext);
                        if (text != null) value = text.toString();
                    }
                }
            } catch (Throwable error) {
                Log.w(TAG, "Clipboard read failed", error);
            }
            nativeClipboardReceived(value, "plain");
        });
    }

    @SuppressWarnings("unused")
    public static void putClipboardString(String value) {
        MAIN.post(() -> {
            try {
                ClipboardManager manager = (ClipboardManager) appContext.getSystemService(Context.CLIPBOARD_SERVICE);
                if (manager != null) manager.setPrimaryClip(ClipData.newPlainText("Installer", value == null ? "" : value));
            } catch (Throwable error) {
                Log.w(TAG, "Clipboard write failed", error);
            }
        });
    }

    @SuppressWarnings("unused")
    public static void openLink(String value) {
        Log.i(TAG, "Installer requested external link: " + value);
    }

    @SuppressWarnings("unused")
    public static void notifyWindowOpened() {
        Log.i(TAG, "AWT installer window opened");
    }

    public static native void nativeClipboardReceived(String data, String mimeTypeSub);
    public static native void nativeMoveWindow(int xoff, int yoff);
    public static native void nativeBeginRendering(Surface surface, int bridgeWidth, int bridgeHeight);
    public static native void nativeEndRendering();
    public static native void nativeSendCursorPos(int x, int y);
    public static native boolean nativeSendKeyEvent(int keycode, int state, int mods, int codepoint);
    public static native void nativeSendMouseEvent(int button, int state, int mods);
    public static native void nativeResize(int bridgeWidth, int bridgeHeight);
    public static native void nativeTypeChars(String chars);
}
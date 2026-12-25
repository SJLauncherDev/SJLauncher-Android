package com.eka.sjlauncher.core.controls;

import android.content.Context;

import com.eka.sjlauncher.Controls.CallbackBridge;
import com.eka.sjlauncher.SJCustomControlsOverlay;
import git.artdeell.dnbootstrap.glfw.GLFW;
import git.artdeell.dnbootstrap.glfw.KeyCodes;

/**
 * SJ's Mojo-controls compatibility module.
 *
 * The active SJ overlay owns rendering and layout persistence. All synthetic
 * key/mouse/scroll events are forwarded to SJ's existing GLFW bridge; this
 * module deliberately does not load Mojo's libmojort or Platform runtime.
 */
public final class SJMojoControlsModule {
    private SJMojoControlsModule() { }

    public static SJCustomControlsOverlay createOverlay(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }
        return new SJCustomControlsOverlay(context);
    }

    public static void reload(SJCustomControlsOverlay overlay) {
        if (overlay != null) overlay.reloadLayout();
    }

    public static void setEnabled(SJCustomControlsOverlay overlay, boolean enabled) {
        if (overlay != null) overlay.setControlsEnabled(enabled);
    }

    public static void sendKey(int keyCode, boolean pressed) {
        CallbackBridge.sendKeyEvent(keyCode, pressed);
    }

    public static void sendMouseButton(int button, boolean pressed) {
        CallbackBridge.sendMouseButton(button, pressed);
    }

    public static void sendScroll(double horizontal, double vertical) {
        CallbackBridge.sendScroll(horizontal, vertical);
    }

    /** Forward an already-normalized GLFW key code from SJ's overlay. */
    public static void sendGlfwKeyEvent(int keyCode, boolean pressed) {
        GLFW.sendKeyEvent(keyCode,
                pressed ? KeyCodes.GLFW_PRESS : KeyCodes.GLFW_RELEASE, 0);
    }

    /** Forward an already-normalized GLFW mouse button from SJ's overlay. */
    public static void sendGlfwMouseEvent(int button, boolean pressed) {
        GLFW.sendMouseEvent(button,
                pressed ? KeyCodes.GLFW_PRESS : KeyCodes.GLFW_RELEASE, 0);
    }

    public static void releaseAllModifiers() {
        CallbackBridge.setModifiers(android.view.KeyEvent.KEYCODE_SHIFT_LEFT, false);
        CallbackBridge.setModifiers(android.view.KeyEvent.KEYCODE_CTRL_LEFT, false);
        CallbackBridge.setModifiers(android.view.KeyEvent.KEYCODE_ALT_LEFT, false);
        CallbackBridge.setModifiers(android.view.KeyEvent.KEYCODE_META_LEFT, false);
    }
}

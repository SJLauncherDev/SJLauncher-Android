package com.eka.sjlauncher.Controls;

import android.view.KeyEvent;

import git.artdeell.dnbootstrap.glfw.GLFW;
import git.artdeell.dnbootstrap.glfw.KeyCodes;

/**
 * SJ adapter for the Mojo controls input callbacks.
 *
 * The original Mojo bridge talks to its own Platform/GameActivity stack.
 * SJ Launcher already owns the GLFW Android surface, so controls must send
 * virtual input through the same GLFW event entry points as physical input.
 */
public final class CallbackBridge {
    private static volatile boolean holdingAlt;
    private static volatile boolean holdingCapslock;
    private static volatile boolean holdingCtrl;
    private static volatile boolean holdingNumlock;
    private static volatile boolean holdingShift;
    private static volatile boolean holdingSuper;

    private CallbackBridge() { }

    public static int getCurrentMods() {
        int mods = 0;
        if (holdingShift) mods |= 0x0001;
        if (holdingCtrl) mods |= 0x0002;
        if (holdingAlt) mods |= 0x0004;
        if (holdingSuper) mods |= 0x0008;
        if (holdingCapslock) mods |= 0x0010;
        if (holdingNumlock) mods |= 0x0020;
        return mods;
    }

    public static void setModifiers(KeyEvent event) {
        if (event == null) return;
        holdingAlt = event.isAltPressed();
        holdingCapslock = event.isCapsLockOn();
        holdingCtrl = event.isCtrlPressed();
        holdingNumlock = event.isNumLockOn();
        holdingShift = event.isShiftPressed();
        holdingSuper = (event.getMetaState() & KeyEvent.META_META_ON) != 0;
    }

    public static void setModifiers(int keyCode, boolean isDown) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_SHIFT_LEFT:
            case KeyEvent.KEYCODE_SHIFT_RIGHT:
                holdingShift = isDown;
                break;
            case KeyEvent.KEYCODE_CTRL_LEFT:
            case KeyEvent.KEYCODE_CTRL_RIGHT:
                holdingCtrl = isDown;
                break;
            case KeyEvent.KEYCODE_ALT_LEFT:
            case KeyEvent.KEYCODE_ALT_RIGHT:
                holdingAlt = isDown;
                break;
            case KeyEvent.KEYCODE_META_LEFT:
            case KeyEvent.KEYCODE_META_RIGHT:
                holdingSuper = isDown;
                break;
            case KeyEvent.KEYCODE_CAPS_LOCK:
                holdingCapslock = isDown;
                break;
            case KeyEvent.KEYCODE_NUM_LOCK:
                holdingNumlock = isDown;
                break;
            default:
                break;
        }
    }

    public static void sendKeyPress(int keyCode) {
        sendKeyEvent(keyCode, true);
        sendKeyEvent(keyCode, false);
    }

    public static void sendKeyEvent(int keyCode, boolean isDown) {
        GLFW.sendRawKeyEvent(keyCode,
                isDown ? KeyCodes.GLFW_PRESS : KeyCodes.GLFW_RELEASE,
                getCurrentMods(), (char) 0);
    }

    public static void sendMouseButton(int button, boolean isDown) {
        sendMouseKeycode(button, getCurrentMods(), isDown);
    }

    public static void sendMouseKeycode(int button, int modifiers, boolean isDown) {
        GLFW.sendMouseEvent(button,
                isDown ? KeyCodes.GLFW_PRESS : KeyCodes.GLFW_RELEASE,
                modifiers);
    }

    public static void sendScroll(double xOffset, double yOffset) {
        GLFW.sendScrollEvent((float) xOffset, (float) yOffset);
    }

    /**
     * Emits a short click pair. No launcher Activity or Mojo native bridge is
     * required; both events go to SJ's active GLFW window.
     */
    public static void performClick(int button) {
        sendMouseButton(button, true);
        // Release on the next uptime tick to avoid leaving a virtual button held.
        android.os.Handler handler = new android.os.Handler(
                android.os.Looper.getMainLooper());
        handler.postDelayed(() -> sendMouseButton(button, false), 32L);
    }
}

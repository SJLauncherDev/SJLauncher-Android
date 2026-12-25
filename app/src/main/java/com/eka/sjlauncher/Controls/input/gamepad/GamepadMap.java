package com.eka.sjlauncher.Controls.input.gamepad;

import android.view.KeyEvent;

/** SJ-owned mapping model consumed by MinecraftSurfaceView. */
public final class GamepadMap {
    public static final int MOUSE_SCROLL_DOWN=-1, MOUSE_SCROLL_UP=-2,
            MOUSE_LEFT=-3, MOUSE_MIDDLE=-4, MOUSE_RIGHT=-5, UNSPECIFIED=-6;

    public final GamepadButton BUTTON_A, BUTTON_B, BUTTON_X, BUTTON_Y,
            BUTTON_START, BUTTON_SELECT, TRIGGER_RIGHT, TRIGGER_LEFT,
            SHOULDER_RIGHT, SHOULDER_LEFT, THUMBSTICK_RIGHT, THUMBSTICK_LEFT,
            DPAD_UP, DPAD_DOWN, DPAD_RIGHT, DPAD_LEFT;
    public final GamepadEmulatedButton DIRECTION_FORWARD, DIRECTION_BACKWARD,
            DIRECTION_RIGHT, DIRECTION_LEFT;

    private GamepadMap(boolean menu) {
        BUTTON_A = button(menu ? MOUSE_LEFT : KeyEvent.KEYCODE_SPACE);
        BUTTON_B = button(menu ? KeyEvent.KEYCODE_ESCAPE : KeyEvent.KEYCODE_Q);
        BUTTON_X = button(menu ? MOUSE_RIGHT : KeyEvent.KEYCODE_E);
        BUTTON_Y = button(menu ? KeyEvent.KEYCODE_SHIFT_LEFT : KeyEvent.KEYCODE_F);
        BUTTON_START = button(menu ? UNSPECIFIED : KeyEvent.KEYCODE_ESCAPE);
        BUTTON_SELECT = button(KeyEvent.KEYCODE_TAB);
        TRIGGER_RIGHT = button(menu ? UNSPECIFIED : MOUSE_LEFT);
        TRIGGER_LEFT = button(menu ? UNSPECIFIED : MOUSE_RIGHT);
        SHOULDER_RIGHT = button(MOUSE_SCROLL_DOWN);
        SHOULDER_LEFT = button(MOUSE_SCROLL_UP);
        THUMBSTICK_RIGHT = button(KeyEvent.KEYCODE_SHIFT_LEFT);
        THUMBSTICK_LEFT = button(KeyEvent.KEYCODE_CTRL_LEFT);
        DPAD_UP = button(KeyEvent.KEYCODE_SHIFT_LEFT);
        DPAD_DOWN = button(KeyEvent.KEYCODE_O);
        DPAD_RIGHT = button(KeyEvent.KEYCODE_K);
        DPAD_LEFT = button(KeyEvent.KEYCODE_J);
        DIRECTION_FORWARD = direction(menu ? MOUSE_SCROLL_UP : KeyEvent.KEYCODE_W);
        DIRECTION_BACKWARD = direction(menu ? MOUSE_SCROLL_DOWN : KeyEvent.KEYCODE_S);
        DIRECTION_RIGHT = direction(menu ? UNSPECIFIED : KeyEvent.KEYCODE_D);
        DIRECTION_LEFT = direction(menu ? UNSPECIFIED : KeyEvent.KEYCODE_A);
        if (!menu) THUMBSTICK_RIGHT.isToggleable = true;
    }
    private static GamepadButton button(int code) { return new GamepadButton(code, UNSPECIFIED, UNSPECIFIED, UNSPECIFIED); }
    private static GamepadEmulatedButton direction(int code) { return new GamepadEmulatedButton(code, UNSPECIFIED, UNSPECIFIED, UNSPECIFIED); }
    public static GamepadMap getDefaultGameMap() { return new GamepadMap(false); }
    public static GamepadMap getDefaultMenuMap() { return new GamepadMap(true); }
}

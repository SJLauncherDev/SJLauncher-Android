package com.eka.sjlauncher.Controls.input.gamepad;

/** A configurable logical gamepad mapping target. */
public class GamepadEmulatedButton {
    public int[] keycodes;
    public GamepadEmulatedButton(int... values) {
        keycodes = values == null ? new int[0] : values.clone();
    }
}

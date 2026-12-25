package com.eka.sjlauncher.Controls.input.gamepad;

/** Physical gamepad button mapping. */
public final class GamepadButton extends GamepadEmulatedButton {
    public boolean isToggleable;
    public GamepadButton(int... values) { super(values); }
}

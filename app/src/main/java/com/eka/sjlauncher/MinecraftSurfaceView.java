package com.eka.sjlauncher;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.hardware.input.InputManager;
import android.os.Build;
import android.os.SystemClock;
import android.text.InputType;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.PointerIcon;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;

import com.eka.sjlauncher.Controls.input.gamepad.GamepadMap;
import com.eka.sjlauncher.Controls.input.gamepad.GamepadMapStore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

import git.artdeell.dnbootstrap.glfw.GLFW;
import git.artdeell.dnbootstrap.glfw.GLFWClipboard;
import git.artdeell.dnbootstrap.glfw.GLFWCursor;
import git.artdeell.dnbootstrap.glfw.GamepadKeycodes;
import git.artdeell.dnbootstrap.glfw.KeyCodes;
import git.artdeell.dnbootstrap.glfw.MouseCodes;

/**
 * Android Surface and input host for the pinned Mojo GLFW platform backend.
 * GLFW owns the EGL context/window; this view forwards Android input events.
 */
public final class MinecraftSurfaceView extends SurfaceView
        implements SurfaceHolder.Callback, InputManager.InputDeviceListener {

    private static final String TAG = "SJMinecraftSurface";
    private final Object surfaceLock = new Object();
    private final InputManager inputManager;
    private final ClipboardManager clipboardManager;

    private boolean bridgeConfigured;
    private boolean surfaceRegistered;
    private boolean surfaceReady;
    private boolean pointerCaptured;
    private Throwable bridgeError;
    private int gamepadDeviceId = -1;
    private boolean gamepadConnectionAnnounced;
    private final Map<Integer, int[]> pressedGamepadMappings = new HashMap<>();
    private final Map<Integer, int[]> toggledGamepadMappings = new HashMap<>();
    private final Set<Integer> heldGamepadKeys = new HashSet<>();
    private final Set<Integer> heldHatDpadKeys = new HashSet<>();
    private final Map<Integer, Integer> mappedInputRefCounts = new HashMap<>();
    private final Map<Integer, int[]> activeStickMappings = new HashMap<>();
    private double cursorX;
    private double cursorY;

    public MinecraftSurfaceView(Context context) {
        super(context);
        setFocusable(true);
        setFocusableInTouchMode(true);
        inputManager = (InputManager) context.getSystemService(Context.INPUT_SERVICE);
        clipboardManager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        getHolder().addCallback(this);
        GamepadMapStore.load();
        configureBridge();
        if (inputManager != null) {
            inputManager.registerInputDeviceListener(this, null);
        }
    }

    private void configureBridge() {
        try {
            GLFW.setInitCallback(() -> {
                Log.i(TAG, "GLFW Android backend initialized");
                refreshGamepadDevice();
            });
            GLFW.setGrabListener(this::setPointerGrabbed);
            GLFW.setPositionCallback((x, y) -> {
                cursorX = x;
                cursorY = y;
            });
            GLFW.setCursorCallback(this::applyCursor);
            GLFW.setClipboardImpl(new GLFWClipboard() {
                @Override
                public String getClipboardString() {
                    try {
                        if (clipboardManager == null
                                || !clipboardManager.hasPrimaryClip()) return "";
                        ClipData clip = clipboardManager.getPrimaryClip();
                        if (clip == null || clip.getItemCount() == 0) return "";
                        CharSequence text = clip.getItemAt(0).coerceToText(getContext());
                        return text == null ? "" : text.toString();
                    } catch (Throwable error) {
                        Log.w(TAG, "Could not read Android clipboard", error);
                        return "";
                    }
                }

                @Override
                public void setClipboardString(String value) {
                    if (clipboardManager == null) return;
                    try {
                        clipboardManager.setPrimaryClip(
                                ClipData.newPlainText("Minecraft", value == null ? "" : value)
                        );
                    } catch (Throwable error) {
                        Log.w(TAG, "Could not write Android clipboard", error);
                    }
                }
            });
            GLFW.setGamepadEnableHandler(this::refreshGamepadDevice);
            bridgeConfigured = true;
        } catch (Throwable error) {
            bridgeError = error;
            Log.e(TAG, "Could not initialize GLFW Android bridge", error);
        }
    }

    /** Toggle GLFW mouse capture from the in-game controls overlay. */
    public void togglePointerCapture() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Log.w(TAG, "Android pointer capture requires API 26 or newer");
            return;
        }
        requestFocus();
        setPointerGrabbed(!pointerCaptured);
    }

    private void setPointerGrabbed(boolean grabbed) {
        post(() -> {
            if (pointerCaptured != grabbed) {
                releaseStickDirections();
                releaseMappedGamepadInputs();
                pointerCaptured = grabbed;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (grabbed && isAttachedToWindow()) {
                    requestPointerCapture();
                } else if (hasPointerCapture()) {
                    releasePointerCapture();
                }
            }
            applyDefaultPointerIcon();
        });
    }

    private void applyCursor(GLFWCursor cursor) {
        post(() -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || pointerCaptured) return;
            try {
                if (cursor == null || cursor.getBitmap() == null) {
                    applyDefaultPointerIcon();
                } else {
                    setPointerIcon(PointerIcon.create(
                            cursor.getBitmap(), cursor.getXhot(), cursor.getYhot()
                    ));
                }
            } catch (Throwable error) {
                Log.w(TAG, "Could not apply GLFW cursor", error);
                applyDefaultPointerIcon();
            }
        });
    }

    private void applyDefaultPointerIcon() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return;
        try {
            int type = pointerCaptured
                    ? PointerIcon.TYPE_NULL : PointerIcon.TYPE_ARROW;
            setPointerIcon(PointerIcon.getSystemIcon(getContext(), type));
        } catch (Throwable ignored) {
            // Pointer icon support is optional on some Android window managers.
        }
    }

    public boolean awaitSurfaceReady(long timeoutMs) throws InterruptedException {
        final long deadline = SystemClock.uptimeMillis() + Math.max(0L, timeoutMs);
        synchronized (surfaceLock) {
            while (!surfaceReady && bridgeError == null) {
                long remaining = deadline - SystemClock.uptimeMillis();
                if (remaining <= 0L) return false;
                surfaceLock.wait(remaining);
            }
            if (bridgeError != null) {
                throw new IllegalStateException(
                        "GLFW surface bridge failed: " + bridgeError, bridgeError
                );
            }
            return surfaceReady;
        }
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        try {
            if (!bridgeConfigured) {
                throw new IllegalStateException("GLFW native bridge is unavailable.", bridgeError);
            }
            Surface surface = holder.getSurface();
            if (surface == null || !surface.isValid()) {
                throw new IllegalStateException("Android supplied an invalid game Surface.");
            }
            GLFW.nativeSurfaceCreated(surface);
            synchronized (surfaceLock) {
                surfaceRegistered = true;
                surfaceReady = true;
                surfaceLock.notifyAll();
            }
            requestFocus();
            Log.i(TAG, "Android Surface registered with GLFW");
        } catch (Throwable error) {
            synchronized (surfaceLock) {
                bridgeError = error;
                surfaceReady = false;
                surfaceLock.notifyAll();
            }
            Log.e(TAG, "Failed to register Android game Surface", error);
        }
    }

    @Override
    public void surfaceChanged(
            @NonNull SurfaceHolder holder, int format, int width, int height) {
        if (!surfaceRegistered || width <= 0 || height <= 0) return;
        try {
            GLFW.nativeSurfaceUpdated();
            Log.i(TAG, "GLFW Surface resized: " + width + "x" + height);
        } catch (Throwable error) {
            synchronized (surfaceLock) {
                bridgeError = error;
                surfaceReady = false;
                surfaceLock.notifyAll();
            }
            Log.e(TAG, "Failed to update GLFW Surface", error);
        }
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        if (pointerCaptured) setPointerGrabbed(false);
        if (surfaceRegistered) {
            try {
                GLFW.nativeSurfaceDestroyed();
            } catch (Throwable error) {
                Log.e(TAG, "Failed to release GLFW Surface", error);
            }
        }
        synchronized (surfaceLock) {
            surfaceRegistered = false;
            surfaceReady = false;
            surfaceLock.notifyAll();
        }
        Log.i(TAG, "Android game Surface destroyed");
    }

    private static int glfwMods(int meta) {
        int mods = 0;
        if ((meta & KeyEvent.META_SHIFT_ON) != 0) mods |= 0x0001;
        if ((meta & KeyEvent.META_CTRL_ON) != 0) mods |= 0x0002;
        if ((meta & KeyEvent.META_ALT_ON) != 0) mods |= 0x0004;
        if ((meta & KeyEvent.META_META_ON) != 0) mods |= 0x0008;
        if ((meta & KeyEvent.META_CAPS_LOCK_ON) != 0) mods |= 0x0010;
        if ((meta & KeyEvent.META_NUM_LOCK_ON) != 0) mods |= 0x0020;
        return mods;
    }

    private boolean isGamepadEvent(KeyEvent event) {
        int source = event.getSource();
        return (source & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                || (source & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
    }

    private void sendKeyboardEvent(KeyEvent event, int state) {
        int codepoint = state == KeyCodes.GLFW_PRESS
                ? event.getUnicodeChar(event.getMetaState()) : 0;
        char character = codepoint > 0 && codepoint <= Character.MAX_VALUE
                ? (char) codepoint : 0;
        boolean sent = GLFW.sendRawKeyEvent(
                event.getKeyCode(), state, glfwMods(event.getMetaState()), character
        );
        if (state == KeyCodes.GLFW_PRESS && codepoint > Character.MAX_VALUE) {
            GLFW.sendBulkUnicodeEvent(new String(Character.toChars(codepoint)),
                    glfwMods(event.getMetaState()));
        } else if (!sent && state == KeyCodes.GLFW_PRESS && codepoint > 0) {
            GLFW.sendBulkUnicodeEvent(new String(Character.toChars(codepoint)),
                    glfwMods(event.getMetaState()));
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, @NonNull KeyEvent event) {
        if (isGamepadEvent(event)) {
            activateGamepadDevice(event.getDeviceId());
            if (event.getDeviceId() == gamepadDeviceId) updateGamepadButton(keyCode, true);
            return true;
        }
        sendKeyboardEvent(event, KeyCodes.GLFW_PRESS);
        return true;
    }

    @Override
    public boolean onKeyUp(int keyCode, @NonNull KeyEvent event) {
        if (isGamepadEvent(event)) {
            // Release events must only affect the device that owns the active slot.
            if (event.getDeviceId() == gamepadDeviceId) updateGamepadButton(keyCode, false);
            return true;
        }
        sendKeyboardEvent(event, KeyCodes.GLFW_RELEASE);
        return true;
    }

    @Override
    public boolean onKeyMultiple(int keyCode, int repeatCount, KeyEvent event) {
        String characters = event.getCharacters();
        if (characters != null && !characters.isEmpty()) {
            GLFW.sendBulkUnicodeEvent(characters, glfwMods(event.getMetaState()));
            return true;
        }
        return super.onKeyMultiple(keyCode, repeatCount, event);
    }

    @Override
    public boolean onCheckIsTextEditor() {
        return true;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI;
        return new BaseInputConnection(this, false) {
            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                if (text != null && text.length() > 0) {
                    GLFW.sendBulkUnicodeEvent(text.toString(), 0);
                }
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                for (int i = 0; i < Math.max(1, beforeLength); i++) {
                    GLFW.sendRawKeyEvent(KeyEvent.KEYCODE_DEL,
                            KeyCodes.GLFW_PRESS, 0, (char) 0);
                    GLFW.sendRawKeyEvent(KeyEvent.KEYCODE_DEL,
                            KeyCodes.GLFW_RELEASE, 0, (char) 0);
                }
                return true;
            }

            @Override
            public boolean sendKeyEvent(KeyEvent event) {
                sendKeyboardEvent(event, event.getAction() == KeyEvent.ACTION_UP
                        ? KeyCodes.GLFW_RELEASE : KeyCodes.GLFW_PRESS);
                return true;
            }
        };
    }

    public void showSoftKeyboard() {
        requestFocus();
        InputMethodManager imm = (InputMethodManager)
                getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT);
    }

    @Override
    public boolean onTouchEvent(@NonNull MotionEvent event) {
        final int action = event.getActionMasked();
        final int index = event.getActionIndex();
        cursorX = event.getX(index);
        cursorY = event.getY(index);
        GLFW.sendMousePosition0(cursorX, cursorY);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                requestFocus();
                GLFW.sendMouseEvent(MouseCodes.GLFW_MOUSE_BUTTON_LEFT,
                        KeyCodes.GLFW_PRESS, glfwMods(event.getMetaState()));
                return true;
            case MotionEvent.ACTION_MOVE:
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                GLFW.sendMouseEvent(MouseCodes.GLFW_MOUSE_BUTTON_LEFT,
                        KeyCodes.GLFW_RELEASE, glfwMods(event.getMetaState()));
                return true;
            default:
                return true;
        }
    }

    private static int glfwMouseButton(int androidButton) {
        switch (androidButton) {
            case MotionEvent.BUTTON_PRIMARY: return MouseCodes.GLFW_MOUSE_BUTTON_LEFT;
            case MotionEvent.BUTTON_SECONDARY: return MouseCodes.GLFW_MOUSE_BUTTON_RIGHT;
            case MotionEvent.BUTTON_TERTIARY: return MouseCodes.GLFW_MOUSE_BUTTON_MIDDLE;
            case MotionEvent.BUTTON_BACK: return 3;
            case MotionEvent.BUTTON_FORWARD: return 4;
            default: return -1;
        }
    }

    @Override
    public boolean onGenericMotionEvent(@NonNull MotionEvent event) {
        if (isGamepadMotion(event)) {
            activateGamepadDevice(event.getDeviceId());
            updateGamepadAxes(event);
            return true;
        }

        if (event.isFromSource(InputDevice.SOURCE_MOUSE)
                || event.isFromSource(InputDevice.SOURCE_STYLUS)) {
            cursorX = event.getX();
            cursorY = event.getY();
            GLFW.sendMousePosition0(cursorX, cursorY);

            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_SCROLL:
                    GLFW.sendScrollEvent(
                            event.getAxisValue(MotionEvent.AXIS_HSCROLL),
                            event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                    );
                    return true;
                case MotionEvent.ACTION_BUTTON_PRESS:
                case MotionEvent.ACTION_BUTTON_RELEASE:
                    int button = glfwMouseButton(event.getActionButton());
                    if (button >= 0) {
                        GLFW.sendMouseEvent(button,
                                event.getActionMasked() == MotionEvent.ACTION_BUTTON_PRESS
                                        ? KeyCodes.GLFW_PRESS : KeyCodes.GLFW_RELEASE,
                                glfwMods(event.getMetaState()));
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_HOVER_MOVE:
                case MotionEvent.ACTION_MOVE:
                    return true;
                default:
                    break;
            }
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onCapturedPointerEvent(@NonNull MotionEvent event) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            cursorX += event.getAxisValue(MotionEvent.AXIS_RELATIVE_X);
            cursorY += event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y);
            GLFW.sendMousePosition0(cursorX, cursorY);
            return true;
        }
        return super.onCapturedPointerEvent(event);
    }

    private static boolean isGamepadMotion(MotionEvent event) {
        int source = event.getSource();
        return (source & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
                || (source & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD;
    }

    private boolean updateGamepadButton(int keyCode, boolean pressed) {
        int index;
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_A: index = GamepadKeycodes.BUTTON_A; break;
            case KeyEvent.KEYCODE_BUTTON_B: index = GamepadKeycodes.BUTTON_B; break;
            case KeyEvent.KEYCODE_BUTTON_X: index = GamepadKeycodes.BUTTON_X; break;
            case KeyEvent.KEYCODE_BUTTON_Y: index = GamepadKeycodes.BUTTON_Y; break;
            case KeyEvent.KEYCODE_BUTTON_L1: index = GamepadKeycodes.BUTTON_LEFT_BUMPER; break;
            case KeyEvent.KEYCODE_BUTTON_R1: index = GamepadKeycodes.BUTTON_RIGHT_BUMPER; break;
            case KeyEvent.KEYCODE_BUTTON_L2:
                if (!hasGamepadMotionRange(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE)) {
                    setMappedGamepadButton(keyCode, pressed);
                }
                return true;
            case KeyEvent.KEYCODE_BUTTON_R2:
                if (!hasGamepadMotionRange(MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS)) {
                    setMappedGamepadButton(keyCode, pressed);
                }
                return true;
            case KeyEvent.KEYCODE_BUTTON_SELECT: index = GamepadKeycodes.BUTTON_BACK; break;
            case KeyEvent.KEYCODE_BUTTON_START: index = GamepadKeycodes.BUTTON_START; break;
            case KeyEvent.KEYCODE_BUTTON_THUMBL: index = GamepadKeycodes.BUTTON_LEFT_THUMB; break;
            case KeyEvent.KEYCODE_BUTTON_THUMBR: index = GamepadKeycodes.BUTTON_RIGHT_THUMB; break;
            case KeyEvent.KEYCODE_DPAD_UP: index = GamepadKeycodes.BUTTON_DPAD_UP; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: index = GamepadKeycodes.BUTTON_DPAD_RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: index = GamepadKeycodes.BUTTON_DPAD_DOWN; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: index = GamepadKeycodes.BUTTON_DPAD_LEFT; break;
            default: return false;
        }
        // D-pad state is written by updateMappedGamepadSource() so Android
        // key events and joystick hat events share one aggregate held state.
        if (!isDpadKeyCode(keyCode)) {
            ByteBuffer buttons = GLFW.gamepadButtonBuffer;
            if (buttons != null && index >= 0 && index < buttons.capacity()) {
                buttons.put(index, pressed
                        ? GamepadKeycodes.GLFW_PRESS : GamepadKeycodes.GLFW_RELEASE);
            }
        }
        setMappedGamepadButton(keyCode, pressed);
        return true;
    }

    private boolean hasGamepadMotionRange(int... axes) {
        if (inputManager == null || gamepadDeviceId < 0) return false;
        InputDevice device = inputManager.getInputDevice(gamepadDeviceId);
        if (device == null) return false;
        for (int axis : axes) {
            if (device.getMotionRange(axis, InputDevice.SOURCE_JOYSTICK) != null
                    || device.getMotionRange(axis, InputDevice.SOURCE_GAMEPAD) != null) {
                return true;
            }
        }
        return false;
    }

    private void setMappedGamepadButton(int physicalKey, boolean pressed) {
        updateMappedGamepadSource(physicalKey, pressed, false);
    }

    private void updateMappedGamepadSource(int physicalKey, boolean pressed, boolean fromHat) {
        boolean wasPressed = heldGamepadKeys.contains(physicalKey)
                || heldHatDpadKeys.contains(physicalKey);
        Set<Integer> source = fromHat ? heldHatDpadKeys : heldGamepadKeys;
        if (pressed) source.add(physicalKey);
        else source.remove(physicalKey);
        boolean isPressed = heldGamepadKeys.contains(physicalKey)
                || heldHatDpadKeys.contains(physicalKey);

        // Treat Android key and hat-axis reports as two sources for one logical
        // D-pad button. Only dispatch on aggregate state transitions.
        if (wasPressed == isPressed) return;

        // GLFW's physical gamepad button buffer must use the same aggregate
        // state; otherwise one source releasing can cancel the other source.
        int dpadIndex = getGlfwDpadButtonIndex(physicalKey);
        ByteBuffer buttons = GLFW.gamepadButtonBuffer;
        if (dpadIndex >= 0 && buttons != null && dpadIndex < buttons.capacity()) {
            buttons.put(dpadIndex, isPressed
                    ? GamepadKeycodes.GLFW_PRESS : GamepadKeycodes.GLFW_RELEASE);
        }

        if (isPressed) {
            GamepadMap map = pointerCaptured
                    ? GamepadMapStore.getGameMap() : GamepadMapStore.getMenuMap();
            com.eka.sjlauncher.Controls.input.gamepad.GamepadButton mappedButton =
                    getGamepadButtonForKey(map, physicalKey);
            int[] mapping = getMappingForKey(map, physicalKey);
            if (mapping == null) return;
            int[] snapshot = mapping.clone();

            if (mappedButton != null && mappedButton.isToggleable) {
                int[] previous = toggledGamepadMappings.remove(physicalKey);
                if (previous != null) {
                    for (int target : previous) updateMappedTarget(target, false);
                } else {
                    toggledGamepadMappings.put(physicalKey, snapshot);
                    for (int target : snapshot) updateMappedTarget(target, true);
                }
                return;
            }

            pressedGamepadMappings.put(physicalKey, snapshot);
            for (int target : snapshot) updateMappedTarget(target, true);
        } else {
            int[] mapping = pressedGamepadMappings.remove(physicalKey);
            if (mapping != null) {
                for (int target : mapping) updateMappedTarget(target, false);
            }
            // Toggleable mappings intentionally remain active after release.
        }
    }

    private static com.eka.sjlauncher.Controls.input.gamepad.GamepadButton
    getGamepadButtonForKey(GamepadMap map, int keyCode) {
        if (map == null) return null;
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_A: return map.BUTTON_A;
            case KeyEvent.KEYCODE_BUTTON_B: return map.BUTTON_B;
            case KeyEvent.KEYCODE_BUTTON_X: return map.BUTTON_X;
            case KeyEvent.KEYCODE_BUTTON_Y: return map.BUTTON_Y;
            case KeyEvent.KEYCODE_BUTTON_START: return map.BUTTON_START;
            case KeyEvent.KEYCODE_BUTTON_SELECT: return map.BUTTON_SELECT;
            case KeyEvent.KEYCODE_BUTTON_L1: return map.SHOULDER_LEFT;
            case KeyEvent.KEYCODE_BUTTON_R1: return map.SHOULDER_RIGHT;
            case KeyEvent.KEYCODE_BUTTON_L2: return map.TRIGGER_LEFT;
            case KeyEvent.KEYCODE_BUTTON_R2: return map.TRIGGER_RIGHT;
            case KeyEvent.KEYCODE_BUTTON_THUMBL: return map.THUMBSTICK_LEFT;
            case KeyEvent.KEYCODE_BUTTON_THUMBR: return map.THUMBSTICK_RIGHT;
            case KeyEvent.KEYCODE_DPAD_UP: return map.DPAD_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return map.DPAD_DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: return map.DPAD_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return map.DPAD_RIGHT;
            default: return null;
        }
    }

    private static int[] getMappingForKey(GamepadMap map, int keyCode) {
        if (map == null) return null;
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_A: return map.BUTTON_A.keycodes;
            case KeyEvent.KEYCODE_BUTTON_B: return map.BUTTON_B.keycodes;
            case KeyEvent.KEYCODE_BUTTON_X: return map.BUTTON_X.keycodes;
            case KeyEvent.KEYCODE_BUTTON_Y: return map.BUTTON_Y.keycodes;
            case KeyEvent.KEYCODE_BUTTON_START: return map.BUTTON_START.keycodes;
            case KeyEvent.KEYCODE_BUTTON_SELECT: return map.BUTTON_SELECT.keycodes;
            case KeyEvent.KEYCODE_BUTTON_L1: return map.SHOULDER_LEFT.keycodes;
            case KeyEvent.KEYCODE_BUTTON_R1: return map.SHOULDER_RIGHT.keycodes;
            case KeyEvent.KEYCODE_BUTTON_L2: return map.TRIGGER_LEFT.keycodes;
            case KeyEvent.KEYCODE_BUTTON_R2: return map.TRIGGER_RIGHT.keycodes;
            case KeyEvent.KEYCODE_BUTTON_THUMBL: return map.THUMBSTICK_LEFT.keycodes;
            case KeyEvent.KEYCODE_BUTTON_THUMBR: return map.THUMBSTICK_RIGHT.keycodes;
            case KeyEvent.KEYCODE_DPAD_UP: return map.DPAD_UP.keycodes;
            case KeyEvent.KEYCODE_DPAD_DOWN: return map.DPAD_DOWN.keycodes;
            case KeyEvent.KEYCODE_DPAD_LEFT: return map.DPAD_LEFT.keycodes;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return map.DPAD_RIGHT.keycodes;
            default: return null;
        }
    }

    private void updateMappedTarget(int target, boolean pressed) {
        if (target == GamepadMap.UNSPECIFIED) return;
        if (target == GamepadMap.MOUSE_SCROLL_UP || target == GamepadMap.MOUSE_SCROLL_DOWN) {
            if (pressed) GLFW.sendScrollEvent(0f,
                    target == GamepadMap.MOUSE_SCROLL_UP ? 1f : -1f);
            return;
        }

        Integer count = mappedInputRefCounts.get(target);
        int current = count == null ? 0 : count;
        if (pressed) {
            mappedInputRefCounts.put(target, current + 1);
            if (current != 0) return;
        } else {
            if (current <= 0) return;
            if (current > 1) {
                mappedInputRefCounts.put(target, current - 1);
                return;
            }
            mappedInputRefCounts.remove(target);
        }

        int state = pressed ? KeyCodes.GLFW_PRESS : KeyCodes.GLFW_RELEASE;
        switch (target) {
            case GamepadMap.MOUSE_LEFT:
                GLFW.sendMouseEvent(MouseCodes.GLFW_MOUSE_BUTTON_LEFT, state, 0);
                break;
            case GamepadMap.MOUSE_MIDDLE:
                GLFW.sendMouseEvent(MouseCodes.GLFW_MOUSE_BUTTON_MIDDLE, state, 0);
                break;
            case GamepadMap.MOUSE_RIGHT:
                GLFW.sendMouseEvent(MouseCodes.GLFW_MOUSE_BUTTON_RIGHT, state, 0);
                break;
            default:
                GLFW.sendRawKeyEvent(target, state, 0, (char) 0);
                break;
        }
    }

    private void releaseMappedGamepadInputs() {
        for (int[] mapping : pressedGamepadMappings.values()) {
            for (int target : mapping) updateMappedTarget(target, false);
        }
        pressedGamepadMappings.clear();

        // Match Mojo's resetPressedState(): a mode change or disconnect
        // releases every latched/toggleable mapping as well.
        for (int[] mapping : toggledGamepadMappings.values()) {
            for (int target : mapping) updateMappedTarget(target, false);
        }
        toggledGamepadMappings.clear();
        heldGamepadKeys.clear();
        heldHatDpadKeys.clear();
    }

    /**
     * Prefer the controller that is actively sending input. Android devices can
     * expose several gamepads at once; always selecting the first device makes
     * every controller except that first one appear unresponsive.
     */
    private void activateGamepadDevice(int deviceId) {
        if (inputManager == null || deviceId < 0 || deviceId == gamepadDeviceId) return;
        InputDevice device = inputManager.getInputDevice(deviceId);
        if (isUsableGamepad(device)) {
            setActiveGamepadDevice(deviceId);
        }
    }

    private void refreshGamepadDevice() {
        if (inputManager == null) return;

        int selected = -1;
        int[] ids = inputManager.getInputDeviceIds();

        // Keep the active physical controller stable across unrelated device updates.
        if (gamepadDeviceId >= 0
                && isUsableGamepad(inputManager.getInputDevice(gamepadDeviceId))) {
            selected = gamepadDeviceId;
        }

        if (selected < 0) {
            for (int id : ids) {
                if (isUsableGamepad(inputManager.getInputDevice(id))) {
                    selected = id;
                    break;
                }
            }
        }

        if (selected == gamepadDeviceId) return;

        setActiveGamepadDevice(selected);
    }

    private void setActiveGamepadDevice(int selected) {
        if (selected == gamepadDeviceId) return;
        int previous = gamepadDeviceId;
        releaseStickDirections();
        releaseMappedGamepadInputs();
        gamepadDeviceId = selected;
        // Clear held buttons and axes so a disconnected or replaced controller
        // cannot leave Minecraft with a permanently pressed input.
        clearGamepadState();

        if (selected >= 0) {
            // GLFW exposes one virtual Android joystick. Keep its slot stable
            // while routing the currently active physical controller into it.
            if (!gamepadConnectionAnnounced) {
                GLFW.nativeNotifyGamepadConnected();
                gamepadConnectionAnnounced = true;
            }
            Log.i(TAG, "Active gamepad changed: " + previous + " -> " + selected);
        } else if (previous >= 0) {
            Log.i(TAG, "Physical gamepad disconnected; virtual GLFW slot is idle");
        }
    }

    private static boolean isUsableGamepad(InputDevice device) {
        if (device == null || device.isVirtual()) return false;
        int sources = device.getSources();
        return (sources & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                || (sources & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
    }

    private void clearGamepadState() {
        ByteBuffer buttons = GLFW.gamepadButtonBuffer;
        if (buttons != null) {
            for (int i = 0; i < buttons.capacity(); i++) buttons.put(i, (byte) 0);
        }
        FloatBuffer axes = GLFW.gamepadAxisBuffer;
        if (axes != null) {
            for (int i = 0; i < axes.capacity(); i++) axes.put(i, 0f);
            if (axes.capacity() > GamepadKeycodes.AXIS_RIGHT_TRIGGER) {
                axes.put(GamepadKeycodes.AXIS_LEFT_TRIGGER, -1f);
                axes.put(GamepadKeycodes.AXIS_RIGHT_TRIGGER, -1f);
            }
        }
    }

    private void updateGamepadAxes(MotionEvent event) {
        if (gamepadDeviceId < 0 || event.getDeviceId() != gamepadDeviceId) return;

        FloatBuffer axes = GLFW.gamepadAxisBuffer;
        if (axes == null || axes.capacity() < 6) return;

        // Android controllers do not all expose RX/RY. Some expose the
        // right stick as Z/RZ, so fall back only when the preferred range is absent.
        int rightXAxis = hasMotionRange(event, MotionEvent.AXIS_RX)
                ? MotionEvent.AXIS_RX : MotionEvent.AXIS_Z;
        int rightYAxis = hasMotionRange(event, MotionEvent.AXIS_RY)
                ? MotionEvent.AXIS_RY : MotionEvent.AXIS_RZ;
        axes.put(GamepadKeycodes.AXIS_RIGHT_X,
                readCenteredAxis(event, rightXAxis));
        float leftX = readCenteredAxis(event, MotionEvent.AXIS_X);
        float leftY = readCenteredAxis(event, MotionEvent.AXIS_Y);
        float rightX = readCenteredAxis(event, rightXAxis);
        float rightY = readCenteredAxis(event, rightYAxis);
        axes.put(GamepadKeycodes.AXIS_LEFT_X, leftX);
        axes.put(GamepadKeycodes.AXIS_LEFT_Y, leftY);
        axes.put(GamepadKeycodes.AXIS_RIGHT_X, rightX);
        axes.put(GamepadKeycodes.AXIS_RIGHT_Y, rightY);
        updateMappedSticks(leftX, leftY, rightX, rightY);

        float leftTrigger = readTriggerAxis(event, MotionEvent.AXIS_LTRIGGER);
        float rightTrigger = readTriggerAxis(event, MotionEvent.AXIS_RTRIGGER);
        if (leftTrigger < 0f) {
            leftTrigger = readTriggerAxis(event, MotionEvent.AXIS_BRAKE);
        }
        if (rightTrigger < 0f) {
            rightTrigger = readTriggerAxis(event, MotionEvent.AXIS_GAS);
        }
        // GLFW gamepad trigger axes use -1.0 at rest and +1.0 when fully pressed.
        // Android exposes trigger values normalized to 0.0..1.0.
        axes.put(GamepadKeycodes.AXIS_LEFT_TRIGGER,
                leftTrigger < 0f ? -1f : (leftTrigger * 2f) - 1f);
        axes.put(GamepadKeycodes.AXIS_RIGHT_TRIGGER,
                rightTrigger < 0f ? -1f : (rightTrigger * 2f) - 1f);
        setMappedGamepadButton(KeyEvent.KEYCODE_BUTTON_L2, leftTrigger > 0.5f);
        setMappedGamepadButton(KeyEvent.KEYCODE_BUTTON_R2, rightTrigger > 0.5f);

        updateHatButton(GamepadKeycodes.BUTTON_DPAD_LEFT,
                event.getAxisValue(MotionEvent.AXIS_HAT_X) < -0.5f);
        updateHatButton(GamepadKeycodes.BUTTON_DPAD_RIGHT,
                event.getAxisValue(MotionEvent.AXIS_HAT_X) > 0.5f);
        updateHatButton(GamepadKeycodes.BUTTON_DPAD_UP,
                event.getAxisValue(MotionEvent.AXIS_HAT_Y) < -0.5f);
        updateHatButton(GamepadKeycodes.BUTTON_DPAD_DOWN,
                event.getAxisValue(MotionEvent.AXIS_HAT_Y) > 0.5f);
    }

    /**
     * Mojo-compatible stick behavior: the movement stick emits the four
     * configurable direction mappings, while the camera stick moves the
     * pointer. Which physical stick has each role follows pointer capture.
     */
    private void updateMappedSticks(float leftX, float leftY, float rightX, float rightY) {
        float moveX = pointerCaptured ? leftX : rightX;
        float moveY = pointerCaptured ? leftY : rightY;
        float mouseX = pointerCaptured ? rightX : leftX;
        float mouseY = pointerCaptured ? rightY : leftY;

        GamepadMap map = pointerCaptured
                ? GamepadMapStore.getGameMap() : GamepadMapStore.getMenuMap();
        if (map == null) return;
        updateStickDirection(map.DIRECTION_LEFT,
                isStickDirectionActive(moveX, true, 0), 0);
        updateStickDirection(map.DIRECTION_RIGHT,
                isStickDirectionActive(moveX, false, 1), 1);
        updateStickDirection(map.DIRECTION_FORWARD,
                isStickDirectionActive(moveY, true, 2), 2);
        updateStickDirection(map.DIRECTION_BACKWARD,
                isStickDirectionActive(moveY, false, 3), 3);

        // Radial deadzone avoids diagonal speed jumps and suppresses stick drift.
        double magnitude = Math.sqrt(mouseX * mouseX + mouseY * mouseY);
        final float deadzone = 0.18f;
        if (magnitude <= deadzone) {
            mouseX = 0f;
            mouseY = 0f;
        } else {
            float scaled = (float) Math.min(1.0, (magnitude - deadzone) / (1.0 - deadzone));
            float factor = scaled / (float) magnitude;
            mouseX *= factor;
            mouseY *= factor;
        }

        if (mouseX != 0f || mouseY != 0f) {
            // Scale frame delta by event cadence to keep pointer speed predictable.
            cursorX += mouseX * 10.0f;
            cursorY += mouseY * 10.0f;
            int viewWidth = getWidth();
            int viewHeight = getHeight();
            if (viewWidth > 0) cursorX = Math.max(0.0, Math.min(cursorX, viewWidth));
            if (viewHeight > 0) cursorY = Math.max(0.0, Math.min(cursorY, viewHeight));
            GLFW.sendMousePosition0(cursorX, cursorY);
        }
    }

    private void updateStickDirection(
            com.eka.sjlauncher.Controls.input.gamepad.GamepadEmulatedButton button,
            boolean pressed, int directionId) {
        int[] previous = activeStickMappings.get(directionId);
        if (pressed) {
            if (previous != null) return;
            if (button == null || button.keycodes == null) return;
            int[] mapping = button.keycodes.clone();
            activeStickMappings.put(directionId, mapping);
            for (int target : mapping) updateMappedTarget(target, true);
        } else if (previous != null) {
            activeStickMappings.remove(directionId);
            for (int target : previous) updateMappedTarget(target, false);
        }
    }

    private void releaseStickDirections() {
        for (int[] mapping : activeStickMappings.values()) {
            for (int target : mapping) updateMappedTarget(target, false);
        }
        activeStickMappings.clear();
    }

    /**
     * Uses a press/release hysteresis band to prevent directional key chatter
     * when an analogue stick rests close to its activation threshold.
     */
    private boolean isStickDirectionActive(float value, boolean negative, int directionId) {
        boolean wasPressed = activeStickMappings.containsKey(directionId);
        float threshold = wasPressed ? 0.35f : 0.45f;
        return negative ? value < -threshold : value > threshold;
    }

    private boolean hasMotionRange(MotionEvent event, int axis) {
        InputDevice device = event.getDevice();
        return device != null && device.getMotionRange(axis, event.getSource()) != null;
    }

    private float readCenteredAxis(MotionEvent event, int axis) {
        float value = Math.max(-1f, Math.min(1f, event.getAxisValue(axis)));
        InputDevice device = event.getDevice();
        if (device == null) return value;

        InputDevice.MotionRange range = device.getMotionRange(axis, event.getSource());
        if (range == null) return value;

        // Remove the device-reported centre noise, then remap the remaining
        // travel to the full -1..1 range for consistent calibration.
        float flat = Math.max(0f, Math.min(0.95f, range.getFlat()));
        float magnitude = Math.abs(value);
        if (magnitude <= flat) return 0f;
        float calibrated = (magnitude - flat) / (1f - flat);
        return Math.copySign(Math.min(1f, calibrated), value);
    }

    private float readTriggerAxis(MotionEvent event, int axis) {
        InputDevice device = event.getDevice();
        if (device == null) return -1f;
        InputDevice.MotionRange range = device.getMotionRange(axis, event.getSource());
        if (range == null) return -1f;

        float min = range.getMin();
        float max = range.getMax();
        if (max <= min) return -1f;

        float value = event.getAxisValue(axis);
        float normalized = (value - min) / (max - min);
        if (Math.abs(value - min) <= range.getFlat()) normalized = 0f;
        return Math.max(0f, Math.min(1f, normalized));
    }

    private static boolean isDpadKeyCode(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP
                || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT;
    }

    private static int getGlfwDpadButtonIndex(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP: return GamepadKeycodes.BUTTON_DPAD_UP;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return GamepadKeycodes.BUTTON_DPAD_RIGHT;
            case KeyEvent.KEYCODE_DPAD_DOWN: return GamepadKeycodes.BUTTON_DPAD_DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: return GamepadKeycodes.BUTTON_DPAD_LEFT;
            default: return -1;
        }
    }

    private void updateHatButton(int index, boolean pressed) {
        // Some Android controllers report D-pad movement only through hat axes,
        // without generating KEYCODE_DPAD events. Route those transitions through
        // the same remappable input path as ordinary physical D-pad key events.
        int androidKeyCode;
        switch (index) {
            case GamepadKeycodes.BUTTON_DPAD_UP:
                androidKeyCode = KeyEvent.KEYCODE_DPAD_UP;
                break;
            case GamepadKeycodes.BUTTON_DPAD_RIGHT:
                androidKeyCode = KeyEvent.KEYCODE_DPAD_RIGHT;
                break;
            case GamepadKeycodes.BUTTON_DPAD_DOWN:
                androidKeyCode = KeyEvent.KEYCODE_DPAD_DOWN;
                break;
            case GamepadKeycodes.BUTTON_DPAD_LEFT:
                androidKeyCode = KeyEvent.KEYCODE_DPAD_LEFT;
                break;
            default:
                return;
        }
        updateMappedGamepadSource(androidKeyCode, pressed, true);
    }

    @Override
    public void onInputDeviceAdded(int deviceId) {
        refreshGamepadDevice();
    }

    @Override
    public void onInputDeviceRemoved(int deviceId) {
        if (deviceId == gamepadDeviceId) {
            setActiveGamepadDevice(-1);
        }
        refreshGamepadDevice();
    }

    @Override
    public void onInputDeviceChanged(int deviceId) {
        refreshGamepadDevice();
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseStickDirections();
        releaseMappedGamepadInputs();
        clearGamepadState();
        gamepadDeviceId = -1;
        if (inputManager != null) {
            inputManager.unregisterInputDeviceListener(this);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasPointerCapture()) {
            releasePointerCapture();
        }
        super.onDetachedFromWindow();
    }
}

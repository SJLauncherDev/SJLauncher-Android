package git.artdeell.mojo.game.platform;

import git.artdeell.dnbootstrap.glfw.GLFW;
import git.artdeell.dnbootstrap.glfw.KeyCodes;
import git.artdeell.dnbootstrap.glfw.MouseCodes;
import android.view.MotionEvent;

/**
 * SJ-native platform adapter for the imported Mojo controls module.
 *
 * This deliberately does not load Mojo's native bridge. All virtual input is
 * forwarded to the GLFW window already owned by MinecraftSurfaceView.
 */
public final class Platform {
    public static final Platform PLATFORM = new Platform();

    public static volatile double cursorX;
    public static volatile double cursorY;

    private static volatile boolean grabbing;

    private Platform() {
    }

    public static boolean isGrabbing() {
        return grabbing;
    }

    /** Called by the SJ surface host when Android pointer capture changes. */
    public static void setGrabbing(boolean value) {
        grabbing = value;
    }

    public static void sendCursorPosition() {
        GLFW.sendMousePosition0(cursorX, cursorY);
    }

    public void sendKeyEvent(int keyCode, int action, int modifiers) {
        GLFW.sendRawKeyEvent(
                keyCode,
                action == 0 ? KeyCodes.GLFW_RELEASE : KeyCodes.GLFW_PRESS,
                modifiers,
                (char) 0
        );
    }

    public void sendMouseButtonEvent(int button, int action, int modifiers) {
        GLFW.sendMouseEvent(
                normalizeMouseButton(button),
                action == 0 ? KeyCodes.GLFW_RELEASE : KeyCodes.GLFW_PRESS,
                modifiers
        );
    }

    public void sendScrollEvent(double xOffset, double yOffset) {
        GLFW.sendScrollEvent((float) xOffset, (float) yOffset);
    }

    private static int normalizeMouseButton(int button) {
        // Mojo control callbacks use Android MotionEvent button constants.
        if (button == MotionEvent.BUTTON_PRIMARY) {
            return MouseCodes.GLFW_MOUSE_BUTTON_LEFT;
        }
        if (button == MotionEvent.BUTTON_SECONDARY) {
            return MouseCodes.GLFW_MOUSE_BUTTON_RIGHT;
        }
        if (button == MotionEvent.BUTTON_TERTIARY) {
            return MouseCodes.GLFW_MOUSE_BUTTON_MIDDLE;
        }
        return button;
    }
}

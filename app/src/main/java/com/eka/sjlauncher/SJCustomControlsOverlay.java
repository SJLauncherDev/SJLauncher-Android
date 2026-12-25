package com.eka.sjlauncher;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import git.artdeell.dnbootstrap.glfw.GLFW;
import git.artdeell.dnbootstrap.glfw.KeyCodes;
import git.artdeell.dnbootstrap.glfw.MouseCodes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runtime overlay for the actual SJ Custom Controls editor.
 * It inflates the same layout and consumes the same controlmap_json schema
 * written by CustomControlsActivity, so editor positions and keybind tags
 * are shared with the in-game controls.
 */
public final class SJCustomControlsOverlay extends FrameLayout {

    private final List<View> controls = new ArrayList<>();
    private int staticControlCount;
    private final Map<View, Integer> joystickKeys = new HashMap<>();
    // Track the finger that owns each virtual joystick independently.
    private final Map<View, Integer> joystickPointerIds = new HashMap<>();
    // Several touch controls can hold the same GLFW input at once. Keep it
    // pressed until the final control releases it.
    private final Map<Integer, Integer> activeInputRefCounts = new HashMap<>();
    private final Map<String, List<View>> drawerChildren = new HashMap<>();
    private boolean controlsEnabled;

    private static final int[] CONTROL_IDS = {
            R.id.controlDebug, R.id.controlChat,
            R.id.controlKeyboard, R.id.controlTab,
            R.id.controlThird, R.id.controlPri,
            R.id.controlUp, R.id.controlSec,
            R.id.controlLeft, R.id.controlCenter,
            R.id.controlRight, R.id.controlGui,
            R.id.controlDown, R.id.controlInv,
            R.id.controlMouse, R.id.controlSmall
    };

    public SJCustomControlsOverlay(Context context) {
        super(context);
        LayoutInflater.from(context).inflate(R.layout.activity_custom_controls, this, true);
        setBackgroundColor(Color.TRANSPARENT);
        if (getChildAt(0) != null) getChildAt(0).setBackgroundColor(Color.TRANSPARENT);

        ViewGroup editor = findViewById(R.id.controlEditor);
        if (editor != null) {
            editor.setBackgroundColor(Color.TRANSPARENT);
            editor.setClipChildren(false);
            editor.setClipToPadding(false);
        }

        View settings = findViewById(R.id.btnControlSettings);
        if (settings != null) settings.setVisibility(GONE);

        for (int id : CONTROL_IDS) {
            View control = findViewById(id);
            if (control == null) continue;
            controls.add(control);
            control.setClickable(true);
            control.setOnTouchListener((view, event) -> handleControlTouch(view, event));
        }
        staticControlCount = controls.size();

        loadSavedControlMap();
        setControlsEnabled(false);
    }

    public void setControlsEnabled(boolean enabled) {
        controlsEnabled = enabled;
        setVisibility(enabled ? VISIBLE : GONE);
        if (!enabled) releaseAllControls();
    }

    public void reloadLayout() {
        releaseAllControls();
        clearDynamicControls();
        drawerChildren.clear();
        loadSavedControlMap();
        invalidate();
    }

    private void clearDynamicControls() {
        while (controls.size() > staticControlCount) {
            View dynamic = controls.remove(controls.size() - 1);
            releaseJoystick(dynamic);
            if (dynamic.getParent() instanceof ViewGroup) {
                ((ViewGroup) dynamic.getParent()).removeView(dynamic);
            }
        }
    }

    private void loadSavedControlMap() {
        // Reset the fixed legacy views before selecting which layout is active.
        for (int i = 0; i < staticControlCount; i++) {
            controls.get(i).setVisibility(VISIBLE);
        }
        // Prefer the current SJ control-layout model. The legacy controlmap_json
        // belongs to the previous editor and must not override the new layout.
        if (loadNewControlLayout()) return;

        String json = getContext().getSharedPreferences("SJLauncher", Context.MODE_PRIVATE)
                .getString("controlmap_json", null);
        if (json == null) return;

        try {
            JSONArray array = new JSONArray(json);
            ViewGroup editor = findViewById(R.id.controlEditor);
            // Preserve JSON index-to-view alignment even when an unknown
            // control kind is encountered in an imported/older controlmap.
            List<View> loadedViews = new ArrayList<>(controls);
            for (int i = staticControlCount; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) {
                    loadedViews.add(null);
                    continue;
                }
                String kind = item.optString("kind", "");
                String label = item.optString("label", "");
                if (editor == null) break;

                View dynamicControl;
                if ("joystick".equals(kind)) {
                    FrameLayout joystick = new FrameLayout(getContext());
                    joystick.setBackground(createJoystickBackground());
                    TextView center = new TextView(getContext());
                    center.setText("●");
                    center.setTextColor(Color.WHITE);
                    center.setTextSize(22);
                    center.setGravity(Gravity.CENTER);
                    center.setBackground(createJoystickCenter());
                    joystick.addView(center, new FrameLayout.LayoutParams(
                            dp(48), dp(48), Gravity.CENTER));
                    joystick.setContentDescription("sj-control:joystick");
                    dynamicControl = joystick;
                } else if ("drawer".equals(kind)) {
                    TextView header = new TextView(getContext());
                    header.setText(label.isEmpty() ? "⋮" : label);
                    header.setTextColor(Color.WHITE);
                    header.setTextSize(16);
                    header.setGravity(Gravity.CENTER);
                    header.setBackground(createControlBackground());
                    header.setContentDescription("sj-control:drawer");
                    dynamicControl = header;
                } else if (kind.startsWith("subbutton:")) {
                    TextView child = new TextView(getContext());
                    child.setText(label.isEmpty() ? "1" : label);
                    child.setTextColor(Color.WHITE);
                    child.setTextSize(12);
                    child.setGravity(Gravity.CENTER);
                    child.setBackground(createControlBackground());
                    child.setContentDescription("sj-control:" + kind);
                    dynamicControl = child;
                } else if ("button".equals(kind) || label.startsWith("BUTTON ")
                        || label.matches("B[0-9]+")) {
                    TextView dynamicButton = new TextView(getContext());
                    dynamicButton.setText(label.isEmpty() ? "BUTTON" : label);
                    dynamicButton.setTextColor(Color.WHITE);
                    dynamicButton.setTextSize(12);
                    dynamicButton.setGravity(Gravity.CENTER);
                    dynamicButton.setBackground(createControlBackground());
                    dynamicButton.setContentDescription("sj-control:button");
                    dynamicControl = dynamicButton;
                } else {
                    loadedViews.add(null);
                    continue;
                }

                dynamicControl.setClickable(true);
                FrameLayout.LayoutParams dynamicLp = new FrameLayout.LayoutParams(
                        "joystick".equals(kind) ? dp(120) : dp(52),
                        "joystick".equals(kind) ? dp(120) : dp(48),
                        Gravity.TOP | Gravity.LEFT);
                dynamicLp.leftMargin = item.optInt("marginLeft",
                        "joystick".equals(kind) ? dp(220) : 0);
                dynamicLp.topMargin = item.optInt("marginTop",
                        "joystick".equals(kind) ? dp(180) : 0);
                editor.addView(dynamicControl, dynamicLp);
                controls.add(dynamicControl);
                loadedViews.add(dynamicControl);
                dynamicControl.setOnTouchListener((view, event) -> handleControlTouch(view, event));
                if (kind.startsWith("subbutton:")) {
                    String group = kind.substring("subbutton:".length());
                    drawerChildren.computeIfAbsent(group, ignored -> new ArrayList<>()).add(dynamicControl);
                    dynamicControl.setVisibility(GONE);
                }
            }
            int count = Math.min(array.length(), loadedViews.size());
            for (int i = 0; i < count; i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                View view = loadedViews.get(i);
                if (view == null) continue;

                view.setTranslationX((float) item.optDouble("translationX", 0d));
                view.setTranslationY((float) item.optDouble("translationY", 0d));

                ViewGroup.LayoutParams raw = view.getLayoutParams();
                if (raw != null) {
                    int width = item.optInt("width", raw.width);
                    int height = item.optInt("height", raw.height);
                    if (width > 0) raw.width = width;
                    if (height > 0) raw.height = height;
                    if (raw instanceof FrameLayout.LayoutParams) {
                        FrameLayout.LayoutParams frameParams = (FrameLayout.LayoutParams) raw;
                        frameParams.leftMargin = item.optInt("marginLeft", frameParams.leftMargin);
                        frameParams.topMargin = item.optInt("marginTop", frameParams.topMargin);
                    }
                    view.setLayoutParams(raw);
                }

                int savedVisibility = item.optInt("visibility", View.VISIBLE);
                view.setVisibility(savedVisibility == VISIBLE
                        || savedVisibility == INVISIBLE || savedVisibility == GONE
                        ? savedVisibility : VISIBLE);
                view.setAlpha(Math.max(0f, Math.min(1f,
                        (float) item.optDouble("alpha", 1d))));
                String tag = item.optString("tag", "");
                String itemKind = item.optString("kind", "");
                if (tag.isEmpty() && ("button".equals(itemKind)
                        || itemKind.startsWith("subbutton:"))) {
                    tag = "keybind:Unassigned";
                }
                view.setTag(tag.isEmpty() ? null : tag);
                String savedKind = item.optString("kind", "");
                if ("drawer".equals(savedKind)) {
                    String group = item.optString("group", "");
                    if (!group.isEmpty()) view.setTag("drawer-group:" + group);
                } else if (savedKind.startsWith("subbutton:")) {
                    // Drawer children are always collapsed when the game starts.
                    // The drawer header is the only control that reveals them.
                    view.setVisibility(GONE);
                    view.setPressed(false);
                }
            }
        } catch (Exception error) {
            android.util.Log.w("SJCustomControls", "Ignoring invalid saved control map", error);
        }
    }

    private boolean loadNewControlLayout() {
        try {
            android.content.SharedPreferences prefs = getContext()
                    .getSharedPreferences("SJLauncher", Context.MODE_PRIVATE);
            String json = prefs.getString("custom_control_layout", null);
            // Load and migrate the normalized layout before inflating it.
            // This upgrades existing installs that still have the original
            // 8-control map, instead of silently showing that stale layout.
            ControlLayout activeLayout = new ControlLayout();
            activeLayout.load(getContext());
            activeLayout.save(getContext());
            json = prefs.getString("custom_control_layout", null);
            if (json == null || json.trim().isEmpty()) return false;

            JSONArray array = new JSONArray(json);
            if (array.length() == 0) return false;

            ViewGroup editor = findViewById(R.id.controlEditor);
            if (editor == null) return false;

            // Hide the old fixed controls when the new layout is available.
            for (int i = 0; i < staticControlCount; i++) {
                controls.get(i).setVisibility(GONE);
            }

            android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
            int screenWidth = getWidth() > 0 ? getWidth() : metrics.widthPixels;
            int screenHeight = getHeight() > 0 ? getHeight() : metrics.heightPixels;
            screenWidth = Math.max(1, screenWidth);
            screenHeight = Math.max(1, screenHeight);

            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;

                String id = item.optString("id", "").trim();
                String type = item.optString("type", "button").trim();
                String label = item.optString("label", id).trim();
                if (id.isEmpty() || label.isEmpty()) continue;

                View control;
                boolean joystickControl = ControlLayout.TYPE_JOYSTICK.equalsIgnoreCase(type);
                if (joystickControl) {
                    FrameLayout joystick = new FrameLayout(getContext());
                    joystick.setBackground(createJoystickBackground());
                    View thumb = new View(getContext());
                    thumb.setBackground(createJoystickCenter());
                    joystick.addView(thumb, new FrameLayout.LayoutParams(
                            dp(42), dp(42), Gravity.CENTER));
                    control = joystick;
                    control.setContentDescription("sj-mojo-joystick:" + id);
                } else {
                    TextView button = new TextView(getContext());
                    button.setText(label);
                    button.setTextColor(Color.WHITE);
                    button.setTextSize(ControlLayout.TYPE_FPS.equalsIgnoreCase(type) ? 10 : 13);
                    button.setGravity(Gravity.CENTER);
                    button.setBackground(createControlBackground());
                    control = button;
                    control.setContentDescription("sj-mojo-control:" + id);
                }
                control.setAlpha(Math.max(0f, Math.min(1f,
                        (float) item.optDouble("opacity", 1.0d))));

                float x = (float) item.optDouble("x", 0d);
                float y = (float) item.optDouble("y", 0d);
                float width = (float) item.optDouble("width", 12d);
                float height = (float) item.optDouble("height", 12d);
                int controlWidth = Math.max(dp(24),
                        Math.round(screenWidth * width / 100f));
                int controlHeight = Math.max(dp(24),
                        Math.round(screenHeight * height / 100f));
                // A joystick must remain circular. Scaling its width from the
                // landscape width and height from the landscape height made
                // the previous HUD render as a wide oval.
                if (joystickControl) {
                    int diameter = Math.max(dp(72),
                            Math.min(controlWidth, controlHeight));
                    controlWidth = diameter;
                    controlHeight = diameter;
                }
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        controlWidth, controlHeight, Gravity.TOP | Gravity.LEFT);
                lp.leftMargin = Math.round(screenWidth * x / 100f);
                lp.topMargin = Math.round(screenHeight * y / 100f);
                editor.addView(control, lp);

                boolean visible = item.optBoolean("visible", true);
                control.setVisibility(visible ? VISIBLE : GONE);
                control.setClickable(!ControlLayout.TYPE_FPS.equalsIgnoreCase(type));
                if (!ControlLayout.TYPE_FPS.equalsIgnoreCase(type)) {
                    control.setOnTouchListener(
                            (view, event) -> handleControlTouch(view, event));
                }
                controls.add(control);
            }

            android.util.Log.i("SJCustomControls",
                    "Loaded new SJ control layout entries=" + array.length());
            return true;
        } catch (Exception error) {
            android.util.Log.e("SJCustomControls",
                    "Could not load new SJ control layout; using legacy map", error);
            return false;
        }
    }

    private boolean handleControlTouch(View view, MotionEvent event) {
        if (!controlsEnabled) return false;

        CharSequence description = view.getContentDescription();
        if (description != null && "sj-control:drawer".contentEquals(description)) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                String tag = view.getTag() == null ? "" : view.getTag().toString();
                String group = tag.startsWith("drawer-group:") ? tag.substring(13) : "";
                List<View> children = drawerChildren.get(group);
                if (children != null) {
                    boolean show = !children.isEmpty() && children.get(0).getVisibility() != VISIBLE;
                    for (View child : children) child.setVisibility(show ? VISIBLE : GONE);
                }
                view.performClick();
            }
            return true;
        }
        if (description != null && description.toString().startsWith("sj-control:subbutton:")) {
            // Child buttons use the same key dispatch path as normal controls.
        }
        if (description != null
                && description.toString().startsWith("sj-mojo-joystick:")) {
            return handleJoystickTouch(view, event);
        }
        if (description != null
                && description.toString().startsWith("sj-mojo-control:")) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dispatch(view, true);
                    view.setPressed(true);
                    requestParentDisallowIntercept(view);
                    return true;
                case MotionEvent.ACTION_UP:
                    dispatch(view, false);
                    view.setPressed(false);
                    view.performClick();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dispatch(view, false);
                    view.setPressed(false);
                    return true;
                default:
                    return true;
            }
        }
        if ("sj-control:joystick".contentEquals(view.getContentDescription())) {
            return handleJoystickTouch(view, event);
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dispatch(view, true);
                view.setPressed(true);
                requestParentDisallowIntercept(view);
                return true;
            case MotionEvent.ACTION_UP:
                dispatch(view, false);
                view.setPressed(false);
                view.performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dispatch(view, false);
                view.setPressed(false);
                return true;
            default:
                return true;
        }
    }

    private void dispatch(View view, boolean pressed) {
        CharSequence description = view.getContentDescription();
        if (description != null
                && description.toString().startsWith("sj-mojo-control:")) {
            dispatchNewControl(description.toString().substring(
                    "sj-mojo-control:".length()), pressed);
            return;
        }
        String custom = view.getTag() == null ? "" : view.getTag().toString();
        if (custom.startsWith("keybind:")) {
            dispatchKeybind(custom.substring("keybind:".length()), pressed);
            return;
        }

        int id = view.getId();
        if (id == View.NO_ID) return;
        if (id == R.id.controlDebug) sendKey(KeyCodes.GLFW_KEY_F3, pressed);
        else if (id == R.id.controlChat) sendKey(KeyCodes.GLFW_KEY_T, pressed);
        else if (id == R.id.controlKeyboard) {
            if (pressed && getContext() instanceof LaunchActivity) {
                ((LaunchActivity) getContext()).showGameKeyboard();
            }
        }
        else if (id == R.id.controlMouse) {
            if (pressed && getContext() instanceof LaunchActivity) {
                ((LaunchActivity) getContext()).toggleGameMouseCapture();
            }
        }
        else if (id == R.id.controlTab) sendKey(KeyCodes.GLFW_KEY_TAB, pressed);
        else if (id == R.id.controlThird) sendKey(KeyCodes.GLFW_KEY_F5, pressed);
        else if (id == R.id.controlPri) sendMouse(MouseCodes.GLFW_MOUSE_BUTTON_LEFT, pressed);
        else if (id == R.id.controlUp) sendKey(KeyCodes.GLFW_KEY_W, pressed);
        else if (id == R.id.controlSec) sendMouse(MouseCodes.GLFW_MOUSE_BUTTON_RIGHT, pressed);
        else if (id == R.id.controlLeft) sendKey(KeyCodes.GLFW_KEY_A, pressed);
        else if (id == R.id.controlCenter) sendKey(KeyCodes.GLFW_KEY_SPACE, pressed);
        else if (id == R.id.controlRight) sendKey(KeyCodes.GLFW_KEY_D, pressed);
        else if (id == R.id.controlGui) sendKey(KeyCodes.GLFW_KEY_ESCAPE, pressed);
        else if (id == R.id.controlDown) sendKey(KeyCodes.GLFW_KEY_S, pressed);
        else if (id == R.id.controlInv) sendKey(KeyCodes.GLFW_KEY_E, pressed);
    }

    private void dispatchNewControl(String id, boolean pressed) {
        String control = id == null ? "" : id.trim().toLowerCase(java.util.Locale.ROOT);

        // Minecraft hotbar slots 1-9 use contiguous GLFW key codes.
        if (control.startsWith("hotbar")) {
            try {
                int slot = Integer.parseInt(control.substring("hotbar".length()));
                if (slot >= 1 && slot <= 9) {
                    sendKey(KeyCodes.GLFW_KEY_1 + (slot - 1), pressed);
                }
            } catch (NumberFormatException ignored) {
                // Ignore malformed imported control IDs.
            }
            return;
        }

        switch (control) {
            case "keyboard":
                if (pressed && getContext() instanceof LaunchActivity) {
                    ((LaunchActivity) getContext()).showGameKeyboard();
                }
                break;
            case "mouse":
            case "mouse_mode":
                if (pressed && getContext() instanceof LaunchActivity) {
                    ((LaunchActivity) getContext()).toggleGameMouseCapture();
                }
                break;
            case "menu":
                sendKey(KeyCodes.GLFW_KEY_ESCAPE, pressed);
                break;
            case "tab":
                sendKey(KeyCodes.GLFW_KEY_TAB, pressed);
                break;
            case "drop":
                sendKey(KeyCodes.GLFW_KEY_Q, pressed);
                break;
            case "left":
            case "move_left":
                sendKey(KeyCodes.GLFW_KEY_A, pressed);
                break;
            case "right":
            case "move_right":
                sendKey(KeyCodes.GLFW_KEY_D, pressed);
                break;
            case "up":
            case "forward":
            case "move_forward":
                sendKey(KeyCodes.GLFW_KEY_W, pressed);
                break;
            case "down":
            case "back":
            case "move_back":
                sendKey(KeyCodes.GLFW_KEY_S, pressed);
                break;
            case "jump":
                sendKey(KeyCodes.GLFW_KEY_SPACE, pressed);
                break;
            case "sneak":
            case "shift":
                sendKey(KeyCodes.GLFW_KEY_LEFT_SHIFT, pressed);
                break;
            case "sprint":
                sendKey(KeyCodes.GLFW_KEY_LEFT_CONTROL, pressed);
                break;
            case "attack":
            case "primary":
                sendMouse(MouseCodes.GLFW_MOUSE_BUTTON_LEFT, pressed);
                break;
            case "use":
            case "secondary":
                sendMouse(MouseCodes.GLFW_MOUSE_BUTTON_RIGHT, pressed);
                break;
            case "inventory":
                sendKey(KeyCodes.GLFW_KEY_E, pressed);
                break;
            case "chat":
                sendKey(KeyCodes.GLFW_KEY_T, pressed);
                break;
            case "debug":
                sendKey(KeyCodes.GLFW_KEY_F3, pressed);
                break;
            case "third":
            case "thirdperson":
                sendKey(KeyCodes.GLFW_KEY_F5, pressed);
                break;
            case "fps":
            default:
                break;
        }
    }

    private void dispatchKeybind(String name, boolean pressed) {
        String key = name.trim().toLowerCase(java.util.Locale.ROOT);
        // GLFW letter key codes are contiguous from A through Z.
        // Support every alphabet key for user-created controls.
        if (key.length() == 1) {
            char character = key.charAt(0);
            if (character >= 'a' && character <= 'z') {
                sendKey(KeyCodes.GLFW_KEY_A + (character - 'a'), pressed);
                return;
            }
        }

        switch (key) {
            case "w": sendKey(KeyCodes.GLFW_KEY_W, pressed); break;
            case "a": sendKey(KeyCodes.GLFW_KEY_A, pressed); break;
            case "s": sendKey(KeyCodes.GLFW_KEY_S, pressed); break;
            case "d": sendKey(KeyCodes.GLFW_KEY_D, pressed); break;
            case "space": sendKey(KeyCodes.GLFW_KEY_SPACE, pressed); break;
            case "shift": sendKey(KeyCodes.GLFW_KEY_LEFT_SHIFT, pressed); break;
            case "ctrl": sendKey(KeyCodes.GLFW_KEY_LEFT_CONTROL, pressed); break;
            case "e": sendKey(KeyCodes.GLFW_KEY_E, pressed); break;
            case "q": sendKey(KeyCodes.GLFW_KEY_Q, pressed); break;
            case "esc": sendKey(KeyCodes.GLFW_KEY_ESCAPE, pressed); break;
            case "enter": sendKey(KeyCodes.GLFW_KEY_ENTER, pressed); break;
            case "tab": sendKey(KeyCodes.GLFW_KEY_TAB, pressed); break;
            case "left mouse": sendMouse(MouseCodes.GLFW_MOUSE_BUTTON_LEFT, pressed); break;
            case "right mouse": sendMouse(MouseCodes.GLFW_MOUSE_BUTTON_RIGHT, pressed); break;
            case "middle mouse": sendMouse(MouseCodes.GLFW_MOUSE_BUTTON_MIDDLE, pressed); break;
            case "f1": sendKey(KeyCodes.GLFW_KEY_F1, pressed); break;
            case "f2": sendKey(KeyCodes.GLFW_KEY_F2, pressed); break;
            case "f3": sendKey(KeyCodes.GLFW_KEY_F3, pressed); break;
            case "f4": sendKey(KeyCodes.GLFW_KEY_F4, pressed); break;
            case "f5": sendKey(KeyCodes.GLFW_KEY_F5, pressed); break;
            case "f6": sendKey(KeyCodes.GLFW_KEY_F6, pressed); break;
            case "f7": sendKey(KeyCodes.GLFW_KEY_F7, pressed); break;
            case "f8": sendKey(KeyCodes.GLFW_KEY_F8, pressed); break;
            case "f9": sendKey(KeyCodes.GLFW_KEY_F9, pressed); break;
            case "f10": sendKey(KeyCodes.GLFW_KEY_F10, pressed); break;
            case "f11": sendKey(KeyCodes.GLFW_KEY_F11, pressed); break;
            case "f12": sendKey(KeyCodes.GLFW_KEY_F12, pressed); break;
            case "up": sendKey(KeyCodes.GLFW_KEY_UP, pressed); break;
            case "down": sendKey(KeyCodes.GLFW_KEY_DOWN, pressed); break;
            case "left": sendKey(KeyCodes.GLFW_KEY_LEFT, pressed); break;
            case "right": sendKey(KeyCodes.GLFW_KEY_RIGHT, pressed); break;
            case "alt": sendKey(KeyCodes.GLFW_KEY_LEFT_ALT, pressed); break;
            case "1": sendKey(KeyCodes.GLFW_KEY_1, pressed); break;
            case "2": sendKey(KeyCodes.GLFW_KEY_2, pressed); break;
            case "3": sendKey(KeyCodes.GLFW_KEY_3, pressed); break;
            case "4": sendKey(KeyCodes.GLFW_KEY_4, pressed); break;
            case "5": sendKey(KeyCodes.GLFW_KEY_5, pressed); break;
            case "6": sendKey(KeyCodes.GLFW_KEY_6, pressed); break;
            case "7": sendKey(KeyCodes.GLFW_KEY_7, pressed); break;
            case "8": sendKey(KeyCodes.GLFW_KEY_8, pressed); break;
            case "9": sendKey(KeyCodes.GLFW_KEY_9, pressed); break;
            case "0": sendKey(KeyCodes.GLFW_KEY_0, pressed); break;
            case "unassigned": default: break;
        }
    }

    private boolean handleJoystickTouch(View view, MotionEvent event) {
        final int action = event.getActionMasked();
        final int actionIndex = event.getActionIndex();

        if (action == MotionEvent.ACTION_DOWN) {
            int pointerId = event.getPointerId(actionIndex);
            joystickPointerIds.put(view, pointerId);
            updateJoystick(view, event.getX(actionIndex), event.getY(actionIndex));
            requestParentDisallowIntercept(view);
            return true;
        }

        Integer activePointerId = joystickPointerIds.get(view);
        if (activePointerId == null) {
            // Ignore stray move/up events; a joystick only owns a gesture
            // after its own ACTION_DOWN.
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            int pointerIndex = event.findPointerIndex(activePointerId);
            if (pointerIndex >= 0) {
                updateJoystick(view, event.getX(pointerIndex), event.getY(pointerIndex));
                requestParentDisallowIntercept(view);
            } else {
                releaseJoystick(view);
            }
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_UP
                && event.getPointerId(actionIndex) == activePointerId) {
            // Do not transfer ownership to another pointer: Android includes
            // touches elsewhere on the screen in this gesture stream, so an
            // unrelated finger could otherwise take over the joystick.
            releaseJoystick(view);
            return true;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            releaseJoystick(view);
            return true;
        }
        return true;
    }

    private void requestParentDisallowIntercept(View view) {
        if (view.getParent() != null) {
            view.getParent().requestDisallowInterceptTouchEvent(true);
        }
    }

    private void updateJoystick(View view, float x, float y) {
        float cx = view.getWidth() / 2f;
        float cy = view.getHeight() / 2f;
        float radius = Math.max(1f, Math.min(cx, cy));
        float nx = (x - cx) / radius;
        float ny = (y - cy) / radius;
        final float deadZone = 0.28f;
        int next = 0;
        if (ny < -deadZone) next |= 1; // W
        if (ny > deadZone) next |= 2;  // S
        if (nx < -deadZone) next |= 4; // A
        if (nx > deadZone) next |= 8;  // D

        float magnitude = (float) Math.sqrt(nx * nx + ny * ny);
        if (magnitude > 1f) { nx /= magnitude; ny /= magnitude; }
        View thumb = view instanceof ViewGroup && ((ViewGroup) view).getChildCount() > 0
                ? ((ViewGroup) view).getChildAt(0) : null;
        if (thumb != null) {
            float travel = Math.max(0f, radius - thumb.getWidth() / 2f);
            thumb.setTranslationX(nx * travel);
            thumb.setTranslationY(ny * travel);
        }

        int previous = joystickKeys.containsKey(view) ? joystickKeys.get(view) : 0;
        updateJoystickKey(previous, next, 1, KeyCodes.GLFW_KEY_W);
        updateJoystickKey(previous, next, 2, KeyCodes.GLFW_KEY_S);
        updateJoystickKey(previous, next, 4, KeyCodes.GLFW_KEY_A);
        updateJoystickKey(previous, next, 8, KeyCodes.GLFW_KEY_D);
        joystickKeys.put(view, next);
    }

    private void updateJoystickKey(int previous, int next, int bit, int key) {
        if ((previous & bit) != 0 && (next & bit) == 0) sendKey(key, false);
        else if ((previous & bit) == 0 && (next & bit) != 0) sendKey(key, true);
    }

    private void releaseJoystick(View view) {
        joystickPointerIds.remove(view);
        if (view instanceof ViewGroup && ((ViewGroup) view).getChildCount() > 0) {
            View thumb = ((ViewGroup) view).getChildAt(0);
            thumb.setTranslationX(0f);
            thumb.setTranslationY(0f);
        }
        Integer previous = joystickKeys.remove(view);
        if (previous == null) return;
        if ((previous & 1) != 0) sendKey(KeyCodes.GLFW_KEY_W, false);
        if ((previous & 2) != 0) sendKey(KeyCodes.GLFW_KEY_S, false);
        if ((previous & 4) != 0) sendKey(KeyCodes.GLFW_KEY_A, false);
        if ((previous & 8) != 0) sendKey(KeyCodes.GLFW_KEY_D, false);
    }

    private android.graphics.drawable.GradientDrawable createJoystickBackground() {
        android.graphics.drawable.GradientDrawable drawable =
                new android.graphics.drawable.GradientDrawable();
        drawable.setColor(Color.argb(120, 20, 20, 20));
        drawable.setStroke(dp(2), Color.rgb(100, 100, 100));
        drawable.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        return drawable;
    }

    private android.graphics.drawable.GradientDrawable createJoystickCenter() {
        android.graphics.drawable.GradientDrawable drawable =
                new android.graphics.drawable.GradientDrawable();
        drawable.setColor(Color.rgb(55, 55, 55));
        drawable.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        return drawable;
    }

    private android.graphics.drawable.GradientDrawable createControlBackground() {
        android.graphics.drawable.GradientDrawable drawable =
                new android.graphics.drawable.GradientDrawable();
        drawable.setColor(Color.argb(105, 8, 25, 42));
        drawable.setStroke(dp(1), Color.argb(210, 220, 242, 255));
        drawable.setCornerRadius(dp(48));
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void sendKey(int key, boolean pressed) {
        updateInputReference(key, pressed, false);
    }

    private void sendMouse(int button, boolean pressed) {
        // Negative tokens keep mouse buttons separate from GLFW key codes.
        updateInputReference(-1000 - button, pressed, true);
    }

    private void updateInputReference(int token, boolean pressed, boolean mouse) {
        Integer count = activeInputRefCounts.get(token);
        int current = count == null ? 0 : count;
        if (pressed) {
            if (current == 0) dispatchRawInput(token, mouse, true);
            activeInputRefCounts.put(token, current + 1);
            return;
        }
        if (current <= 0) return;
        if (current == 1) {
            activeInputRefCounts.remove(token);
            dispatchRawInput(token, mouse, false);
        } else {
            activeInputRefCounts.put(token, current - 1);
        }
    }

    private void dispatchRawInput(int token, boolean mouse, boolean pressed) {
        if (mouse) {
            com.eka.sjlauncher.core.SJHybridCore.sendControlsGlfwMouseEvent(
                    -1000 - token, pressed);
        } else {
            com.eka.sjlauncher.core.SJHybridCore.sendControlsGlfwKeyEvent(
                    token, pressed);
        }
    }

    private void releaseAllControls() {
        for (View view : controls) {
            releaseJoystick(view);
            if (view.isPressed()) {
                dispatch(view, false);
                view.setPressed(false);
            }
        }
        // A view may have been detached while a pointer was still down.
        // Flush any remaining references so no key/button stays stuck.
        for (Map.Entry<Integer, Integer> entry : new HashMap<>(activeInputRefCounts).entrySet()) {
            int token = entry.getKey();
            boolean mouse = token <= -1000;
            dispatchRawInput(token, mouse, false);
        }
        activeInputRefCounts.clear();
    }
}

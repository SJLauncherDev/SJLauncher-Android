package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ControlLayout {

    public static final String TYPE_BUTTON = "button";
    public static final String TYPE_JOYSTICK = "joystick";
    public static final String TYPE_FPS = "fps";

    private static final String PREFS = "SJLauncher";
    private static final String KEY_LAYOUT = "custom_control_layout";
    private static final String KEY_LAYOUT_VERSION = "custom_control_layout_version";
    private static final int CURRENT_LAYOUT_VERSION = 3;

    private final List<Control> controls = new ArrayList<>();

    public ControlLayout() {
        loadDefaultLayout();
    }

    public void loadDefaultLayout() {

        controls.clear();

        // Mojo-inspired touch HUD: left movement joystick, compact utility
        // row, and a right-side action cluster. Percent positions scale to
        // the game surface on different phone and tablet aspect ratios.
        controls.add(new Control("move", TYPE_JOYSTICK, "●",
                6f, 67f, 23f, 23f));

        controls.add(new Control("keyboard", TYPE_BUTTON, "⌨",
                4f, 5f, 9f, 9f));
        controls.add(new Control("chat", TYPE_BUTTON, "T",
                15f, 5f, 9f, 9f));
        controls.add(new Control("debug", TYPE_BUTTON, "F3",
                26f, 5f, 9f, 9f));
        controls.add(new Control("tab", TYPE_BUTTON, "TAB",
                37f, 5f, 9f, 9f));
        controls.add(new Control("third", TYPE_BUTTON, "F5",
                48f, 5f, 9f, 9f));
        controls.add(new Control("menu", TYPE_BUTTON, "ESC",
                59f, 5f, 9f, 9f));

        controls.add(new Control("attack", TYPE_BUTTON, "✕",
                78f, 65f, 12f, 12f));
        controls.add(new Control("use", TYPE_BUTTON, "●",
                78f, 80f, 12f, 12f));
        controls.add(new Control("jump", TYPE_BUTTON, "▲",
                64f, 64f, 11f, 11f));
        controls.add(new Control("sneak", TYPE_BUTTON, "▼",
                64f, 80f, 11f, 11f));
        controls.add(new Control("sprint", TYPE_BUTTON, "⚡",
                50f, 82f, 10f, 10f));

        controls.add(new Control("inventory", TYPE_BUTTON, "E",
                91f, 73f, 8f, 9f));
        controls.add(new Control("drop", TYPE_BUTTON, "Q",
                91f, 49f, 8f, 9f));
        // Nine compact hotbar slots along the bottom edge.
        for (int slot = 1; slot <= 9; slot++) {
            controls.add(new Control("hotbar" + slot, TYPE_BUTTON,
                    String.valueOf(slot), 28f + (slot - 1) * 7f, 91f, 6f, 7f));
        }

        controls.add(new Control("fps", TYPE_FPS, "FPS",
                3f, 92f, 16f, 6f));
    }

    public List<Control> getControls() {
        return controls;
    }

    public Control getControl(String id) {

        for (Control control : controls) {

            if (control.getId().equals(id)) {
                return control;
            }
        }

        return null;
    }

    public void setVisible(String id, boolean visible) {

        Control control = getControl(id);

        if (control != null) {
            control.setVisible(visible);
        }
    }

    public void resetToDefault() {
        loadDefaultLayout();
    }

    public void save(Context context) {

        try {

            JSONArray array = new JSONArray();

            for (Control control : controls) {

                JSONObject object = new JSONObject();

                object.put("id", control.getId());
                object.put("type", control.getType());
                object.put("label", control.getLabel());

                object.put("x", control.getX());
                object.put("y", control.getY());

                object.put("width", control.getWidth());
                object.put("height", control.getHeight());

                object.put("opacity", control.getOpacity());
                object.put("visible", control.isVisible());

                array.put(object);
            }

            context.getSharedPreferences(
                    PREFS,
                    Context.MODE_PRIVATE
            )
            .edit()
            .putString(KEY_LAYOUT, array.toString())
            .putInt(KEY_LAYOUT_VERSION, CURRENT_LAYOUT_VERSION)
            .apply();

        } catch (Exception ignored) {
        }
    }

    public boolean load(Context context) {

        String saved = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
        )
        .getString(KEY_LAYOUT, null);

        if (saved == null) {
            return false;
        }

        // Preserve saved positions, sizes, opacity and visibility across
        // layout upgrades. Only missing controls are appended below.
        try {

            JSONArray array = new JSONArray(saved);

            controls.clear();

            for (int i = 0; i < array.length(); i++) {

                JSONObject object = array.getJSONObject(i);

                Control control = new Control(
                        object.getString("id"),
                        object.getString("type"),
                        object.getString("label"),
                        (float) object.getDouble("x"),
                        (float) object.getDouble("y"),
                        (float) object.getDouble("width"),
                        (float) object.getDouble("height")
                );

                control.setSize(
                        (float) object.optDouble("width", 12f),
                        (float) object.optDouble("height", 12f)
                );
                control.setPosition(
                        (float) object.optDouble("x", 0f),
                        (float) object.optDouble("y", 0f)
                );
                control.setOpacity(
                        (float) object.optDouble("opacity", 1.0)
                );

                control.setVisible(
                        object.optBoolean(
                                "visible",
                                true
                        )
                );

                controls.add(control);
            }

            // Upgrade the previously shipped 8-button layout in-place. Keep
            // the user's existing action-button positions and visibility,
            // replace the old split left/right buttons with one joystick,
            // then append the Mojo-style utility controls that were missing.
            upgradeLegacyControlLayout();
            save(context);
            return true;

        } catch (Exception e) {

            loadDefaultLayout();

            return false;
        }
    }

    private void upgradeLegacyControlLayout() {
        if (getControl("move") == null) {
            Control oldLeft = getControl("left");
            Control oldRight = getControl("right");
            float x = oldLeft != null ? oldLeft.getX()
                    : oldRight != null ? oldRight.getX() : 5f;
            float y = oldLeft != null ? oldLeft.getY()
                    : oldRight != null ? oldRight.getY() : 67f;
            if (oldLeft != null) controls.remove(oldLeft);
            if (oldRight != null) controls.remove(oldRight);
            controls.add(0, new Control("move", TYPE_JOYSTICK, "●",
                    x, y, 24f, 24f));
        }

        addMissing("keyboard", "⌨", 4f, 5f, 9f, 9f);
        addMissing("chat", "T", 15f, 5f, 9f, 9f);
        addMissing("debug", "F3", 26f, 5f, 9f, 9f);
        addMissing("tab", "TAB", 37f, 5f, 9f, 9f);
        addMissing("third", "F5", 48f, 5f, 9f, 9f);
        addMissing("menu", "ESC", 59f, 5f, 9f, 9f);
        addMissing("sprint", "⚡", 50f, 82f, 10f, 10f);
        addMissing("inventory", "E", 91f, 73f, 8f, 9f);
        addMissing("drop", "Q", 91f, 49f, 8f, 9f);
        // Add missing hotbar slots without moving controls already customized
        // by the user on an earlier layout version.
        for (int slot = 1; slot <= 9; slot++) {
            addMissing("hotbar" + slot, String.valueOf(slot),
                    28f + (slot - 1) * 7f, 91f, 6f, 7f);
        }
    }

    private void addMissing(String id, String label,
                            float x, float y, float width, float height) {
        if (getControl(id) == null) {
            controls.add(new Control(id, TYPE_BUTTON, label,
                    x, y, width, height));
        }
    }

    public static class Control {

        private final String id;
        private final String type;
        private final String label;

        private float x;
        private float y;
        private float width;
        private float height;

        private float opacity = 1.0f;

        private boolean visible = true;
        private boolean enabled = true;

        public Control(
                String id,
                String type,
                String label,
                float x,
                float y,
                float width,
                float height
        ) {

            this.id = id;
            this.type = type;
            this.label = label;

            this.x = x;
            this.y = y;

            this.width = width;
            this.height = height;
        }

        public String getId() {
            return id;
        }

        public String getType() {
            return type;
        }

        public String getLabel() {
            return label;
        }

        public float getX() {
            return x;
        }

        public float getY() {
            return y;
        }

        public float getWidth() {
            return width;
        }

        public float getHeight() {
            return height;
        }

        public float getOpacity() {
            return opacity;
        }

        public boolean isVisible() {
            return visible;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setPosition(float x, float y) {
            float safeWidth = clamp(width, 6f, 25f);
            float safeHeight = clamp(height, 6f, 25f);
            this.x = clamp(x, 0f, 100f - safeWidth);
            this.y = clamp(y, 0f, 100f - safeHeight);
        }

        public void setSize(float width, float height) {
            this.width = clamp(width, 6f, 25f);
            this.height = clamp(height, 6f, 25f);
            this.x = clamp(x, 0f, 100f - this.width);
            this.y = clamp(y, 0f, 100f - this.height);
        }

        private static float clamp(float value, float min, float max) {
            if (Float.isNaN(value) || Float.isInfinite(value)) return min;
            return Math.max(min, Math.min(max, value));
        }

        public void setOpacity(
                float opacity
        ) {

            this.opacity = Math.max(
                    0f,
                    Math.min(1f, opacity)
            );
        }

        public void setVisible(
                boolean visible
        ) {

            this.visible = visible;
        }

        public void setEnabled(
                boolean enabled
        ) {

            this.enabled = enabled;
        }

        public RectF getBounds(
                float screenWidth,
                float screenHeight
        ) {

            float left =
                    screenWidth * (x / 100f);

            float top =
                    screenHeight * (y / 100f);

            float right =
                    left +
                    screenWidth * (width / 100f);

            float bottom =
                    top +
                    screenHeight * (height / 100f);

            return new RectF(
                    left,
                    top,
                    right,
                    bottom
            );
        }
    }
}
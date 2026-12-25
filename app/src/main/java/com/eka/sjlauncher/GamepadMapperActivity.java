package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SJ-native gamepad binding screen.
 *
 * Captures Android gamepad buttons and axes without depending on Mojo's
 * GamepadHandler, CallbackBridge or platform classes.
 */
public final class GamepadMapperActivity extends Activity {
    private static final String PREFS = "SJLauncher";
    private static final String PREFIX = "sj_gamepad_binding_";
    private static final String[] BINDINGS = {
            "A", "B", "X", "Y", "L1", "R1", "L2", "R2",
            "L3", "R3", "START", "SELECT", "DPAD_UP", "DPAD_DOWN",
            "DPAD_LEFT", "DPAD_RIGHT"
    };

    private final Map<String, TextView> valueViews = new LinkedHashMap<>();
    private String pendingBinding;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(18));
        root.setFocusableInTouchMode(true);
        root.setBackgroundColor(0xFF071A2B);

        TextView title = new TextView(this);
        title.setText("Gamepad Mapping");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(21);
        title.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(52)));

        TextView hint = new TextView(this);
        hint.setText("Select a binding, then press the physical gamepad button.");
        hint.setTextColor(0xFFB8C8D8);
        hint.setTextSize(13);
        root.addView(hint, new LinearLayout.LayoutParams(-1, dp(48)));

        for (String name : BINDINGS) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOrientation(LinearLayout.HORIZONTAL);
            TextView label = new TextView(this);
            label.setText(name);
            label.setTextColor(0xFFFFFFFF);
            label.setTextSize(14);
            row.addView(label, new LinearLayout.LayoutParams(0, dp(48), 1));

            TextView value = new TextView(this);
            value.setText(readBinding(name));
            value.setTextColor(0xFF00B7FF);
            value.setTextSize(13);
            value.setGravity(Gravity.CENTER);
            valueViews.put(name, value);
            row.addView(value, new LinearLayout.LayoutParams(dp(105), dp(48)));

            Button capture = new Button(this);
            capture.setText("Set");
            capture.setOnClickListener(v -> {
                pendingBinding = name;
                hint.setText("Press the physical button for " + name + "…");
                root.requestFocus();
            });
            row.addView(capture, new LinearLayout.LayoutParams(dp(76), dp(48)));
            root.addView(row, new LinearLayout.LayoutParams(-1, dp(52)));
        }

        Button reset = new Button(this);
        reset.setText("Reset mappings");
        reset.setOnClickListener(v -> {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().clear().apply();
            for (String name : BINDINGS) valueViews.get(name).setText("Not set");
            pendingBinding = null;
            hint.setText("Select a binding, then press the physical gamepad button.");
            Toast.makeText(this, "Gamepad mappings reset", Toast.LENGTH_SHORT).show();
        });
        root.addView(reset, new LinearLayout.LayoutParams(-1, dp(52)));

        setContentView(root);
        root.requestFocus();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (pendingBinding != null && event.getAction() == KeyEvent.ACTION_DOWN
                && isGamepadSource(event.getSource())) {
            saveBinding(pendingBinding, "KEY:" + event.getKeyCode());
            pendingBinding = null;
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (pendingBinding != null && event.getAction() == MotionEvent.ACTION_MOVE
                && (event.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
            int[] axes = { MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z,
                    MotionEvent.AXIS_RZ, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y,
                    MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_RTRIGGER };
            for (int axis : axes) {
                float value = event.getAxisValue(axis);
                if (Math.abs(value) > 0.65f) {
                    saveBinding(pendingBinding, "AXIS:" + axis + ":" + (value > 0 ? 1 : -1));
                    pendingBinding = null;
                    return true;
                }
            }
        }
        return super.onGenericMotionEvent(event);
    }

    private boolean isGamepadSource(int source) {
        return (source & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                || (source & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
    }

    private String readBinding(String name) {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getString(PREFIX + name, "Not set");
    }

    private void saveBinding(String name, String value) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(PREFIX + name, value).apply();
        TextView view = valueViews.get(name);
        if (view != null) view.setText(value);
        Toast.makeText(this, name + " mapped", Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
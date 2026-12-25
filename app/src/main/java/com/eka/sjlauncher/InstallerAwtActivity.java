package com.eka.sjlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.eka.sjlauncher.awt.AwtBridge;
import com.eka.sjlauncher.awt.AwtSurfaceView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

public final class InstallerAwtActivity extends AppCompatActivity {
    private AwtSurfaceView surface;
    private EditText keyboardInput;
    private TextView output;
    private ScrollView logScroll;
    private boolean virtualMouse;
    private float lastTouchX;
    private float lastTouchY;
    private float virtualX = AwtSurfaceView.CANVAS_WIDTH / 2f;
    private float virtualY = AwtSurfaceView.CANVAS_HEIGHT / 2f;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        AwtBridge.initialize(this);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        surface = new AwtSurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Match MojoLauncher's installer overlay: three utility buttons at
        // the upper-left and three window controls at the upper-right.
        LinearLayout leftTop = panel();
        addButton(leftTop, "KEYBOARD", v -> showKeyboard(), 104, 56);
        addButton(leftTop, "COPY", v -> sendShortcut(KeyEvent.KEYCODE_C), 104, 56);
        addButton(leftTop, "PASTE", v -> sendShortcut(KeyEvent.KEYCODE_V), 104, 56);
        FrameLayout.LayoutParams leftTopParams = new FrameLayout.LayoutParams(
                dp(104), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        leftTopParams.leftMargin = dp(30);
        leftTopParams.topMargin = dp(2);
        root.addView(leftTop, leftTopParams);

        LinearLayout rightTop = panel();
        addButton(rightTop, "FORCE CLOSE", v -> confirmForceClose(), 112, 56);
        addButton(rightTop, "LOG OUTPUT", v -> toggleOutput(), 104, 56);
        addButton(rightTop, "MOUSE", v -> toggleVirtualMouse(), 104, 56);
        FrameLayout.LayoutParams rightTopParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        rightTopParams.rightMargin = dp(2);
        rightTopParams.topMargin = dp(0);
        root.addView(rightTop, rightTopParams);

        LinearLayout leftBottom = panel();
        addButton(leftBottom, "PRI", v -> clickMouse(MotionEvent.BUTTON_PRIMARY), 104, 56);
        addButton(leftBottom, "SEC", v -> clickMouse(MotionEvent.BUTTON_SECONDARY), 104, 56);
        FrameLayout.LayoutParams leftBottomParams = new FrameLayout.LayoutParams(
                dp(104), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        leftBottomParams.leftMargin = dp(28);
        leftBottomParams.bottomMargin = dp(0);
        root.addView(leftBottom, leftBottomParams);

        GridLayout arrows = new GridLayout(this);
        arrows.setColumnCount(2);
        arrows.setRowCount(2);
        arrows.setPadding(dp(4), dp(4), dp(4), dp(4));
        addButton(arrows, "▲", v -> AwtBridge.nativeMoveWindow(0, -10), 56, 56);
        addButton(arrows, "▶", v -> AwtBridge.nativeMoveWindow(10, 0), 56, 56);
        addButton(arrows, "▼", v -> AwtBridge.nativeMoveWindow(0, 10), 56, 56);
        addButton(arrows, "◀", v -> AwtBridge.nativeMoveWindow(-10, 0), 56, 56);
        FrameLayout.LayoutParams arrowsParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        arrowsParams.rightMargin = dp(2);
        arrowsParams.bottomMargin = dp(0);
        root.addView(arrows, arrowsParams);

        output = new TextView(this);
        output.setTextColor(0xffeeeeee);
        output.setTextSize(12);
        output.setPadding(dp(12), dp(12), dp(12), dp(12));
        output.setText("Installer output will appear here when available.");
        output.setBackgroundColor(0xee000000);
        logScroll = new ScrollView(this);
        logScroll.addView(output);
        logScroll.setVisibility(View.GONE);
        FrameLayout.LayoutParams logParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(220), Gravity.BOTTOM);
        root.addView(logScroll, logParams);

        keyboardInput = new EditText(this);
        keyboardInput.setSingleLine(true);
        keyboardInput.setTextColor(Color.WHITE);
        keyboardInput.setHintTextColor(0xff9bb2c5);
        keyboardInput.setHint("Type for installer");
        keyboardInput.setAlpha(0.02f);
        FrameLayout.LayoutParams keyboardParams = new FrameLayout.LayoutParams(dp(2), dp(2),
                Gravity.BOTTOM | Gravity.START);
        root.addView(keyboardInput, keyboardParams);
        keyboardInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (count > 0) AwtBridge.nativeTypeChars(s.subSequence(start, start + count).toString());
            }
            @Override public void afterTextChanged(android.text.Editable editable) {
                if (editable.length() > 0) editable.clear();
            }
        });

        surface.setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            float x = event.getX();
            float y = event.getY();
            if (action == MotionEvent.ACTION_DOWN) {
                lastTouchX = x;
                lastTouchY = y;
            }
            if (virtualMouse && action == MotionEvent.ACTION_MOVE) {
                float scaleX = AwtSurfaceView.CANVAS_WIDTH / (float) Math.max(1, view.getWidth());
                float scaleY = AwtSurfaceView.CANVAS_HEIGHT / (float) Math.max(1, view.getHeight());
                virtualX = clamp(virtualX + (x - lastTouchX) * scaleX, 0, AwtSurfaceView.CANVAS_WIDTH);
                virtualY = clamp(virtualY + (y - lastTouchY) * scaleY, 0, AwtSurfaceView.CANVAS_HEIGHT);
                AwtBridge.nativeSendCursorPos((int) virtualX, (int) virtualY);
            } else if (!virtualMouse) {
                virtualX = clamp(x / Math.max(1f, view.getWidth()) * AwtSurfaceView.CANVAS_WIDTH,
                        0, AwtSurfaceView.CANVAS_WIDTH);
                virtualY = clamp(y / Math.max(1f, view.getHeight()) * AwtSurfaceView.CANVAS_HEIGHT,
                        0, AwtSurfaceView.CANVAS_HEIGHT);
                AwtBridge.nativeSendCursorPos((int) virtualX, (int) virtualY);
            }
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                AwtBridge.nativeSendMouseEvent(MotionEvent.BUTTON_PRIMARY, 1, 0);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                    || action == MotionEvent.ACTION_POINTER_UP) {
                AwtBridge.nativeSendMouseEvent(MotionEvent.BUTTON_PRIMARY, 0, 0);
            }
            lastTouchX = x;
            lastTouchY = y;
            return true;
        });
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        if (surface != null && surface.isRenderingReady()) AwtBridge.markUiReady(this);
    }

    private LinearLayout panel() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void addButton(android.view.ViewGroup parent, String label,
                           View.OnClickListener listener, int widthDp, int heightDp) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setPadding(dp(3), 0, dp(3), 0);
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xff383838);
        background.setCornerRadius(0);
        button.setBackground(background);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setOnClickListener(listener);
        android.view.ViewGroup.MarginLayoutParams params =
                new android.view.ViewGroup.MarginLayoutParams(dp(widthDp), dp(heightDp));
        params.bottomMargin = dp(2);
        parent.addView(button, params);
    }

    private void showKeyboard() {
        keyboardInput.requestFocus();
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) manager.showSoftInput(keyboardInput, InputMethodManager.SHOW_IMPLICIT);
    }

    private void sendShortcut(int key) {
        AwtBridge.nativeSendKeyEvent(KeyEvent.KEYCODE_CTRL_LEFT, 1, 0, 0);
        AwtBridge.nativeSendKeyEvent(key, 1, 1, 0);
        AwtBridge.nativeSendKeyEvent(key, 0, 1, 0);
        AwtBridge.nativeSendKeyEvent(KeyEvent.KEYCODE_CTRL_LEFT, 0, 0, 0);
    }

    private void clickMouse(int button) {
        AwtBridge.nativeSendMouseEvent(button, 1, 0);
        AwtBridge.nativeSendMouseEvent(button, 0, 0);
    }

    private void toggleVirtualMouse() {
        virtualMouse = !virtualMouse;
        Toast.makeText(this, virtualMouse ? "Virtual mouse on" : "Virtual mouse off",
                Toast.LENGTH_SHORT).show();
    }

    private void confirmForceClose() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Stop installer?")
                .setMessage("This will stop the current installer process.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Force close", (dialog, which) -> {
                    finish();
                    android.os.Process.killProcess(android.os.Process.myPid());
                }).show();
    }

    private void toggleOutput() {
        if (logScroll == null) return;
        boolean show = logScroll.getVisibility() != View.VISIBLE;
        logScroll.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            StringBuilder text = new StringBuilder();
            appendFile(text, new File(getCacheDir(), "sj-forge-installer-error.txt"));
            appendFile(text, new File(getCacheDir(), "sj-forge-installer-agent-error.txt"));
            if (text.length() == 0) text.append("Installer is running. The AWT window displays its live installer UI.");
            output.setText(text.toString());
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void appendFile(StringBuilder target, File file) {
        if (!file.isFile()) return;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) target.append(line).append('\n');
        } catch (Exception ignored) { }
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        return AwtBridge.nativeSendKeyEvent(keyCode, 1, 0, event.getUnicodeChar())
                || super.onKeyDown(keyCode, event);
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        return AwtBridge.nativeSendKeyEvent(keyCode, 0, 0, event.getUnicodeChar())
                || super.onKeyUp(keyCode, event);
    }
}

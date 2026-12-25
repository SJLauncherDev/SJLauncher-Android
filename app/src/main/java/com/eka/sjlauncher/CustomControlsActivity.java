package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class CustomControlsActivity extends Activity {

    private FrameLayout controlEditor;
    private int customButtonNumber = 1;
    private boolean editMode = true;

    private final List<View> controls = new ArrayList<>();
    private int staticControlCount;

    private static final String PREFS = "SJLauncher";
    private static final String KEY_LAYOUT = "controlmap_json";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_controls);

        controlEditor = findViewById(R.id.controlEditor);
        controlEditor.setClipChildren(false);
        controlEditor.setClipToPadding(false);

        registerExistingControls();
        staticControlCount = controls.size();

        View settings = findViewById(R.id.btnControlSettings);
        if (settings != null) {
            settings.setOnClickListener(v -> showContextMenu(v));
        }

        loadControlmap(false);
        updateNextButtonNumber();
    }

    private void registerExistingControls() {
        int[] ids = {
                R.id.controlDebug, R.id.controlChat,
                R.id.controlKeyboard, R.id.controlTab,
                R.id.controlThird, R.id.controlPri,
                R.id.controlUp, R.id.controlSec,
                R.id.controlLeft, R.id.controlCenter,
                R.id.controlRight, R.id.controlGui,
                R.id.controlDown, R.id.controlInv,
                R.id.controlMouse, R.id.controlSmall
        };

        for (int id : ids) {
            View view = findViewById(id);
            if (view != null) {
                controls.add(view);
                makeDraggable(view);
            }
        }
    }

    private void makeDraggable(View view) {
        final int touchSlop =
                ViewConfiguration.get(this).getScaledTouchSlop();

        view.setOnTouchListener(new View.OnTouchListener() {
            float downRawX, downRawY;
            float startX, startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!editMode) return false;

                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = v.getTranslationX();
                        startY = v.getTranslationY();
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;

                        if (Math.abs(dx) > touchSlop ||
                                Math.abs(dy) > touchSlop) {
                            moved = true;
                        }

                        if (moved) {
                            v.setTranslationX(startX + dx);
                            v.setTranslationY(startY + dy);
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (moved) {
                            // Persist the final position after a drag so it
                            // survives leaving and reopening the editor.
                            saveControlmap();
                        } else {
                            showButtonOptions(v);
                            v.performClick();
                        }
                        return true;

                    case MotionEvent.ACTION_CANCEL:
                        if (moved) {
                            // Android may cancel a drag when the parent takes
                            // over the gesture; retain the last visible position.
                            saveControlmap();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void showButtonOptions(View target) {
        final boolean isDrawer = "sj-control:drawer".contentEquals(target.getContentDescription());
        String[] options = isDrawer
                ? new String[]{"Edit label", "Resize", "Change opacity", "Remove"}
                : new String[]{"Edit label", "Resize", "Change opacity", "Change keybind", "Remove"};

        new AlertDialog.Builder(this)
                .setTitle(getLabel(target))
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            editLabel(target);
                            break;
                        case 1:
                            showResizeDialog(target);
                            break;
                        case 2:
                            showOpacityDialog(target);
                            break;
                        case 3:
                            if (!isDrawer) showKeybindDialog(target);
                            else { target.setVisibility(View.GONE); saveControlmap(); }
                            break;
                        case 4:
                            new AlertDialog.Builder(this)
                                    .setTitle("Remove control?")
                                    .setMessage("இந்த control-ஐ மறைக்க வேண்டுமா?")
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Remove",
                                            (d, w) -> {
                                                target.setVisibility(View.GONE);
                                                saveControlmap();
                                            })
                                    .show();
                            break;
                    }
                })
                .show();
    }

    private String getLabel(View view) {
        if (view instanceof TextView) {
            return ((TextView) view).getText().toString();
        }
        Object description = view.getContentDescription();
        if (description != null && description.toString().startsWith("sj-control:")) {
            return description.toString().substring("sj-control:".length()).toUpperCase();
        }
        return "Control";
    }

    private void editLabel(View target) {
        if (!(target instanceof TextView)) {
            Toast.makeText(this, "இந்த control-க்கு label இல்லை",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(getLabel(target));

        new AlertDialog.Builder(this)
                .setTitle("Edit label")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String value = input.getText().toString().trim();
                    if (!value.isEmpty()) {
                        ((TextView) target).setText(value);
                        saveControlmap();
                    }
                })
                .show();
    }

    private void showResizeDialog(View target) {
        String[] sizes = {"Small", "Medium", "Large"};

        new AlertDialog.Builder(this)
                .setTitle("Resize control")
                .setSingleChoiceItems(sizes, 1, (dialog, which) -> {
                    int width;
                    int height;

                    if (which == 0) {
                        width = dp(44);
                        height = dp(36);
                    } else if (which == 1) {
                        width = dp(68);
                        height = dp(52);
                    } else {
                        width = dp(96);
                        height = dp(72);
                    }

                    ViewGroup.LayoutParams lp = target.getLayoutParams();
                    lp.width = width;
                    lp.height = height;
                    target.setLayoutParams(lp);
                    saveControlmap();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showOpacityDialog(View target) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(12), dp(22), dp(8));

        SeekBar seek = new SeekBar(this);
        seek.setMax(100);
        seek.setProgress((int) (target.getAlpha() * 100));
        box.addView(seek);

        new AlertDialog.Builder(this)
                .setTitle("Control opacity")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    target.setAlpha(seek.getProgress() / 100f);
                    saveControlmap();
                })
                .show();
    }

    private void showKeybindDialog(View target) {
        String[] keys = {
                "W", "A", "S", "D", "Q", "E", "R", "F", "G", "H", "I", "J", "K", "L",
                "Z", "X", "C", "V", "B", "N", "M", "O", "P", "U", "Y", "T",
                "Space", "Shift",
                "Ctrl", "Esc", "Enter", "Tab",
                "Left Mouse", "Right Mouse", "Middle Mouse",
                "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8",
                "F9", "F10", "F11", "F12",
                "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
                "Up", "Down", "Left", "Right", "Alt", "Unassigned"
        };

        new AlertDialog.Builder(this)
                .setTitle("Choose keybind")
                .setItems(keys, (dialog, which) -> {
                    target.setTag("keybind:" + keys[which]);
                    Toast.makeText(this,
                            "Editor keybind: " + keys[which],
                            Toast.LENGTH_SHORT).show();
                    saveControlmap();
                })
                .show();
    }

    private void showContextMenu(View anchor) {
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(2), dp(2), dp(2), dp(2));
        menu.setBackgroundColor(Color.rgb(55, 55, 55));

        addMenuItem(menu, "Add button", this::addButton);
        addMenuItem(menu, "Add button drawer", this::addButtonDrawer);
        addMenuItem(menu, "Add joystick", this::addJoystick);
        addMenuItem(menu, "Load", () -> loadControlmap(true));
        addMenuItem(menu, "Save", this::saveControlmap);
        addMenuItem(menu, "Select default controlmap",
                this::showDefaultControlMapDialog);
        addMenuItem(menu, "Export controlmap", this::exportControlmap);
        addMenuItem(menu, "Import controlmap", this::importControlmap);
        addMenuItem(menu, editMode ? "Lock controls" : "Edit controls",
                () -> {
                    editMode = !editMode;
                    Toast.makeText(this,
                            editMode ? "Edit mode" : "Controls locked",
                            Toast.LENGTH_SHORT).show();
                });

        // Mojo editor uses a right-side navigation drawer rather than a
        // small anchored popup. Keep the existing menu actions, but present
        // them as a full-height drawer so the editor canvas remains visible.
        TextView drawerHeader = new TextView(this);
        drawerHeader.setText("CONTROL EDITOR");
        drawerHeader.setTextColor(Color.rgb(0, 183, 255));
        drawerHeader.setTextSize(13);
        drawerHeader.setTypeface(null, android.graphics.Typeface.BOLD);
        drawerHeader.setGravity(Gravity.CENTER_VERTICAL);
        drawerHeader.setPadding(dp(18), 0, dp(12), 0);
        drawerHeader.setBackgroundColor(Color.rgb(11, 33, 52));
        menu.addView(drawerHeader, 0, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        PopupWindow popup = new PopupWindow(
                menu, dp(280), ViewGroup.LayoutParams.MATCH_PARENT, true);

        popup.setBackgroundDrawable(
                new ColorDrawable(Color.rgb(7, 26, 43)));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(12));

        popup.showAtLocation(
                controlEditor,
                Gravity.TOP | Gravity.RIGHT,
                0,
                0);
    }

    private void addMenuItem(LinearLayout parent, String label,
                             Runnable action) {
        TextView item = new TextView(this);
        item.setText(label);
        item.setTextColor(Color.WHITE);
        item.setTextSize(14);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(16), 0, dp(12), 0);
        item.setBackgroundColor(Color.rgb(55, 55, 55));
        item.setOnClickListener(v -> action.run());

        parent.addView(item, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(80, 80, 80));
        parent.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private void updateNextButtonNumber() {
        int max = 0;
        for (View view : controls) {
            String label = getLabel(view);
            if (label.startsWith("BUTTON ")) {
                try {
                    max = Math.max(max, Integer.parseInt(label.substring(7).trim()));
                } catch (NumberFormatException ignored) { }
            } else if (label.matches("B[0-9]+")) {
                try {
                    max = Math.max(max, Integer.parseInt(label.substring(1)));
                } catch (NumberFormatException ignored) { }
            }
        }
        customButtonNumber = max + 1;
    }

    private void addButton() {
        TextView button = createTextControl("BUTTON " + customButtonNumber++);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(82), dp(48), Gravity.TOP | Gravity.LEFT);
        button.setContentDescription("sj-control:button");
        button.setTag("keybind:Unassigned");
        controlEditor.addView(button, lp);
        button.setTranslationX(dp(120));
        button.setTranslationY(dp(150));
        controls.add(button);
        makeDraggable(button);
        saveControlmap();
    }

    private void addButtonDrawer() {
        // A drawer is a movable header with child controls. Children remain
        // separate entries in the shared editor/runtime control-map.
        final String group = "drawer_" + System.currentTimeMillis() + "_" + controls.size();
        TextView header = createTextControl("⋮");
        header.setContentDescription("sj-control:drawer");
        header.setTag("drawer-group:" + group);
        FrameLayout.LayoutParams headerLp = new FrameLayout.LayoutParams(
                dp(52), dp(48), Gravity.TOP | Gravity.LEFT);
        headerLp.leftMargin = dp(100);
        headerLp.topMargin = dp(230);
        controlEditor.addView(header, headerLp);
        controls.add(header);
        makeDraggable(header);

        String[] labels = {"1", "2", "3", "4"};
        String[] keys = {"1", "2", "3", "4"};
        for (int i = 0; i < labels.length; i++) {
            TextView child = createTextControl(labels[i]);
            child.setContentDescription("sj-control:subbutton:" + group);
            child.setTag("keybind:" + keys[i]);
            FrameLayout.LayoutParams childLp = new FrameLayout.LayoutParams(
                    dp(52), dp(48), Gravity.TOP | Gravity.LEFT);
            childLp.leftMargin = dp(100);
            childLp.topMargin = dp(230 + (i + 1) * 52);
            controlEditor.addView(child, childLp);
            controls.add(child);
            makeDraggable(child);
        }
        saveControlmap();
    }

    private void addJoystick() {
        FrameLayout joystick = new FrameLayout(this);
        joystick.setContentDescription("sj-control:joystick");
        joystick.setBackground(createJoystickBackground());

        TextView center = createTextControl("●");
        center.setTextSize(22);
        center.setBackground(createJoystickCenter());

        joystick.addView(center, new FrameLayout.LayoutParams(
                dp(48), dp(48), Gravity.CENTER));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(120), dp(120), Gravity.TOP | Gravity.LEFT);
        lp.leftMargin = dp(220);
        lp.topMargin = dp(180);

        controlEditor.addView(joystick, lp);
        controls.add(joystick);
        makeDraggable(joystick);
        saveControlmap();
    }

    private TextView createTextControl(String label) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextColor(Color.WHITE);
        view.setTextSize(12);
        view.setGravity(Gravity.CENTER);
        view.setBackground(createControlBackground());
        return view;
    }

    private void saveControlmap() {
        try {
            JSONArray array = new JSONArray();

            for (View view : controls) {
                JSONObject obj = new JSONObject();
                obj.put("label", getLabel(view));
                Object description = view.getContentDescription();
                String controlDescription = description == null ? "" : description.toString().replace("sj-control:", "");
                obj.put("kind", controlDescription.startsWith("subbutton:") ? controlDescription : controlDescription);
                obj.put("translationX", (double) view.getTranslationX());
                obj.put("translationY", (double) view.getTranslationY());
                ViewGroup.LayoutParams rawParams = view.getLayoutParams();
                if (rawParams instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams frameParams = (FrameLayout.LayoutParams) rawParams;
                    obj.put("marginLeft", frameParams.leftMargin);
                    obj.put("marginTop", frameParams.topMargin);
                }
                obj.put("width", rawParams.width);
                obj.put("height", view.getLayoutParams().height);
                obj.put("visibility", view.getVisibility());
                obj.put("alpha", (double) view.getAlpha());

                Object tag = view.getTag();
                obj.put("tag", tag == null ? "" : tag.toString());
                if (controlDescription.startsWith("subbutton:")) {
                    obj.put("group", controlDescription.substring("subbutton:".length()));
                } else if ("drawer".equals(controlDescription) && tag != null
                        && tag.toString().startsWith("drawer-group:")) {
                    obj.put("group", tag.toString().substring("drawer-group:".length()));
                }

                array.put(obj);
            }

            getSharedPreferences(PREFS, MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAYOUT, array.toString())
                    .putBoolean("control_layout_saved", true)
                    .apply();

            Toast.makeText(this, "Controlmap saved",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Save failed: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void loadControlmap(boolean showMessage) {
        String json = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_LAYOUT, null);
        if (json == null) {
            if (showMessage) Toast.makeText(this, "No saved controlmap", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            JSONArray array = new JSONArray(json);
            clearDynamicControls();
            // Keep one view slot for every saved JSON entry. Skipping an
            // unknown entry must not shift later settings onto another control.
            List<View> loadedViews = new ArrayList<>(controls);
            for (int i = staticControlCount; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) {
                    loadedViews.add(null);
                    continue;
                }
                String kind = obj.optString("kind", "");
                String label = obj.optString("label", "");
                View dynamic;
                if ("joystick".equals(kind)) {
                    FrameLayout joystick = new FrameLayout(this);
                    joystick.setContentDescription("sj-control:joystick");
                    joystick.setBackground(createJoystickBackground());
                    TextView center = createTextControl("●");
                    center.setTextSize(22);
                    center.setBackground(createJoystickCenter());
                    joystick.addView(center, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));
                    dynamic = joystick;
                } else if ("drawer".equals(kind)) {
                    TextView header = createTextControl(label.isEmpty() ? "⋮" : label);
                    header.setContentDescription("sj-control:drawer");
                    dynamic = header;
                } else if (kind.startsWith("subbutton:")) {
                    TextView child = createTextControl(label.isEmpty() ? "1" : label);
                    child.setContentDescription("sj-control:" + kind);
                    dynamic = child;
                } else if ("button".equals(kind) || label.startsWith("BUTTON ") || label.matches("B[0-9]+")) {
                    TextView button = createTextControl(label.isEmpty() ? "BUTTON" : label);
                    button.setContentDescription("sj-control:button");
                    dynamic = button;
                } else {
                    loadedViews.add(null);
                    continue;
                }

                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        obj.optInt("width", "joystick".equals(kind) ? dp(120) : dp(52)),
                        obj.optInt("height", "joystick".equals(kind) ? dp(120) : dp(48)),
                        Gravity.TOP | Gravity.LEFT);
                lp.leftMargin = obj.optInt("marginLeft", 0);
                lp.topMargin = obj.optInt("marginTop", 0);
                controlEditor.addView(dynamic, lp);
                controls.add(dynamic);
                loadedViews.add(dynamic);
                makeDraggable(dynamic);
            }
            updateNextButtonNumber();
            int count = Math.min(array.length(), loadedViews.size());
            for (int i = 0; i < count; i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) continue;
                View view = loadedViews.get(i);
                if (view == null) continue;
                view.setTranslationX((float) obj.optDouble("translationX", 0));
                view.setTranslationY((float) obj.optDouble("translationY", 0));
                ViewGroup.LayoutParams lp = view.getLayoutParams();
                if (lp != null) {
                    int width = obj.optInt("width", lp.width);
                    int height = obj.optInt("height", lp.height);
                    if (width > 0) lp.width = width;
                    if (height > 0) lp.height = height;
                    if (lp instanceof FrameLayout.LayoutParams) {
                        FrameLayout.LayoutParams fp = (FrameLayout.LayoutParams) lp;
                        fp.leftMargin = obj.optInt("marginLeft", fp.leftMargin);
                        fp.topMargin = obj.optInt("marginTop", fp.topMargin);
                    }
                    view.setLayoutParams(lp);
                }
                int savedVisibility = obj.optInt("visibility", View.VISIBLE);
                view.setVisibility(savedVisibility == View.VISIBLE
                        || savedVisibility == View.INVISIBLE || savedVisibility == View.GONE
                        ? savedVisibility : View.VISIBLE);
                view.setAlpha(Math.max(0f, Math.min(1f,
                        (float) obj.optDouble("alpha", 1.0))));
                String tag = obj.optString("tag", "");
                if (tag.isEmpty() && "drawer".equals(obj.optString("kind", ""))) {
                    String group = obj.optString("group", "");
                    if (!group.isEmpty()) tag = "drawer-group:" + group;
                }
                if (tag.isEmpty() && ("button".equals(obj.optString("kind", ""))
                        || obj.optString("kind", "").startsWith("subbutton:"))) {
                    tag = "keybind:Unassigned";
                }
                view.setTag(tag.isEmpty() ? null : tag);
            }
            if (showMessage) Toast.makeText(this, "Controlmap loaded", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Load failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void clearDynamicControls() {
        while (controls.size() > staticControlCount) {
            View dynamic = controls.remove(controls.size() - 1);
            if (dynamic.getParent() instanceof ViewGroup) {
                ((ViewGroup) dynamic.getParent()).removeView(dynamic);
            }
        }
    }

    private void showDefaultControlMapDialog() {
        String[] maps = {"Default", "Classic", "Touch", "Custom"};

        new AlertDialog.Builder(this)
                .setTitle("Select default controlmap")
                .setSingleChoiceItems(maps, 0, (dialog, which) -> {
                    getSharedPreferences(PREFS, MODE_PRIVATE)
                            .edit()
                            .putString("default_controlmap", maps[which])
                            .apply();

                    if ("Default".equals(maps[which])) {
                        getSharedPreferences(PREFS, MODE_PRIVATE)
                                .edit().remove(KEY_LAYOUT).apply();
                        recreate();
                    }

                    Toast.makeText(this, maps[which] + " selected",
                            Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void importControlmap() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinLines(8);
        input.setMaxLines(16);
        input.setTextSize(12);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null && clipboard.hasPrimaryClip()
                && clipboard.getPrimaryClip().getItemCount() > 0) {
            CharSequence copied = clipboard.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (copied != null && copied.toString().trim().startsWith("[")) {
                input.setText(copied.toString());
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Import controlmap JSON")
                .setMessage("Paste a controlmap JSON array exported by SJ Launcher.")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Import", (dialog, which) -> {
                    String json = input.getText().toString().trim();
                    try {
                        JSONArray imported = new JSONArray(json);
                        if (imported.length() == 0) {
                            throw new IllegalArgumentException("Controlmap is empty");
                        }
                        for (int i = 0; i < imported.length(); i++) {
                            if (!(imported.opt(i) instanceof JSONObject)) {
                                throw new IllegalArgumentException(
                                        "Invalid control entry at index " + i);
                            }
                        }

                        getSharedPreferences(PREFS, MODE_PRIVATE)
                                .edit()
                                .putString(KEY_LAYOUT, imported.toString())
                                .putBoolean("control_layout_saved", true)
                                .apply();
                        loadControlmap(true);
                        Toast.makeText(this, "Controlmap imported",
                                Toast.LENGTH_SHORT).show();
                    } catch (Exception error) {
                        Toast.makeText(this,
                                "Import failed: " + error.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    private void exportControlmap() {
        String json = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_LAYOUT, "[]");

        try {
            File folder = new File(getFilesDir(), "controlmaps");
            if (!folder.exists() && !folder.mkdirs()) {
                throw new Exception("Could not create export folder");
            }

            File output = new File(folder, "sj-controlmap.json");
            try (FileOutputStream stream = new FileOutputStream(output)) {
                stream.write(json.getBytes(StandardCharsets.UTF_8));
            }

            ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("Controlmap", json));

            new AlertDialog.Builder(this)
                    .setTitle("Controlmap exported")
                    .setMessage("JSON file saved inside app storage:\n"
                            + output.getAbsolutePath()
                            + "\n\nJSON is also copied to clipboard.")
                    .setPositiveButton("OK", null)
                    .show();
        } catch (Exception e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private GradientDrawable createControlBackground() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(24, 24, 24));
        bg.setStroke(dp(1), Color.rgb(90, 90, 90));
        bg.setCornerRadius(dp(4));
        return bg;
    }

    private GradientDrawable createJoystickBackground() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(120, 20, 20, 20));
        bg.setStroke(dp(2), Color.rgb(100, 100, 100));
        bg.setShape(GradientDrawable.OVAL);
        return bg;
    }

    private GradientDrawable createJoystickCenter() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(55, 55, 55));
        bg.setShape(GradientDrawable.OVAL);
        return bg;
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    /**
     * Mojo-style editor exit flow, adapted to the SJ controlmap storage.
     * Keep the current layout when the user chooses to continue editing.
     */
    @Override
    public void onBackPressed() {
        new AlertDialog.Builder(this)
                .setTitle("Exit control editor?")
                .setMessage("Save the current control layout before leaving?")
                .setPositiveButton("Save and exit", (dialog, which) -> {
                    saveControlmap();
                    finish();
                })
                .setNegativeButton("Exit without saving", (dialog, which) -> finish())
                .setNeutralButton("Cancel", null)
                .show();
    }

}

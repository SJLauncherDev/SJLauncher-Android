package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class JavaTweaksActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        if (accountButton != null) AccountDisplayHelper.bind(accountButton, this);
    }


    private static final String PREFS_NAME = "SJLauncher";

    private static final String KEY_JAVA = "instance_java";
    private static final String KEY_RAM = "ram_allocation";
    private static final String KEY_JVM_ARGS = "jvm_arguments";

    private static final int BG = Color.rgb(7, 26, 43);
    private static final int PANEL = Color.rgb(16, 47, 61);
    private static final int GREEN = Color.rgb(0, 214, 165);
    private static final int TEXT = Color.rgb(217, 244, 255);
    private static final int DESCRIPTION = Color.rgb(154, 183, 201);

    private TextView javaSelector;
    private TextView ramValue;
    private SeekBar ramSeekBar;
    private EditText jvmArgsInput;

    private SharedPreferences prefs;
    private Button accountButton;
    private String selectedJava = "Java 21";

    private final String[] javaOptions = {
            "Java 8",
            "Java 17",
            "Java 21",
            "Java 25"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        buildLayout();
        loadSettings();
    }

    private void buildLayout() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(0, 0, 0, dp(24));

        scroll.addView(root);

        // Top bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(20), 0, dp(18), 0);

        root.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(76)));

        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextColor(GREEN);
        plus.setTextSize(42);
        plus.setGravity(Gravity.CENTER);

        topBar.addView(plus, new LinearLayout.LayoutParams(dp(48), -1));

        accountButton = new Button(this);
        AccountDisplayHelper.bind(accountButton, this);
        accountButton.setAllCaps(false);
        accountButton.setTextSize(20);
        accountButton.setTextColor(TEXT);
        accountButton.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        accountButton.setPadding(dp(12), 0, 0, 0);
        accountButton.setBackgroundColor(Color.TRANSPARENT);

        topBar.addView(accountButton, new LinearLayout.LayoutParams(0, -1, 1));

        TextView home = new TextView(this);
        home.setText("⌂");
        home.setTextColor(Color.rgb(56, 201, 255));
        home.setTextSize(30);
        home.setGravity(Gravity.CENTER);
        home.setClickable(true);
        home.setFocusable(true);

        topBar.addView(home, new LinearLayout.LayoutParams(dp(48), -1));

        accountButton.setOnClickListener(v -> {
            try {
                startActivity(new Intent(
                        JavaTweaksActivity.this,
                        AddAccountActivity.class));
            } catch (Exception e) {
                Toast.makeText(this,
                        "Unable to open account screen",
                        Toast.LENGTH_SHORT).show();
            }
        });

        home.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        View divider = new View(this);
        divider.setBackgroundColor(GREEN);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(3)));

        TextView title = new TextView(this);
        title.setText("Java Tweaks");
        title.setTextSize(25);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(TEXT);
        title.setGravity(Gravity.CENTER);

        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(-1, -2);
        titleParams.setMargins(dp(20), dp(24), dp(20), dp(24));
        root.addView(title, titleParams);

        // Java Runtime
        addSectionTitle(root, "Java Runtime");

        javaSelector = new TextView(this);
        javaSelector.setTextColor(TEXT);
        javaSelector.setTextSize(17);
        javaSelector.setGravity(Gravity.CENTER_VERTICAL);
        javaSelector.setPadding(dp(18), 0, dp(18), 0);
        javaSelector.setBackground(makeOutline());
        javaSelector.setMinHeight(dp(58));
        javaSelector.setClickable(true);
        javaSelector.setFocusable(true);

        javaSelector.setOnClickListener(v -> showJavaPopup());

        LinearLayout.LayoutParams javaParams =
                new LinearLayout.LayoutParams(-1, dp(58));
        javaParams.setMargins(dp(20), 0, dp(20), 0);
        root.addView(javaSelector, javaParams);

        addDescription(root,
                "Select an installed Java runtime compatible with your Minecraft version.");

        // RAM
        addSectionTitle(root, "Memory Allocation");

        ramValue = new TextView(this);
        ramValue.setTextColor(TEXT);
        ramValue.setTextSize(16);

        LinearLayout.LayoutParams ramValueParams =
                new LinearLayout.LayoutParams(-1, -2);
        ramValueParams.setMargins(dp(20), 0, dp(20), 0);
        root.addView(ramValue, ramValueParams);

        ramSeekBar = new SeekBar(this);
        ramSeekBar.setMax(7680);
        ramSeekBar.setProgressTintList(
                ColorStateList.valueOf(GREEN));
        ramSeekBar.setThumbTintList(
                ColorStateList.valueOf(GREEN));
        ramSeekBar.setProgressBackgroundTintList(
                ColorStateList.valueOf(Color.rgb(24, 59, 70)));

        LinearLayout.LayoutParams seekParams =
                new LinearLayout.LayoutParams(-1, -2);
        seekParams.setMargins(dp(20), dp(8), dp(20), dp(8));
        root.addView(ramSeekBar, seekParams);

        addDescription(root,
                "Choose RAM carefully. Too much memory can cause lag or crashes on devices with limited available RAM.");

        ramSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {

                        int ramMb = 512 + (progress / 256) * 256;
                        ramValue.setText("Maximum RAM: " + ramMb + " MB");
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        ramSeekBar.setProgress(getSelectedRam() - 512);
                    }
                });

        // JVM Arguments
        addSectionTitle(root, "JVM Arguments");

        jvmArgsInput = new EditText(this);
        jvmArgsInput.setTextColor(TEXT);
        jvmArgsInput.setHintTextColor(DESCRIPTION);
        jvmArgsInput.setHint("-XX:+UseG1GC -XX:MaxGCPauseMillis=50");
        jvmArgsInput.setTextSize(14);
        jvmArgsInput.setGravity(Gravity.TOP | Gravity.START);
        jvmArgsInput.setMinLines(3);
        jvmArgsInput.setPadding(dp(16), dp(14), dp(16), dp(14));
        jvmArgsInput.setBackground(makeOutline());

        LinearLayout.LayoutParams editParams =
                new LinearLayout.LayoutParams(-1, -2);
        editParams.setMargins(dp(20), 0, dp(20), 0);
        root.addView(jvmArgsInput, editParams);

        addDescription(root,
                "Optional. Invalid JVM arguments may prevent Minecraft from starting. Leave empty to use launcher defaults.");

        // Action buttons
        addActionButton(root, "SAVE SETTINGS",
                v -> saveSettings(), dp(28));

        addActionButton(root, "RESET SETTINGS",
                v -> resetSettings(), dp(16));

        addActionButton(root, "BACK",
                v -> finish(), dp(16));

        setContentView(scroll);
    }

    private void showJavaPopup() {

    int checkedIndex = 2;

    for (int i = 0; i < javaOptions.length; i++) {
        if (javaOptions[i].equals(selectedJava)) {
            checkedIndex = i;
            break;
        }
    }

    ArrayAdapter<String> adapter = new ArrayAdapter<String>(
            this,
            android.R.layout.simple_list_item_single_choice,
            javaOptions) {

        @Override
        public View getView(
                int position,
                View convertView,
                ViewGroup parent) {

            TextView item = (TextView) super.getView(
                    position, convertView, parent);

            item.setTextColor(TEXT);
            item.setTextSize(17);
            item.setPadding(
                    dp(20), dp(14), dp(20), dp(14));
            item.setBackgroundColor(PANEL);

            return item;
        }
    };

    AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Select Java Runtime")
            .setSingleChoiceItems(
                    adapter,
                    checkedIndex,
                    (dialogInterface, which) -> {

                        selectedJava = javaOptions[which];

                        updateJavaSelector();

                        dialogInterface.dismiss();
                    })
            .setNegativeButton("CANCEL", null)
            .create();

    dialog.show();

    if (dialog.getWindow() != null) {
        dialog.getWindow().setBackgroundDrawable(makeOutline());
    }
}

    private void updateJavaSelector() {
        javaSelector.setText(selectedJava + "    ");
    }

    private void addSectionTitle(LinearLayout root, String value) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(17);
        label.setTypeface(null, Typeface.BOLD);
        label.setTextColor(GREEN);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(20), dp(24), dp(20), dp(8));
        root.addView(label, params);
    }

    private void addDescription(LinearLayout root, String value) {
        TextView description = new TextView(this);
        description.setText(value);
        description.setTextColor(DESCRIPTION);
        description.setTextSize(13);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(24), dp(8), dp(24), dp(12));
        root.addView(description, params);
    }

    private void addActionButton(
            LinearLayout root,
            String label,
            View.OnClickListener listener,
            int topMargin) {

        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(TEXT);
        button.setTextSize(16);
        button.setTypeface(null, Typeface.BOLD);
        button.setAllCaps(false);
        button.setBackground(makeOutline());
        button.setOnClickListener(listener);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, dp(64));
        params.setMargins(dp(20), topMargin, dp(20), 0);
        root.addView(button, params);
    }

    private GradientDrawable makeOutline() {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(PANEL);
        drawable.setCornerRadius(dp(18));
        drawable.setStroke(dp(2), GREEN);
        return drawable;
    }

    private void loadSettings() {
        selectedJava = prefs.getString(KEY_JAVA, "Java 21");

        boolean validJava = false;
        for (String option : javaOptions) {
            if (option.equalsIgnoreCase(selectedJava)) {
                selectedJava = option;
                validJava = true;
                break;
            }
        }

        if (!validJava) {
            selectedJava = "Java 21";
        }

        updateJavaSelector();

        int ram = clampRam(prefs.getInt(KEY_RAM, 2048));
        ramSeekBar.setProgress(ram - 512);
        ramValue.setText("Maximum RAM: " + ram + " MB");

        jvmArgsInput.setText(prefs.getString(KEY_JVM_ARGS, ""));
    }

    private void saveSettings() {
        int ramMb = getSelectedRam();
        String jvmArgs = jvmArgsInput.getText().toString().trim();

        prefs.edit()
                .putString(KEY_JAVA, selectedJava)
                .putInt(KEY_RAM, ramMb)
                .putString(KEY_JVM_ARGS, jvmArgs)
                .apply();

        Toast.makeText(this,
                "Java settings saved",
                Toast.LENGTH_SHORT).show();
    }

    private void resetSettings() {
        selectedJava = "Java 21";

        prefs.edit()
                .putString(KEY_JAVA, "Java 21")
                .putInt(KEY_RAM, 2048)
                .putString(KEY_JVM_ARGS, "")
                .apply();

        loadSettings();

        Toast.makeText(this,
                "Settings reset to default",
                Toast.LENGTH_SHORT).show();
    }

    private int getSelectedRam() {
        return clampRam(
                512 + (ramSeekBar.getProgress() / 256) * 256);
    }

    private int clampRam(int ram) {
        ram = Math.max(512, Math.min(8192, ram));
        return 512 + ((ram - 512) / 256) * 256;
    }

    private int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }
}
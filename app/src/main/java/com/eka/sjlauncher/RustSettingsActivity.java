package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class RustSettingsActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind((TextView) findViewById(R.id.btnAccountTop), this);
    }


    private static final String PREFS = "rust_engine_settings";

    private SharedPreferences preferences;

    private Switch switchRustEnabled;

    private Spinner spinnerRenderingMode;
    private Spinner spinnerInputMode;
    private Spinner spinnerOrientation;
    private Spinner spinnerProfile;
    private Spinner spinnerChunkWorkers;
    private Spinner spinnerRamCache;

    private SeekBar seekResolutionScale;
    private TextView txtResolutionValue;

    private Button btnSave;
    private Button btnReset;
    private Button btnBack;

    private boolean loadingSettings = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rust_settings);

        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);

        initializeViews();
        setupTopBar();
        setupSettings();
        setupButtons();

        loadingSettings = false;
    }

    private void initializeViews() {

        switchRustEnabled = findViewById(R.id.switchRustEnabled);

        spinnerRenderingMode = findViewById(R.id.spinnerRenderingMode);
        spinnerInputMode = findViewById(R.id.spinnerInputMode);
        spinnerOrientation = findViewById(R.id.spinnerOrientation);
        spinnerProfile = findViewById(R.id.spinnerProfile);
        spinnerChunkWorkers = findViewById(R.id.spinnerChunkWorkers);
        spinnerRamCache = findViewById(R.id.spinnerRamCache);

        seekResolutionScale = findViewById(R.id.seekResolutionScale);
        txtResolutionValue = findViewById(R.id.txtResolutionValue);

        btnSave = findViewById(R.id.btnRustSave);
        btnReset = findViewById(R.id.btnRustReset);
        btnBack = findViewById(R.id.btnRustBack);
    }

    private void setupTopBar() {

        View accountButton = findViewById(R.id.btnAccountTop);
        AccountDisplayHelper.bind((TextView) accountButton, this);
        View homeButton = findViewById(R.id.btnSettingsTop);

        accountButton.setOnClickListener(v -> {
            Intent intent = new Intent(
                    RustSettingsActivity.this,
                    AddAccountActivity.class
            );
            startActivity(intent);
        });

        homeButton.setOnClickListener(v -> {
            Intent intent = new Intent(
                    RustSettingsActivity.this,
                    MainActivity.class
            );

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP |
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            startActivity(intent);
            finish();
        });
    }

    private void setupSettings() {

        switchRustEnabled.setChecked(
                preferences.getBoolean("rust_enabled", false)
        );

        switchRustEnabled.setOnCheckedChangeListener(
                (button, checked) -> {
                    if (!loadingSettings) {
                        preferences.edit()
                                .putBoolean("rust_enabled", checked)
                                .apply();
                    }
                }
        );

        setupSpinner(
                spinnerRenderingMode,
                "rendering_mode",
                new String[]{
                        "Vulkan Compatibility",
                        "OpenGL Compatibility",
                        "Automatic"
                },
                0
        );

        setupSpinner(
                spinnerInputMode,
                "input_mode",
                new String[]{
                        "Automatic",
                        "Touch",
                        "Keyboard",
                        "Controller"
                },
                0
        );

        setupSpinner(
                spinnerOrientation,
                "screen_orientation",
                new String[]{
                        "Landscape",
                        "Portrait",
                        "Automatic"
                },
                0
        );

        setupSpinner(
                spinnerProfile,
                "profile",
                new String[]{
                        "Default",
                        "Performance",
                        "Compatibility",
                        "Custom"
                },
                0
        );

        setupSpinner(
                spinnerChunkWorkers,
                "chunk_worker_limit",
                new String[]{
                        "Auto",
                        "1",
                        "2",
                        "3",
                        "4",
                        "5",
                        "6",
                        "7",
                        "8"
                },
                0
        );

        setupSpinner(
                spinnerRamCache,
                "ram_cache",
                new String[]{
                        "Engine Default",
                        "Low",
                        "Medium",
                        "High"
                },
                0
        );

        setupResolutionScale();
    }

    private void setupSpinner(
            Spinner spinner,
            String key,
            String[] options,
            int defaultPosition
    ) {

        ArrayAdapter<String> adapter =
                new ArrayAdapter<String>(
                        this,
                        android.R.layout.simple_spinner_item,
                        options
                ) {

            @Override
            public View getView(
                    int position,
                    View convertView,
                    ViewGroup parent
            ) {

                TextView text = (TextView) super.getView(
                        position,
                        convertView,
                        parent
                );

                text.setTextColor(Color.parseColor("#D9F4FF"));
                text.setTextSize(15);
                text.setPadding(16, 8, 16, 8);

                return text;
            }

            @Override
            public View getDropDownView(
                    int position,
                    View convertView,
                    ViewGroup parent
            ) {

                TextView text = (TextView) super.getDropDownView(
                        position,
                        convertView,
                        parent
                );

                text.setTextColor(Color.parseColor("#D9F4FF"));
                text.setTextSize(15);
                text.setPadding(20, 14, 20, 14);
                text.setBackgroundColor(
                        Color.parseColor("#102F40")
                );

                return text;
            }
        };

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinner.setAdapter(adapter);

        int savedPosition = preferences.getInt(
                key,
                defaultPosition
        );

        if (savedPosition < 0 || savedPosition >= options.length) {
            savedPosition = defaultPosition;
        }

        spinner.setSelection(savedPosition);

        spinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

            @Override
            public void onItemSelected(
                    AdapterView<?> parent,
                    View view,
                    int position,
                    long id
            ) {

                if (!loadingSettings) {
                    preferences.edit()
                            .putInt(key, position)
                            .apply();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void setupResolutionScale() {

        int savedScale = preferences.getInt(
                "resolution_scale",
                100
        );

        savedScale = Math.max(50, Math.min(150, savedScale));

        seekResolutionScale.setMax(100);
        seekResolutionScale.setProgress(savedScale - 50);

        updateResolutionLabel(savedScale);

        seekResolutionScale.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar seekBar,
                    int progress,
                    boolean fromUser
            ) {

                int scale = progress + 50;
                updateResolutionLabel(scale);

                if (fromUser) {
                    preferences.edit()
                            .putInt("resolution_scale", scale)
                            .apply();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void updateResolutionLabel(int scale) {
        txtResolutionValue.setText(scale + "%");
    }

    private void setupButtons() {

        btnSave.setOnClickListener(v -> {
            Toast.makeText(
                    this,
                    "Rust settings saved",
                    Toast.LENGTH_SHORT
            ).show();
        });

        btnReset.setOnClickListener(v -> resetSettings());

        btnBack.setOnClickListener(v -> finish());
    }

    private void resetSettings() {

        preferences.edit().clear().apply();

        Toast.makeText(
                this,
                "Rust settings reset",
                Toast.LENGTH_SHORT
        ).show();

        recreate();
    }
}
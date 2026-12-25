package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Toast;
import android.content.Intent;

public class ControlCustomizationActivity extends Activity {

    private SeekBar seekButtonSize;
    private SeekBar seekButtonOpacity;
    private SeekBar seekTouchSensitivity;

    private Button btnButtonLayout;
    private Button btnGamepadMapping;
    private Button btnResetControls;
    private Button btnBackControls;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_control_customization);

        seekButtonSize = findViewById(R.id.seekButtonSize);
        seekButtonOpacity = findViewById(R.id.seekButtonOpacity);
        seekTouchSensitivity = findViewById(R.id.seekTouchSensitivity);

        btnButtonLayout = findViewById(R.id.btnButtonLayout);
        btnGamepadMapping = findViewById(R.id.btnGamepadMapping);
        btnResetControls = findViewById(R.id.btnResetControls);
        btnBackControls = findViewById(R.id.btnBackControls);

        SharedPreferences prefs =
                getSharedPreferences("SJLauncher", MODE_PRIVATE);

        seekButtonSize.setProgress(
                prefs.getInt("button_size", 50)
        );

        seekButtonOpacity.setProgress(
                prefs.getInt("button_opacity", 100)
        );

        seekTouchSensitivity.setProgress(
                prefs.getInt("touch_sensitivity", 50)
        );

        btnGamepadMapping.setOnClickListener(v ->
                startActivity(new Intent(this, GamepadMapperActivity.class)));

        btnButtonLayout.setOnClickListener(v -> {
            Intent intent = new Intent(
                    ControlCustomizationActivity.this,
                    ControlLayoutActivity.class
            );
            startActivity(intent);
        });

        seekButtonSize.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {
                    }

                    @Override
                    public void onStartTrackingTouch(
                            SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(
                            SeekBar seekBar) {
                        saveSettings();
                    }
                }
        );

        seekButtonOpacity.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {
                    }

                    @Override
                    public void onStartTrackingTouch(
                            SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(
                            SeekBar seekBar) {
                        saveSettings();
                    }
                }
        );

        seekTouchSensitivity.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {
                    }

                    @Override
                    public void onStartTrackingTouch(
                            SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(
                            SeekBar seekBar) {
                        saveSettings();
                    }
                }
        );

        btnResetControls.setOnClickListener(v -> {

            seekButtonSize.setProgress(50);
            seekButtonOpacity.setProgress(100);
            seekTouchSensitivity.setProgress(50);

            getSharedPreferences("SJLauncher", MODE_PRIVATE).edit()
                    .remove("button_size")
                    .remove("button_opacity")
                    .remove("touch_sensitivity")
                    .remove("custom_control_layout")
                    .remove("controlmap_json")
                    .remove("control_layout_saved")
                    .apply();

            getSharedPreferences("SJLauncher", MODE_PRIVATE).edit()
                    .remove("sj_gamepad_binding_A")
                    .remove("sj_gamepad_binding_B")
                    .remove("sj_gamepad_binding_X")
                    .remove("sj_gamepad_binding_Y")
                    .remove("sj_gamepad_binding_L1")
                    .remove("sj_gamepad_binding_R1")
                    .remove("sj_gamepad_binding_L2")
                    .remove("sj_gamepad_binding_R2")
                    .remove("sj_gamepad_binding_L3")
                    .remove("sj_gamepad_binding_R3")
                    .remove("sj_gamepad_binding_START")
                    .remove("sj_gamepad_binding_SELECT")
                    .remove("sj_gamepad_binding_DPAD_UP")
                    .remove("sj_gamepad_binding_DPAD_DOWN")
                    .remove("sj_gamepad_binding_DPAD_LEFT")
                    .remove("sj_gamepad_binding_DPAD_RIGHT")
                    .apply();
            Toast.makeText(this, "All control settings reset",
                    Toast.LENGTH_SHORT).show();
        });

        btnBackControls.setOnClickListener(v -> finish());
    }

    private void saveSettings() {

        getSharedPreferences(
                "SJLauncher",
                MODE_PRIVATE
        ).edit()
                .putInt(
                        "button_size",
                        seekButtonSize.getProgress()
                )
                .putInt(
                        "button_opacity",
                        seekButtonOpacity.getProgress()
                )
                .putInt(
                        "touch_sensitivity",
                        seekTouchSensitivity.getProgress()
                )
                .apply();
    }
}
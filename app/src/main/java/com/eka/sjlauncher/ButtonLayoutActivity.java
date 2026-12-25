package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.Toast;

public class ButtonLayoutActivity extends Activity {

    private RadioButton radioClassic;
    private RadioButton radioCompact;
    private RadioButton radioCustom;

    private Button btnSaveLayout;
    private Button btnResetLayout;
    private Button btnBackLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_button_layout);

        radioClassic = findViewById(R.id.radioClassic);
        radioCompact = findViewById(R.id.radioCompact);
        radioCustom = findViewById(R.id.radioCustom);

        btnSaveLayout = findViewById(R.id.btnSaveLayout);
        btnResetLayout = findViewById(R.id.btnResetLayout);
        btnBackLayout = findViewById(R.id.btnBackLayout);

        SharedPreferences prefs =
                getSharedPreferences("SJLauncher", MODE_PRIVATE);

        String layout =
                prefs.getString("button_layout", "Classic Layout");

        if (layout.equals("Compact Layout")) {
            radioCompact.setChecked(true);
        } else if (layout.equals("Custom Layout")) {
            radioCustom.setChecked(true);
        } else {
            radioClassic.setChecked(true);
        }

        btnSaveLayout.setOnClickListener(v -> {

            String selectedLayout = "Classic Layout";

            if (radioCompact.isChecked()) {
                selectedLayout = "Compact Layout";
            } else if (radioCustom.isChecked()) {
                selectedLayout = "Custom Layout";
            }

            getSharedPreferences(
                    "SJLauncher",
                    MODE_PRIVATE
            ).edit()
                    .putString(
                            "button_layout",
                            selectedLayout
                    )
                    .apply();

            Toast.makeText(
                    this,
                    "Button layout saved",
                    Toast.LENGTH_SHORT
            ).show();
        });

        btnResetLayout.setOnClickListener(v -> {

            radioClassic.setChecked(true);
            radioCompact.setChecked(false);
            radioCustom.setChecked(false);

            getSharedPreferences(
                    "SJLauncher",
                    MODE_PRIVATE
            ).edit()
                    .remove("button_layout")
                    .apply();

            Toast.makeText(
                    this,
                    "Button layout reset",
                    Toast.LENGTH_SHORT
            ).show();
        });

        btnBackLayout.setOnClickListener(v -> finish());
    }
}
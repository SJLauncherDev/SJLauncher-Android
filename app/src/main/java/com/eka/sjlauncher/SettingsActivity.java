package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

public class SettingsActivity extends Activity {

    private Button btnVideoRenderer;
    private Button btnControlCustomization;
    private Button btnJavaTweaks;
    private Button btnMiscSettings;
    private Button btnRustSettings;

    private Button btnAbout;
    private Button btnAccountTop;
    private TextView btnSettingsTop;

    private TextView txtSettingsTitle;
    private TextView txtGeneralSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_settings);
        btnVideoRenderer = findViewById(R.id.btnVideoRenderer);
        btnControlCustomization = findViewById(R.id.btnControlCustomization);
        btnJavaTweaks = findViewById(R.id.btnJavaTweaks);
        btnMiscSettings = findViewById(R.id.btnMiscSettings);
        btnRustSettings = findViewById(R.id.btnRustSettings);

        btnAbout = findViewById(R.id.btnAbout);

        btnAccountTop = findViewById(R.id.btnAccountTop);
        btnSettingsTop = findViewById(R.id.btnSettingsTop);

        txtSettingsTitle = findViewById(R.id.txtSettingsTitle);
        txtGeneralSettings = findViewById(R.id.txtGeneralSettings);

        applySettingsLabels();

        btnVideoRenderer.setOnClickListener(v ->
                openActivity(VideoRendererActivity.class));

        btnControlCustomization.setOnClickListener(v ->
                openActivity(ControlCustomizationActivity.class));

        btnJavaTweaks.setOnClickListener(v ->
                openActivity(JavaTweaksActivity.class));

        btnMiscSettings.setOnClickListener(v ->
                openActivity(MiscSettingsActivity.class));

        btnRustSettings.setOnClickListener(v ->
                openActivity(RustSettingsActivity.class));
        btnAbout.setOnClickListener(v ->
                openActivity(AboutActivity.class));

        btnAccountTop.setOnClickListener(v ->
                openActivity(AddAccountActivity.class));

        btnSettingsTop.setOnClickListener(v -> {
            Intent intent = new Intent(
                    SettingsActivity.this,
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

    @Override
    protected void onResume() {
        super.onResume();
        applySettingsLabels();
    }

    private void applySettingsLabels() {

        AccountDisplayHelper.bind(btnAccountTop, this);

        setLabel(
                txtSettingsTitle,
                "Settings"
        );

        setLabel(
                txtGeneralSettings,
                "GENERAL SETTINGS"
        );

        setLabel(
                btnVideoRenderer,
                "VIDEO & RENDERER   ›"
        );

        setLabel(
                btnControlCustomization,
                "CONTROL CUSTOMIZATION   ›"
        );

        setLabel(
                btnJavaTweaks,
                "JAVA TWEAKS   ›"
        );

        setLabel(
                btnMiscSettings,
                "MISCELLANEOUS SETTINGS   ›"
        );

        setLabel(
                btnRustSettings,
                "RUST SETTINGS   ›"
        );
        setLabel(
                btnAbout,
                "ABOUT   ›"
        );
    }

    private void setLabel(android.widget.TextView view, String value) {
        if (view != null) {
            view.setText(value);
        }
    }

    private void openActivity(Class<?> activityClass) {

        Intent intent = new Intent(
                SettingsActivity.this,
                activityClass
        );

        startActivity(intent);
    }
}

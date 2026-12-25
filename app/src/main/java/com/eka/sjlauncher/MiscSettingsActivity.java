package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MiscSettingsActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(findViewById(R.id.btnAccountTop), this);
    }


    private Switch switchVerifyGameFiles;
    private Switch switchFastStartup;
    private Switch switchMemoryWarning;

    private Button btnGameDirectoryScanner;
    private Button btnDownloadSource;
    private Button btnImportData;
    private Button btnExportData;
    private Button btnClearMetadata;
    private Button btnSaveSettings;
    private Button btnResetSettings;
    private Button btnBack;

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_misc_settings);

        prefs = getSharedPreferences("SJLauncher", MODE_PRIVATE);

        switchVerifyGameFiles = findViewById(R.id.switchVerifyGameFiles);
        switchFastStartup = findViewById(R.id.switchFastStartup);
        switchMemoryWarning = findViewById(R.id.switchMemoryWarning);

        btnGameDirectoryScanner = findViewById(R.id.btnGameDirectoryScanner);
        btnDownloadSource = findViewById(R.id.btnDownloadSource);
        btnImportData = findViewById(R.id.btnImportData);
        btnExportData = findViewById(R.id.btnExportData);
        btnClearMetadata = findViewById(R.id.btnClearMetadata);

        btnSaveSettings = findViewById(R.id.btnSaveSettings);
        btnResetSettings = findViewById(R.id.btnResetSettings);
        btnBack = findViewById(R.id.btnBack);

        setupTopBar();
        loadSettings();

        setupGameDirectoryScanner();
        setupDownloadSource();
        setupImportData();
        setupExportData();
        setupClearMetadata();

        btnSaveSettings.setOnClickListener(v -> saveSettings());
        btnResetSettings.setOnClickListener(v -> confirmResetSettings());
        btnBack.setOnClickListener(v -> finish());
    }

    private void loadSettings() {
        switchVerifyGameFiles.setChecked(
                prefs.getBoolean("verify_game_files", true));

        switchFastStartup.setChecked(
                prefs.getBoolean("fast_game_startup", true));

        switchMemoryWarning.setChecked(
                prefs.getBoolean("memory_warning", true));

        updateDownloadSourceLabel();
    }

    private void saveSettings() {
        String source = prefs.getString("download_source", "Default");

        boolean saved = prefs.edit()
                .putBoolean("verify_game_files",
                        switchVerifyGameFiles.isChecked())
                .putBoolean("fast_game_startup",
                        switchFastStartup.isChecked())
                .putBoolean("memory_warning",
                        switchMemoryWarning.isChecked())
                .putString("download_source", source)
                .commit();

        Toast.makeText(
                this,
                saved ? "Settings saved successfully"
                      : "Unable to save settings",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void confirmResetSettings() {
        new AlertDialog.Builder(this)
                .setTitle("Reset Settings")
                .setMessage(
                        "Reset all miscellaneous settings to default values?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (dialog, which) -> resetSettings())
                .show();
    }

    private void resetSettings() {
        boolean saved = prefs.edit()
                .putBoolean("verify_game_files", true)
                .putBoolean("fast_game_startup", true)
                .putBoolean("memory_warning", true)
                .putString("download_source", "Default")
                .commit();

        loadSettings();

        Toast.makeText(
                this,
                saved ? "Settings reset to default"
                      : "Unable to reset settings",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void setupTopBar() {
        Button accountButton = findViewById(R.id.btnAccountTop);
        AccountDisplayHelper.bind(accountButton, this);
        TextView homeButton = findViewById(R.id.btnSettingsTop);

        if (accountButton != null) {
            accountButton.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(
                            MiscSettingsActivity.this,
                            AddAccountActivity.class));
                } catch (Exception e) {
                    Toast.makeText(this,
                            "Unable to open account screen",
                            Toast.LENGTH_SHORT).show();
                }
            });
        }

        if (homeButton != null) {
            homeButton.setOnClickListener(v -> {
                Intent intent = new Intent(
                        MiscSettingsActivity.this,
                        MainActivity.class);

                intent.addFlags(
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);

                startActivity(intent);
                finish();
            });
        }
    }

    private void setupGameDirectoryScanner() {
        btnGameDirectoryScanner.setOnClickListener(v -> {
            try {
                startActivity(new Intent(
                        MiscSettingsActivity.this,
                        GameDirectoryScannerActivity.class));
            } catch (Exception e) {
                Toast.makeText(this,
                        "Game Directory Scanner not found",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupDownloadSource() {
        btnDownloadSource.setOnClickListener(v -> {
            final String[] sources = {
                    "Default",
                    "Official Game Source"
            };

            String currentSource = prefs.getString(
                    "download_source", "Default");

            int checkedItem =
                    "Official Game Source".equals(currentSource) ? 1 : 0;

            new AlertDialog.Builder(this)
                    .setTitle("Game Download Source")
                    .setSingleChoiceItems(
                            sources,
                            checkedItem,
                            (dialog, which) -> {
                                String selected = sources[which];

                                prefs.edit()
                                        .putString("download_source", selected)
                                        .apply();

                                updateDownloadSourceLabel();

                                Toast.makeText(this,
                                        "Download source: " + selected,
                                        Toast.LENGTH_SHORT).show();

                                dialog.dismiss();
                            })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void updateDownloadSourceLabel() {
        if (btnDownloadSource == null) return;

        String source = prefs.getString(
                "download_source", "Default");

        btnDownloadSource.setText(
                "Game Download Source (" + source + ")");
    }

    private void setupImportData() {
        btnImportData.setOnClickListener(v -> {
            try {
                startActivity(new Intent(
                        MiscSettingsActivity.this,
                        ImportDataActivity.class));
            } catch (Exception e) {
                Toast.makeText(this,
                        "Import Data screen not found",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupExportData() {
        btnExportData.setOnClickListener(v -> {
            try {
                startActivity(new Intent(
                        MiscSettingsActivity.this,
                        ExportDataActivity.class));
            } catch (Exception e) {
                Toast.makeText(this,
                        "Export Data screen not found",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupClearMetadata() {
        btnClearMetadata.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Clear Metadata Cache")
                    .setMessage(
                            "Do you want to clear the metadata cache?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Clear", (dialog, which) -> {
                        Toast.makeText(this,
                                "Metadata cache clearing is not implemented yet",
                                Toast.LENGTH_SHORT).show();
                    })
                    .show();
        });
    }
}

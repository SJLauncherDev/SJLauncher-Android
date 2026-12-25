package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;

public class ShareLogActivity extends Activity {

    private static final String TAG = "SJShareLog";

    private Button btnShareLatestLog;
    private Button btnBackShareLog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_share_log);

        btnShareLatestLog = findViewById(R.id.btnShareLatestLog);
        btnBackShareLog = findViewById(R.id.btnBackShareLog);

        btnShareLatestLog.setOnClickListener(v -> confirmAndShareLog());
        btnBackShareLog.setOnClickListener(v -> finish());
    }

    private void confirmAndShareLog() {
        new AlertDialog.Builder(this)
                .setTitle("Review before sharing")
                .setMessage("The diagnostic log may contain device details, file paths, account identifiers, or other personal information. Secret redaction is best-effort. Only continue if you are comfortable sharing the file with the app you choose next.")
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Continue", (dialog, which) -> collectAndShareLog())
                .show();
    }

    private void collectAndShareLog() {
        if (btnShareLatestLog != null) {
            btnShareLatestLog.setEnabled(false);
            btnShareLatestLog.setText("Collecting Log...");
        }

        new Thread(() -> {
            try {
                File logFile = SJLogCapture.capture(getApplicationContext());
                Uri logUri = FileProvider.getUriForFile(
                        this,
                        getPackageName() + ".provider",
                        logFile
                );

                runOnUiThread(() -> shareLogFile(logUri));
            } catch (Exception e) {
                Log.e(TAG, "Could not collect launcher log", e);
                runOnUiThread(() -> {
                    restoreShareButton();
                    Toast.makeText(
                            this,
                            "Could not collect Logcat: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
            }
        }, "SJ-Log-Capture").start();
    }

    private void shareLogFile(Uri logUri) {
        try {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "SJ Launcher Log");
            shareIntent.putExtra(Intent.EXTRA_STREAM, logUri);
            shareIntent.setClipData(
                    ClipData.newUri(
                            getContentResolver(),
                            "SJ Launcher Log",
                            logUri
                    )
            );
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            startActivity(Intent.createChooser(
                    shareIntent,
                    "Share SJ Launcher Log"
            ));
        } catch (Exception e) {
            Log.e(TAG, "Could not open Android share sheet", e);
            Toast.makeText(
                    this,
                    "Could not share log: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        } finally {
            restoreShareButton();
        }
    }

    private void restoreShareButton() {
        if (btnShareLatestLog != null) {
            btnShareLatestLog.setEnabled(true);
            btnShareLatestLog.setText("Share Latest Log");
        }
    }
}

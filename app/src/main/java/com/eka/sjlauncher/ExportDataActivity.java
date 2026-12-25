
package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class ExportDataActivity extends Activity {

    private static final int REQUEST_CREATE_BACKUP = 401;
    private static final String BACKUP_FILE = "sjlauncher_backup.json";

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("SJLauncher", MODE_PRIVATE);

        createBackupFile();
    }

    private void createBackupFile() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, BACKUP_FILE);

            startActivityForResult(intent, REQUEST_CREATE_BACKUP);

        } catch (Exception e) {
            Toast.makeText(this, "Unable to create backup file",
                    Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != REQUEST_CREATE_BACKUP) {
            return;
        }

        if (resultCode != RESULT_OK || data == null
                || data.getData() == null) {
            Toast.makeText(this, "Export cancelled",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Uri uri = data.getData();

        try {
            JSONObject backup = new JSONObject();

            backup.put("version", 1);
            backup.put(
                    "verify_game_files",
                    prefs.getBoolean("verify_game_files", true)
            );
            backup.put(
                    "fast_game_startup",
                    prefs.getBoolean("fast_game_startup", true)
            );
            backup.put(
                    "memory_warning",
                    prefs.getBoolean("memory_warning", true)
            );
            backup.put(
                    "download_source",
                    prefs.getString("download_source", "Default")
            );

            // Save renderer preference if available
            backup.put(
                    "renderer",
                    prefs.getString("selected_renderer", "Auto")
            );

            try (OutputStream output =
                         getContentResolver().openOutputStream(uri, "w")) {

                if (output == null) {
                    throw new Exception("Cannot open backup destination");
                }

                output.write(
                        backup.toString(4).getBytes(StandardCharsets.UTF_8)
                );
                output.flush();
            }

            Toast.makeText(
                    this,
                    "SJ Launcher backup exported",
                    Toast.LENGTH_LONG
            ).show();

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Export failed: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }

        finish();
    }
}

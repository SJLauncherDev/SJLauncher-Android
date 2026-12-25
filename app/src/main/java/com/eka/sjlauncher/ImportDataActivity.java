
package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class ImportDataActivity extends Activity {

    private static final int REQUEST_IMPORT_FOLDER = 302;
    private static final String BACKUP_FILE = "sjlauncher_backup.json";

    private TextView txtImportResult;
    private Button btnImport;
    private Button btnBack;

    private SharedPreferences prefs;
    private Uri importFolderUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_import_data);

        prefs = getSharedPreferences("SJLauncher", MODE_PRIVATE);

        txtImportResult = findViewById(R.id.txtImportResult);
        btnImport = findViewById(R.id.btnImport);
        btnBack = findViewById(R.id.btnBack);

        String savedUri = prefs.getString("imported_data_uri", null);

        if (savedUri != null) {
            importFolderUri = Uri.parse(savedUri);
            txtImportResult.setText("Choose a folder to import data.");
        }

        btnImport.setOnClickListener(v -> {
            if (importFolderUri == null) {
                openFolderPicker();
            } else {
                importBackup();
            }
        });

        btnBack.setOnClickListener(v -> finish());

        // Open Android folder picker directly
        openFolderPicker();
    }

    private void openFolderPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            );
            startActivityForResult(intent, REQUEST_IMPORT_FOLDER);

        } catch (Exception e) {
            Toast.makeText(this, "Unable to open folder picker",
                    Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != REQUEST_IMPORT_FOLDER) return;

        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            Toast.makeText(this, "Folder selection cancelled",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        importFolderUri = data.getData();

        try {
            getContentResolver().takePersistableUriPermission(
                    importFolderUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            );
        } catch (Exception ignored) {
        }

        prefs.edit()
                .putString("imported_data_uri", importFolderUri.toString())
                .apply();

        txtImportResult.setText(
                "Folder selected.\n\nTap Import Data to look for "
                        + BACKUP_FILE
        );
    }

    private void importBackup() {
        if (importFolderUri == null) {
            txtImportResult.setText("Please select a folder first.");
            openFolderPicker();
            return;
        }

        Cursor cursor = null;

        try {
            String treeDocumentId =
                    DocumentsContract.getTreeDocumentId(importFolderUri);

            Uri childrenUri =
                    DocumentsContract.buildChildDocumentsUriUsingTree(
                            importFolderUri,
                            treeDocumentId
                    );

            cursor = getContentResolver().query(
                    childrenUri,
                    new String[]{
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            DocumentsContract.Document.COLUMN_MIME_TYPE
                    },
                    null,
                    null,
                    null
            );

            if (cursor == null) {
                throw new Exception("Could not read selected folder");
            }

            Uri backupUri = null;

            while (cursor.moveToNext()) {
                String name = cursor.getString(
                        cursor.getColumnIndexOrThrow(
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME
                        )
                );

                String mime = cursor.getString(
                        cursor.getColumnIndexOrThrow(
                                DocumentsContract.Document.COLUMN_MIME_TYPE
                        )
                );

                if (BACKUP_FILE.equalsIgnoreCase(name)
                        && !DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {

                    String documentId = cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                    DocumentsContract.Document.COLUMN_DOCUMENT_ID
                            )
                    );

                    backupUri =
                            DocumentsContract.buildDocumentUriUsingTree(
                                    importFolderUri,
                                    documentId
                            );
                    break;
                }
            }

            if (backupUri == null) {
                txtImportResult.setText(
                        "Backup file not found.\n\nExpected file: "
                                + BACKUP_FILE
                );
                return;
            }

            String jsonText = readTextFile(backupUri);
            JSONObject backup = new JSONObject(jsonText);

            if (backup.optInt("version", 0) != 1) {
                throw new Exception("Unsupported backup version");
            }

            SharedPreferences.Editor editor = prefs.edit();

            if (backup.has("verify_game_files")) {
                editor.putBoolean(
                        "verify_game_files",
                        backup.getBoolean("verify_game_files")
                );
            }

            if (backup.has("fast_game_startup")) {
                editor.putBoolean(
                        "fast_game_startup",
                        backup.getBoolean("fast_game_startup")
                );
            }

            if (backup.has("memory_warning")) {
                editor.putBoolean(
                        "memory_warning",
                        backup.getBoolean("memory_warning")
                );
            }

            if (backup.has("download_source")) {
                String source = backup.getString("download_source");

                if ("Default".equals(source)
                        || "Official Game Source".equals(source)) {
                    editor.putString("download_source", source);
                }
            }

            editor.putBoolean("import_data_ready", true);
            editor.apply();

            txtImportResult.setText(
                    "Import completed successfully.\n\n"
                            + "Supported launcher settings were restored."
            );

            new AlertDialog.Builder(this)
                    .setTitle("Import Complete")
                    .setMessage("SJ Launcher settings were imported.")
                    .setPositiveButton("OK", (dialog, which) -> finish())
                    .show();

        } catch (Exception e) {
            txtImportResult.setText(
                    "Import failed.\n\nCheck that the selected folder "
                            + "contains a valid " + BACKUP_FILE
            );
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private String readTextFile(Uri uri) throws Exception {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            if (input == null) {
                throw new Exception("Cannot open backup file");
            }

            byte[] buffer = new byte[4096];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);

                if (output.size() > 1024 * 1024) {
                    throw new Exception("Backup file is too large");
                }
            }

            return output.toString(StandardCharsets.UTF_8.name());
        }
    }
}

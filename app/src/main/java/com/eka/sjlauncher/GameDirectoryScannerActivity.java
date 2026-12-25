package com.eka.sjlauncher;

import android.app.Activity;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.widget.Button;
import android.widget.TextView;

import java.util.Locale;

public class GameDirectoryScannerActivity extends Activity {

    private TextView txtScanResult;
    private Button btnScan;
    private Button btnBack;

    private SharedPreferences prefs;

    private int folderCount;
    private int fileCount;

    private StringBuilder folders;
    private StringBuilder files;

    private boolean hasVersions;
    private boolean hasLibraries;
    private boolean hasAssets;
    private boolean hasMods;
    private boolean hasSaves;
    private boolean hasLogs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_game_directory_scanner
        );

        txtScanResult = findViewById(
                R.id.txtScanResult
        );

        btnScan = findViewById(
                R.id.btnScan
        );

        btnBack = findViewById(
                R.id.btnBack
        );

        prefs = getSharedPreferences(
                "SJLauncher",
                MODE_PRIVATE
        );

        btnScan.setOnClickListener(
                v -> scanDirectory()
        );

        btnBack.setOnClickListener(
                v -> finish()
        );

        scanDirectory();
    }

    private void scanDirectory() {

        String savedUri = prefs.getString(
                "game_directory_uri",
                ""
        );

        if (savedUri.isEmpty()) {

            txtScanResult.setText(
                    "No Game Directory selected.\n\n" +
                    "Please select a Game Directory first."
            );

            return;
        }

        folderCount = 0;
        fileCount = 0;

        folders = new StringBuilder();
        files = new StringBuilder();

        hasVersions = false;
        hasLibraries = false;
        hasAssets = false;
        hasMods = false;
        hasSaves = false;
        hasLogs = false;

        try {

            Uri treeUri = Uri.parse(
                    savedUri
            );

            if (!DocumentsContract.isTreeUri(
                    treeUri
            )) {

                txtScanResult.setText(
                        "Invalid Game Directory."
                );

                return;
            }

            String documentId =
                    DocumentsContract.getTreeDocumentId(
                            treeUri
                    );

            scanChildren(
                    treeUri,
                    documentId
            );

            showResult();

        } catch (Exception e) {

            txtScanResult.setText(
                    "Scan failed.\n\n" +
                    "Unable to read the selected " +
                    "Game Directory."
            );
        }
    }

    private void scanChildren(
            Uri treeUri,
            String documentId
    ) {

        Uri childrenUri =
                DocumentsContract
                        .buildChildDocumentsUriUsingTree(
                                treeUri,
                                documentId
                        );

        String[] projection = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };

        Cursor cursor = null;

        try {

            cursor = getContentResolver().query(
                    childrenUri,
                    projection,
                    null,
                    null,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
            );

            if (cursor == null) {
                return;
            }

            int idIndex =
                    cursor.getColumnIndex(
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID
                    );

            int nameIndex =
                    cursor.getColumnIndex(
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME
                    );

            int mimeIndex =
                    cursor.getColumnIndex(
                            DocumentsContract.Document.COLUMN_MIME_TYPE
                    );

            while (cursor.moveToNext()) {

                String childId =
                        cursor.getString(idIndex);

                String name =
                        cursor.getString(nameIndex);

                String mimeType =
                        cursor.getString(mimeIndex);

                if (name == null) {
                    continue;
                }

                String lowerName =
                        name.toLowerCase(
                                Locale.US
                        );

                boolean looksLikeFile =
                        lowerName.contains(".")
                        && !lowerName.endsWith(".");

                boolean isDirectory =
                        DocumentsContract.Document
                                .MIME_TYPE_DIR
                                .equals(mimeType);

                /*
                 * Some Android storage providers can
                 * report a file as a directory.
                 * Use the filename as an additional
                 * check.
                 */

                if (isDirectory && !looksLikeFile) {

                    folderCount++;

                    folders.append(
                            "📁 "
                    );

                    folders.append(
                            name
                    );

                    folders.append(
                            "\n"
                    );

                    detectMinecraftFolder(
                            lowerName
                    );

                } else {

                    fileCount++;

                    files.append(
                            "📄 "
                    );

                    files.append(
                            name
                    );

                    files.append(
                            "\n"
                    );
                }
            }

        } finally {

            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private void detectMinecraftFolder(
            String name
    ) {

        if (name.equals("versions")) {
            hasVersions = true;
        }

        if (name.equals("libraries")) {
            hasLibraries = true;
        }

        if (name.equals("assets")) {
            hasAssets = true;
        }

        if (name.equals("mods")) {
            hasMods = true;
        }

        if (name.equals("saves")) {
            hasSaves = true;
        }

        if (name.equals("logs")) {
            hasLogs = true;
        }
    }

    private void showResult() {

        StringBuilder result =
                new StringBuilder();

        result.append(
                "✓ Game Directory accessible\n\n"
        );

        result.append(
                "Minecraft Structure\n"
        );

        result.append(
                "────────────────────\n"
        );

        addMinecraftStatus(
                result,
                "versions",
                hasVersions
        );

        addMinecraftStatus(
                result,
                "libraries",
                hasLibraries
        );

        addMinecraftStatus(
                result,
                "assets",
                hasAssets
        );

        addMinecraftStatus(
                result,
                "mods",
                hasMods
        );

        addMinecraftStatus(
                result,
                "saves",
                hasSaves
        );

        addMinecraftStatus(
                result,
                "logs",
                hasLogs
        );

        result.append(
                "\nFolders ("
        );

        result.append(
                folderCount
        );

        result.append(
                "):\n"
        );

        if (folderCount == 0) {

            result.append(
                    "No folders found.\n"
            );

        } else {

            result.append(
                    folders
            );
        }

        result.append(
                "\nFiles ("
        );

        result.append(
                fileCount
        );

        result.append(
                "):\n"
        );

        if (fileCount == 0) {

            result.append(
                    "No files found.\n"
            );

        } else {

            result.append(
                    files
            );
        }

        txtScanResult.setText(
                result.toString()
        );
    }

    private void addMinecraftStatus(
            StringBuilder result,
            String name,
            boolean found
    ) {

        if (found) {

            result.append(
                    "✓ "
            );

        } else {

            result.append(
                    "○ "
            );
        }

        result.append(
                name
        );

        result.append(
                "\n"
        );
    }
}
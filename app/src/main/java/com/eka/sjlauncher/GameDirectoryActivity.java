package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;
import android.widget.Toast;

public class GameDirectoryActivity extends Activity {

    private static final int REQUEST_DIRECTORY = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        openAndroidFiles();
    }

    private void openAndroidFiles() {
        try {
            String authority =
                    getPackageName() + ".documents";

            Uri rootUri = DocumentsContract.buildRootUri(
                    authority,
                    "sj_launcher_root"
            );

            Intent intent = new Intent(
                    Intent.ACTION_OPEN_DOCUMENT_TREE
            );

            intent.putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    rootUri
            );

            intent.putExtra(
                    Intent.EXTRA_TITLE,
                    "SJLauncher"
            );

            startActivityForResult(
                    intent,
                    REQUEST_DIRECTORY
            );

        } catch (Exception e) {
            Log.e(
                    "SJLauncher",
                    "Unable to open Android Files",
                    e
            );

            Toast.makeText(
                    this,
                    "Unable to open SJLauncher directory",
                    Toast.LENGTH_LONG
            ).show();

            finish();
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data
    ) {
        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (requestCode == REQUEST_DIRECTORY
                && resultCode == RESULT_OK
                && data != null
                && data.getData() != null) {

            Uri uri = data.getData();

            try {
                getContentResolver().takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                );
            } catch (SecurityException e) {
                Log.w(
                        "SJLauncher",
                        "Could not persist directory permission",
                        e
                );
            }
        }

        finish();
    }
}

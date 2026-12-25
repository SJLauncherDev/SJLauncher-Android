package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class ExecuteJarActivity extends Activity {

    private Button btnSelectJar;
    private Button btnRunJar;
    private Button btnBackJar;
    private TextView txtSelectedJar;

    private Uri selectedJarUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_execute_jar);

        btnSelectJar = findViewById(R.id.btnSelectJar);
        btnRunJar = findViewById(R.id.btnRunJar);
        btnBackJar = findViewById(R.id.btnBackJar);
        txtSelectedJar = findViewById(R.id.txtSelectedJar);

        btnSelectJar.setOnClickListener(v -> {

            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/java-archive");

            startActivityForResult(intent, 100);
        });

        btnRunJar.setOnClickListener(v -> {

            if (selectedJarUri == null) {
                Toast.makeText(
                        this,
                        "Please select a JAR file",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            Toast.makeText(
                    this,
                    "JAR execution will be connected to the Minecraft Java runtime next",
                    Toast.LENGTH_LONG
            ).show();
        });

        btnBackJar.setOnClickListener(v -> finish());
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (requestCode == 100 &&
                resultCode == RESULT_OK &&
                data != null) {

            selectedJarUri = data.getData();

            if (selectedJarUri != null) {

                txtSelectedJar.setText(
                        "Selected:\n" +
                        selectedJarUri.toString()
                );

                btnRunJar.setEnabled(true);
            }
        }
    }
}
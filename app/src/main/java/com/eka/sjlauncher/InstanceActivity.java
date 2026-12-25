package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.Toast;

public class InstanceActivity extends Activity {

    private EditText edtInstanceName;
    private Spinner spinnerVersion;
    private Button btnSaveInstance;
    private Button btnBack;

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_instance);

        edtInstanceName = findViewById(R.id.edtInstanceName);
        spinnerVersion = findViewById(R.id.spinnerVersion);
        btnSaveInstance = findViewById(R.id.btnSaveInstance);
        btnBack = findViewById(R.id.btnBack);

        prefs = getSharedPreferences("SJLauncher", MODE_PRIVATE);

        String savedName =
                prefs.getString("instance_name", "Default Instance");

        String savedVersion =
                prefs.getString("minecraft_version", "1.21.11");

        edtInstanceName.setText(savedName);

        String[] versions = {
                "1.21.11",
                "1.21.10",
                "1.21.9",
                "1.21.8",
                "1.21.1",
                "1.20.6",
                "1.20.4",
                "1.20.1"
        };

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        versions
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerVersion.setAdapter(adapter);

        for (int i = 0; i < versions.length; i++) {
            if (versions[i].equals(savedVersion)) {
                spinnerVersion.setSelection(i);
                break;
            }
        }

        btnSaveInstance.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                String name =
                        edtInstanceName.getText().toString().trim();

                String version =
                        spinnerVersion.getSelectedItem().toString();

                if (name.isEmpty()) {
                    name = "Default Instance";
                }

                prefs.edit()
                        .putString("instance_name", name)
                        .putString("minecraft_version", version)
                        .apply();

                Toast.makeText(
                        InstanceActivity.this,
                        "Instance saved",
                        Toast.LENGTH_SHORT
                ).show();

                Intent intent =
                        new Intent(
                                InstanceActivity.this,
                                MainActivity.class
                        );

                intent.addFlags(
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                );

                startActivity(intent);
                finish();
            }
        });

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }
}
package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class RustInstanceActivity extends Activity {

    private EditText etInstanceName;
    private Spinner spGameVersion;
    private TextView tvEngineInfo;
    private Button btnCreate;

    private final String[] versions = {
            "Rust 1.0",
            "Rust 1.1",
            "Rust 1.2.5",
            "Rust 1.3.2",
            "Rust 1.4.7",
            "Rust 1.5.2",
            "Rust 1.6.4",
            "Horizon 26.3"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rust_instance);

        etInstanceName = findViewById(R.id.etRustInstanceName);
        spGameVersion = findViewById(R.id.spRustGameVersion);
        tvEngineInfo = findViewById(R.id.tvRustEngineInfo);
        btnCreate = findViewById(R.id.btnCreateRustInstance);

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        versions
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spGameVersion.setAdapter(adapter);

        spGameVersion.setOnItemSelectedListener(
                new android.widget.AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            android.widget.AdapterView<?> parent,
                            android.view.View view,
                            int position,
                            long id) {

                        String selected = versions[position];

                        if (selected.startsWith("Horizon")) {
                            tvEngineInfo.setText(
                                    "Engine: Horizon\n" +
                                    "Minecraft: 26.3 Vanilla\n" +
                                    "Java mods are not supported."
                            );
                        } else {
                            tvEngineInfo.setText(
                                    "Engine: Rust Craft\n" +
                                    "Selected version: " + selected +
                                    "\nNative engine files are required to launch."
                            );
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            android.widget.AdapterView<?> parent) {
                    }
                }
        );

        btnCreate.setOnClickListener(v -> createInstance());
    }

    private void createInstance() {

        String name = etInstanceName.getText()
                .toString()
                .trim();

        if (name.isEmpty()) {
            etInstanceName.setError("Enter instance name");
            return;
        }

        String selectedVersion =
                spGameVersion.getSelectedItem().toString();

        boolean isHorizon =
                selectedVersion.startsWith("Horizon");

        String engine = isHorizon
                ? "Horizon"
                : "Rust Craft";

        String instanceId = UUID.randomUUID().toString();

        File instanceFolder = null;
        File gameDirectory = null;

        try {

            // Existing instance metadata storage
            File root = new File(
                    getFilesDir(),
                    "rust-instances"
            );

            if (!root.exists() && !root.mkdirs()) {
                throw new Exception(
                        "Could not create instance folder"
                );
            }

            instanceFolder = new File(root, instanceId);

            if (!instanceFolder.mkdirs()) {
                throw new Exception(
                        "Could not create instance directory"
                );
            }

            String engineHome = "";

            if (isHorizon) {

                // Prepare shared Horizon engine folders
                HorizonInstanceStorage.prepareEngineDirectories(this);

                // Create separate Horizon game directory
                gameDirectory =
                        HorizonInstanceStorage.createInstanceDirectory(
                                this,
                                instanceId
                        );

                engineHome =
                        HorizonInstanceStorage.getEngineHome(this)
                                .getAbsolutePath();

            }

            // Save instance information
            JSONObject data = new JSONObject();

            data.put("id", instanceId);
            data.put("name", name);
            data.put("engine", engine);
            data.put("version", selectedVersion);
            data.put("createdAt", System.currentTimeMillis());
            data.put("launchReady", false);

            if (isHorizon) {
                data.put(
                        "gameDirectory",
                        gameDirectory.getAbsolutePath()
                );

                data.put(
                        "engineHome",
                        engineHome
                );

                data.put(
                        "loader",
                        "Vanilla"
                );

                data.put(
                        "minecraftVersion",
                        "26.3"
                );

            } else {
                data.put(
                        "gameDirectory",
                        ""
                );
            }

            File config = new File(
                    instanceFolder,
                    "instance.json"
            );

            try (FileOutputStream output =
                         new FileOutputStream(config)) {

                output.write(
                        data.toString(4).getBytes(
                                StandardCharsets.UTF_8
                        )
                );

                output.flush();
            }

            Toast.makeText(
                    this,
                    engine + " instance created",
                    Toast.LENGTH_LONG
            ).show();

            finish();

        } catch (Exception e) {

            // Remove incomplete metadata folder
            if (instanceFolder != null &&
                    instanceFolder.exists()) {
                deleteDirectory(instanceFolder);
            }

            Toast.makeText(
                    this,
                    "Instance creation failed: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void deleteDirectory(File directory) {

        if (directory == null || !directory.exists()) {
            return;
        }

        File[] files = directory.listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    deleteDirectory(file);
                } else {
                    file.delete();
                }
            }
        }

        directory.delete();
    }
}

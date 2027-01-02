package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.AdapterView;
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
import java.util.Locale;
import java.util.UUID;

public final class HorizonCreateInstanceActivity extends Activity {

    private EditText nameInput;
    private Spinner versionSpinner;
    private TextView statusText;
    private Button createButton;
    private Button addAccountButton;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_horizon_create_instance);

        nameInput = findViewById(R.id.horizonInstanceName);
        versionSpinner = findViewById(R.id.horizonMinecraftVersion);
        statusText = findViewById(R.id.horizonInstanceStatus);
        createButton = findViewById(R.id.horizonCreateButton);
        addAccountButton = findViewById(R.id.btnAddAccount);

        AccountDisplayHelper.bind(addAccountButton, this);
        addAccountButton.setOnClickListener(v ->
                startActivity(new Intent(this, AddAccountActivity.class)));

        findViewById(R.id.btnHorizonHome).setOnClickListener(v -> finish());

        String[] versions = {
                "Horizon 26.3",
                "Horizon 26.4",
                "Horizon 26.4.1"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, R.layout.sj_spinner_item, android.R.id.text1, versions);
        adapter.setDropDownViewResource(R.layout.sj_spinner_dropdown_item);
        versionSpinner.setAdapter(adapter);
        nameInput.setText(versions[0]);
        versionSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent, android.view.View view,
                            int position, long id) {
                        if (position >= 0 && position < versions.length) {
                            nameInput.setText(versions[position]);
                            nameInput.setSelection(nameInput.length());
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                });
        versionSpinner.setSelection(0);

        createButton.setOnClickListener(v -> createInstance());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (addAccountButton != null) {
            AccountDisplayHelper.bind(addAccountButton, this);
        }
    }

    private void createInstance() {
        String name = nameInput.getText() == null
                ? "" : nameInput.getText().toString().trim();
        String selectedVersion = versionSpinner.getSelectedItem() == null
                ? "" : versionSpinner.getSelectedItem().toString();
        String version = selectedVersion.replaceFirst("^Horizon\\s+", "");

        if (name.isEmpty()) {
            nameInput.setError("Enter an instance name");
            return;
        }
        if (name.length() > 48) {
            nameInput.setError("Use 48 characters or fewer");
            return;
        }
        if (!version.matches("26\\.3|26\\.4|26\\.4\\.1")) {
            statusText.setText("Select a supported Horizon version.");
            return;
        }

        createButton.setEnabled(false);
        try {
            String id = "horizon_" + UUID.randomUUID()
                    .toString().replace("-", "").toLowerCase(Locale.ROOT);
            File directory = HorizonInstanceStorage.createInstanceDirectory(this, id);

            JSONObject metadata = new JSONObject();
            metadata.put("schema_version", 1);
            metadata.put("id", id);
            metadata.put("name", name);
            metadata.put("minecraft_version", version);
            metadata.put("minecraftVersion", version);
            metadata.put("version", version);
            metadata.put("loader", "vanilla");
            metadata.put("engine", "Horizon");
            metadata.put("type", "Horizon");
            HorizonInstanceStorage.prepareEngineDirectories(this);
            metadata.put("engineHome", HorizonInstanceStorage.getEngineHome(this).getAbsolutePath());
            metadata.put("gameDirectory", directory.getAbsolutePath());
            metadata.put("game_directory_path", directory.getAbsolutePath());
            metadata.put("backend", "native_horizon");
            metadata.put("launch_state", "not_enabled");
            metadata.put("created_at", System.currentTimeMillis());

            File metadataFile = new File(directory, "instance.json");
            File temporary = new File(directory, "instance.json.tmp");
            byte[] bytes = metadata.toString(2).getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream output = new FileOutputStream(temporary)) {
                output.write(bytes);
                output.flush();
                output.getFD().sync();
            }
            if (metadataFile.exists() && !metadataFile.delete()) {
                throw new java.io.IOException("Cannot replace instance metadata");
            }
            if (!temporary.renameTo(metadataFile)) {
                throw new java.io.IOException("Cannot publish instance metadata");
            }

            statusText.setText(
                    "Instance created. Native launch is currently disabled " +
                    "until the Horizon runtime and profile are validated.");
            Toast.makeText(this, "Horizon instance created: " + name,
                    Toast.LENGTH_LONG).show();
            finish();
        } catch (Exception error) {
            statusText.setText("Could not create instance: "
                    + (error.getMessage() == null ? "Unknown error" : error.getMessage()));
            createButton.setEnabled(true);
        }
    }
}

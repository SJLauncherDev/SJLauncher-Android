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
        statusText.setText("Preparing Horizon resources...");
        Thread worker = new Thread(() -> {
            try {
                HorizonInstanceStorage.prepareEngineDirectories(this);
                File engineHome = HorizonInstanceStorage.getEngineHome(this);
                File resourceDirectory =
                        HorizonInstanceStorage.getResourceDirectory(this, version);
                com.eka.sjlauncher.engine.sjhe.SJHEResourceInstallationManager.install(
                        this, resourceDirectory,
                        message -> runOnUiThread(() ->
                                statusText.setText(message)));

                if (!com.eka.sjlauncher.engine.sjhe.SJHEResourceInstallationManager
                        .isInstalled(resourceDirectory)) {
                    throw new java.io.IOException(
                            "Horizon resources failed structural validation.");
                }

                com.eka.sjlauncher.engine.sjhe.SJHESharedEngineServices resourceServices =
                        HorizonInstanceStorage.getSharedEngineServices(this, version);
                com.eka.sjlauncher.engine.sjhe.SJHEResourceRegistryService.LookupResult
                        registryProbe = resourceServices.getResources().lookup(
                                "sjhe:validation", "sjhe:validation");
                com.eka.sjlauncher.engine.sjhe.SJHEResourceRegistryService.LookupResult
                        attributeProbe = resourceServices.getResources().lookupAttribute(
                                "sjhe_validation_probe");
                if (registryProbe.getStatus()
                        == com.eka.sjlauncher.engine.sjhe.SJHEResourceRegistryService.LookupResult.Status.INVALID_DATA
                        || registryProbe.getStatus()
                        == com.eka.sjlauncher.engine.sjhe.SJHEResourceRegistryService.LookupResult.Status.RESOURCE_UNAVAILABLE
                        || attributeProbe.getStatus()
                        == com.eka.sjlauncher.engine.sjhe.SJHEResourceRegistryService.LookupResult.Status.INVALID_DATA
                        || attributeProbe.getStatus()
                        == com.eka.sjlauncher.engine.sjhe.SJHEResourceRegistryService.LookupResult.Status.RESOURCE_UNAVAILABLE) {
                    throw new java.io.IOException(
                            "SJHE could not read the selected version's resource JSON.");
                }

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
                metadata.put("engineHome", engineHome.getAbsolutePath());
                metadata.put("gameDirectory", directory.getAbsolutePath());
                metadata.put("game_directory_path", directory.getAbsolutePath());
                metadata.put("backend", "native_horizon");
                metadata.put("launch_state", "not_enabled");
                metadata.put("native_launch_allowed", false);
                metadata.put("resource_state", "installed_structurally_validated");
                metadata.put("resource_directory", resourceDirectory.getAbsolutePath());
                metadata.put("resource_version", version);
                metadata.put("resource_registry_state", "json_readable");
                metadata.put("created_at", System.currentTimeMillis());

                File metadataFile = new File(directory, "instance.json");
                File temporary = new File(directory, "instance.json.tmp");
                byte[] bytes = metadata.toString(2).getBytes(StandardCharsets.UTF_8);
                try (FileOutputStream output = new FileOutputStream(temporary)) {
                    output.write(bytes);
                    output.flush();
                    output.getFD().sync();
                }
                if (!temporary.renameTo(metadataFile)) {
                    throw new java.io.IOException("Cannot publish instance metadata");
                }

                runOnUiThread(() -> {
                    statusText.setText(
                            "Instance created. Horizon resources are installed. " +
                            "Native launch remains disabled until the runtime is validated.");
                    Toast.makeText(this, "Horizon instance created: " + name,
                            Toast.LENGTH_LONG).show();
                    finish();
                });
            } catch (Exception error) {
                String message = error.getMessage() == null
                        ? "Unknown error" : error.getMessage();
                runOnUiThread(() -> {
                    statusText.setText("Could not create instance: " + message);
                    createButton.setEnabled(true);
                });
            }
        }, "sjhe-create-instance");
        worker.start();
    }
}

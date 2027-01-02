package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * Creates an isolated SJ Horizon Engine instance directory and metadata.
 * Creating an instance does not imply that the native game runtime is ready.
 */
public final class HorizonCreateInstanceActivity extends Activity {

    private EditText nameInput;
    private EditText versionInput;
    private TextView statusText;
    private Button createButton;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_horizon_create_instance);

        nameInput = findViewById(R.id.horizonInstanceName);
        versionInput = findViewById(R.id.horizonMinecraftVersion);
        statusText = findViewById(R.id.horizonInstanceStatus);
        createButton = findViewById(R.id.horizonCreateButton);

        findViewById(R.id.horizonBackButton).setOnClickListener(v -> finish());
        createButton.setOnClickListener(v -> createInstance());
    }

    private void createInstance() {
        String name = nameInput.getText() == null
                ? "" : nameInput.getText().toString().trim();
        String version = versionInput.getText() == null
                ? "" : versionInput.getText().toString().trim();

        if (name.isEmpty()) {
            nameInput.setError("Enter an instance name");
            return;
        }
        if (name.length() > 48) {
            nameInput.setError("Use 48 characters or fewer");
            return;
        }
        if (!version.matches("[0-9]+\\.[0-9]+(?:\\.[0-9]+)?")) {
            versionInput.setError("Enter a version such as 26.3");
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
            Toast.makeText(this,
                    "Horizon instance created: " + name,
                    Toast.LENGTH_LONG).show();
            finish();
        } catch (Exception error) {
            statusText.setText("Could not create instance: "
                    + (error.getMessage() == null ? "Unknown error" : error.getMessage()));
            createButton.setEnabled(true);
        }
    }
}

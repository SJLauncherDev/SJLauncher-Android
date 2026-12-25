package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class InstanceSettingsActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        if (btnAddAccount != null) AccountDisplayHelper.bind(btnAddAccount, this);
    }


    private static final String PREFS_NAME = "SJLauncher";
    private static final String INSTANCES_KEY = "instances_json";

    private static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private EditText editInstanceName;
    private EditText editJvmArguments;

    private TextView btnSelectVersion;
    private TextView btnControlLayout;
    private TextView btnSharedData;
    private TextView btnJavaRuntime;
    private TextView btnRenderer;
    private TextView btnSave;
    private TextView btnDelete;
    private TextView btnHome;

    private Button btnAddAccount;

    private SharedPreferences prefs;

    private String selectedVersion = "";
    private String instanceType = "Vanilla";
    private String editingInstanceName = "";

    private boolean isEditing = false;
    private boolean versionRequestRunning = false;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_instance_settings);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        editInstanceName = findViewById(R.id.editInstanceName);
        editJvmArguments = findViewById(R.id.editJvmArguments);

        btnSelectVersion = findViewById(R.id.btnSelectVersion);
        btnControlLayout = findViewById(R.id.btnControlLayout);
        btnSharedData = findViewById(R.id.btnSharedData);
        btnJavaRuntime = findViewById(R.id.btnJavaRuntime);
        btnRenderer = findViewById(R.id.btnRenderer);
        btnSave = findViewById(R.id.btnSave);
        btnDelete = findViewById(R.id.btnDelete);
        btnHome = findViewById(R.id.btnHome);
        btnAddAccount = findViewById(R.id.btnAddAccount);
        AccountDisplayHelper.bind(btnAddAccount, this);

        String incomingType =
                getIntent().getStringExtra("instance_type");

        if (incomingType != null && !incomingType.trim().isEmpty()) {
            instanceType = incomingType.trim();
        } else {
            instanceType = prefs.getString(
                    "instance_type",
                    "Vanilla"
            );
        }

        String editName =
                getIntent().getStringExtra("edit_instance_name");

        editingInstanceName =
                editName == null ? "" : editName.trim();

        isEditing = !editingInstanceName.isEmpty();

        // ADD ACCOUNT - ORIGINAL FUNCTIONALITY PRESERVED.
        btnAddAccount.setOnClickListener(v ->
                startActivity(new Intent(
                        InstanceSettingsActivity.this,
                        AddAccountActivity.class
                ))
        );

        // HOME
        btnHome.setOnClickListener(v -> finish());

        if (isEditing) {
            loadInstanceForEdit();
            btnDelete.setVisibility(View.VISIBLE);
        } else {
            selectedVersion = "";

            editInstanceName.setText("");
            editJvmArguments.setText("");

            btnSelectVersion.setText("Select Version");
            btnSharedData.setText("Default");
            btnJavaRuntime.setText("Auto");
            btnRenderer.setText("Auto");

            btnDelete.setVisibility(View.GONE);
        }

        btnSelectVersion.setOnClickListener(
                v -> openVersionSelector()
        );

        btnSave.setOnClickListener(v -> saveInstance());

        btnDelete.setOnClickListener(
                v -> confirmDeleteInstance()
        );

        // BROWSE MODPACK
        // Existing XML ID is preserved.
        btnControlLayout.setText("Browse Modpack");

        btnControlLayout.setText("Browse Modpack");

btnControlLayout.setOnClickListener(v -> {
    Intent intent = new Intent(
            InstanceSettingsActivity.this,
            InstanceContentActivity.class
    );

    startActivity(intent);
});

        // SHARED DATA
        btnSharedData.setOnClickListener(v ->
                showChoiceDialog(
                        "Shared Data",
                        new String[]{
                                "Default",
                                "Shared"
                        },
                        btnSharedData
                )
        );

        // JAVA RUNTIME
        btnJavaRuntime.setOnClickListener(v ->
                showChoiceDialog(
                        "Java Runtime",
                        new String[]{
                                "Auto",
                                "Java 8",
                                "Java 17",
                                "Java 21",
                                "Java 25"
                        },
                        btnJavaRuntime
                )
        );

        // RENDERER
        btnRenderer.setOnClickListener(v ->
                showChoiceDialog(
                        "Renderer",
                        new String[]{
                                "Auto",
                                "Krypton Wrapper",
                                "GL4ES",
                                "MobileGlues",
                                "Kopper Zink",
                                "VirGLRenderer",
                                "Freedreno (Adreno GPU)",
                                "Panfrost (Mali GPU)",
                                "ANGLE"
                        },
                        btnRenderer
                )
        );

        if (!isEditing) {
            loadLatestRelease();
        }
    }

    private void loadInstanceForEdit() {
        try {
            String jsonString = prefs.getString(
                    "instance_" + editingInstanceName,
                    null
            );

            if (jsonString == null) {
                editInstanceName.setText(editingInstanceName);

                selectedVersion = prefs.getString(
                        "instance_version",
                        ""
                );

                if (selectedVersion == null) {
                    selectedVersion = "";
                }

                btnSelectVersion.setText(
                        selectedVersion.isEmpty()
                                ? "Select Version"
                                : selectedVersion
                );

                instanceType = prefs.getString(
                        "instance_type",
                        "Vanilla"
                );

                btnSharedData.setText(
                        prefs.getString(
                                "instance_shared_data",
                                "Default"
                        )
                );

                btnJavaRuntime.setText(
                        convertRuntimeForDisplay(
                                prefs.getString(
                                        "instance_java",
                                        "Auto"
                                )
                        )
                );

                btnRenderer.setText(
                        rendererForDisplay(prefs.getString(
                                "instance_renderer",
                                "Auto"
                        ))
                );

                editJvmArguments.setText(
                        prefs.getString(
                                "jvm_arguments",
                                ""
                        )
                );

                return;
            }

            JSONObject instance = new JSONObject(jsonString);

            editInstanceName.setText(
                    instance.optString(
                            "name",
                            editingInstanceName
                    )
            );

            editJvmArguments.setText(
                    instance.optString(
                            "jvm_arguments",
                            ""
                    )
            );

            selectedVersion = instance.optString(
                    "version",
                    instance.optString(
                            "instance_version",
                            ""
                    )
            );

            btnSelectVersion.setText(
                    selectedVersion.isEmpty()
                            ? "Select Version"
                            : selectedVersion
            );

            btnSharedData.setText(
                    instance.optString(
                            "shared_data",
                            "Default"
                    )
            );

            btnJavaRuntime.setText(
                    convertRuntimeForDisplay(
                            instance.optString(
                                    "java_runtime",
                                    "Auto"
                            )
                    )
            );

            btnRenderer.setText(
                    rendererForDisplay(instance.optString(
                            "renderer",
                            "Auto"
                    ))
            );

            instanceType = instance.optString(
                    "type",
                    prefs.getString(
                            "instance_type",
                            "Vanilla"
                    )
            );

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Could not load instance settings",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // Convert legacy labels and saved renderer IDs into readable UI labels.
    private String rendererForDisplay(String renderer) {
        if (renderer == null || renderer.trim().isEmpty()
                || "auto".equalsIgnoreCase(renderer.trim())) {
            return "Auto";
        }

        String normalized = SJLaunchEngine.Renderer.normalize(renderer);
        switch (normalized) {
            case SJLaunchEngine.Renderer.KRYPTON:
                return "Krypton Wrapper";
            case SJLaunchEngine.Renderer.GL4ES:
                return "GL4ES";
            case SJLaunchEngine.Renderer.MOBILEGLUES:
                return "MobileGlues";
            case SJLaunchEngine.Renderer.KOPPER_ZINK:
                return "Kopper Zink";
            case SJLaunchEngine.Renderer.VIRGL:
                return "VirGLRenderer";
            case SJLaunchEngine.Renderer.FREEDRENO:
                return "Freedreno (Adreno GPU)";
            case SJLaunchEngine.Renderer.PANFROST:
                return "Panfrost (Mali GPU)";
            case SJLaunchEngine.Renderer.ANGLE:
                return "ANGLE";
            default:
                return renderer;
        }
    }

    // Persist stable renderer IDs while preserving the existing Auto option.
    private String rendererForStorage(String renderer) {
        if (renderer == null || renderer.trim().isEmpty()
                || "auto".equalsIgnoreCase(renderer.trim())) {
            return "Auto";
        }
        return SJLaunchEngine.Renderer.normalize(renderer);
    }

    // Legacy Default value is also supported.
    private String convertRuntimeForDisplay(String runtime) {

        if (runtime == null || runtime.trim().isEmpty()
                || "Default".equalsIgnoreCase(runtime)
                || "Auto".equalsIgnoreCase(runtime)) {
            return "Auto";
        }

        return runtime;
    }

    // Runtime Manager uses Auto internally.
    private String convertRuntimeForStorage(String runtime) {

        if (runtime == null || runtime.trim().isEmpty()
                || "Default".equalsIgnoreCase(runtime)
                || "Auto".equalsIgnoreCase(runtime)) {
            return "Auto";
        }

        return runtime;
    }

    private void loadLatestRelease() {
        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                connection = (HttpURLConnection)
                        new URL(MANIFEST_URL).openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(12000);

                int code = connection.getResponseCode();

                if (code < 200 || code >= 300) {
                    throw new Exception("HTTP " + code);
                }

                StringBuilder body = new StringBuilder();

                try (InputStream input = connection.getInputStream();
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(
                                     input,
                                     StandardCharsets.UTF_8
                             ))) {

                    String line;

                    while ((line = reader.readLine()) != null) {
                        body.append(line);
                    }
                }

                JSONObject root = new JSONObject(body.toString());
                JSONObject latest = root.optJSONObject("latest");

                String release = latest == null
                        ? ""
                        : latest.optString("release", "");

                if (!release.isEmpty()) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (selectedVersion.isEmpty()) {
                            selectedVersion = release;
                            btnSelectVersion.setText(release);
                        }
                    });
                }

            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(
                                this,
                                "Could not load latest version",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void openVersionSelector() {

        if (versionRequestRunning) {
            return;
        }

        versionRequestRunning = true;

        ProgressDialog progress = new ProgressDialog(this);
        progress.setMessage("Loading Minecraft versions...");
        progress.setIndeterminate(true);
        progress.setCancelable(true);

        progress.setOnCancelListener(dialog ->
                versionRequestRunning = false
        );

        progress.show();

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                connection = (HttpURLConnection)
                        new URL(MANIFEST_URL).openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setUseCaches(false);

                int code = connection.getResponseCode();

                if (code < 200 || code >= 300) {
                    throw new Exception("HTTP " + code);
                }

                StringBuilder body = new StringBuilder();

                try (InputStream input = connection.getInputStream();
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(
                                     input,
                                     StandardCharsets.UTF_8
                             ))) {

                    String line;

                    while ((line = reader.readLine()) != null) {
                        body.append(line);
                    }
                }

                JSONObject root = new JSONObject(body.toString());
                JSONArray versions = root.optJSONArray("versions");

                LinkedHashMap<String, ArrayList<String>> groups =
                        new LinkedHashMap<>();

                groups.put("Release", new ArrayList<>());
                groups.put("Snapshot", new ArrayList<>());
                groups.put("April Fool", new ArrayList<>());
                groups.put("Old Beta", new ArrayList<>());
                groups.put("Old Alpha", new ArrayList<>());

                if (versions != null) {
                    for (int i = 0; i < versions.length(); i++) {

                        JSONObject item =
                                versions.optJSONObject(i);

                        if (item == null) {
                            continue;
                        }

                        String id = item.optString("id", "");
                        String type = item.optString("type", "");

                        String releaseTime =
                                item.optString("releaseTime", "");

                        if (id.trim().isEmpty()) {
                            continue;
                        }

                        if (isAprilFoolVersion(id, releaseTime)) {
                            groups.get("April Fool").add(id);

                        } else if ("release".equals(type)) {
                            groups.get("Release").add(id);

                        } else if ("snapshot".equals(type)) {
                            groups.get("Snapshot").add(id);

                        } else if ("old_beta".equals(type)) {
                            groups.get("Old Beta").add(id);

                        } else if ("old_alpha".equals(type)) {
                            groups.get("Old Alpha").add(id);
                        }
                    }
                }

                final LinkedHashMap<String, ArrayList<String>> result =
                        groups;

                runOnUiThread(() -> {
                    versionRequestRunning = false;

                    if (progress.isShowing()) {
                        progress.dismiss();
                    }

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    showVersionCategoryDialog(result);
                });

            } catch (Exception e) {

                String message = e.getMessage() == null
                        ? "Network error"
                        : e.getMessage();

                runOnUiThread(() -> {
                    versionRequestRunning = false;

                    if (progress.isShowing()) {
                        progress.dismiss();
                    }

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    new AlertDialog.Builder(this)
                            .setTitle("Version Select")
                            .setMessage(
                                    "Unable to load Minecraft versions.\n\n"
                                            + message
                            )
                            .setPositiveButton(
                                    "Retry",
                                    (dialog, which) ->
                                            openVersionSelector()
                            )
                            .setNegativeButton("Cancel", null)
                            .show();
                });

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private boolean isAprilFoolVersion(
            String id,
            String releaseTime) {

        String lower = id.toLowerCase(
                java.util.Locale.ROOT
        );

        if (lower.contains("infinite")
                || lower.contains("potato")
                || lower.contains("craftmine")
                || lower.contains("oneblockatatime")
                || lower.contains("vote_update")
                || lower.contains("trickytrial")) {
            return true;
        }

        return releaseTime != null
                && releaseTime.length() >= 10
                && "04".equals(releaseTime.substring(5, 7))
                && "01".equals(releaseTime.substring(8, 10));
    }

    private void showVersionCategoryDialog(
            LinkedHashMap<String, ArrayList<String>> groups) {

        ArrayList<String> labels = new ArrayList<>();
        ArrayList<String> keys = new ArrayList<>();

        for (Map.Entry<String, ArrayList<String>> entry
                : groups.entrySet()) {

            if (!entry.getValue().isEmpty()) {

                labels.add(
                        entry.getKey()
                                + " ("
                                + entry.getValue().size()
                                + ")"
                );

                keys.add(entry.getKey());
            }
        }

        if (labels.isEmpty()) {
            Toast.makeText(
                    this,
                    "No versions found",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Select Minecraft Version")
                .setItems(
                        labels.toArray(new String[0]),
                        (dialog, which) -> {

                            String key = keys.get(which);

                            showVersionListDialog(
                                    key,
                                    groups.get(key)
                            );
                        }
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showVersionListDialog(
            String category,
            ArrayList<String> versions) {

        if (versions == null || versions.isEmpty()) {
            return;
        }

        String[] items = versions.toArray(new String[0]);

        new AlertDialog.Builder(this)
                .setTitle(category + " Versions")
                .setItems(items, (dialog, which) -> {
                    selectedVersion = items[which];
                    btnSelectVersion.setText(selectedVersion);
                })
                .setNeutralButton(
                        "Back",
                        (dialog, which) -> openVersionSelector()
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showChoiceDialog(
            String title,
            String[] choices,
            TextView target) {

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(
                        choices,
                        (dialog, which) ->
                                target.setText(choices[which])
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    private JSONArray readInstances() {
        try {
            return new JSONArray(
                    prefs.getString(INSTANCES_KEY, "[]")
            );
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private JSONArray updateInstancesList(
            JSONObject instance,
            String oldName) {

        JSONArray existing = readInstances();
        JSONArray updated = new JSONArray();

        boolean inserted = false;

        String newName = instance.optString("name", "");

        for (int i = 0; i < existing.length(); i++) {

            JSONObject item = existing.optJSONObject(i);

            if (item == null) {
                continue;
            }

            String name = item.optString("name", "");
            String itemId = item.optString("id", "");
            String newId = instance.optString("id", "");

            boolean matchesId = !newId.isEmpty() && newId.equals(itemId);
            boolean matchesNew = name.equals(newName);
            boolean matchesOld = oldName != null
                    && !oldName.isEmpty()
                    && name.equals(oldName);

            if (matchesId || matchesNew || matchesOld) {

                if (!inserted) {
                    updated.put(instance);
                    inserted = true;
                }

            } else {
                updated.put(item);
            }
        }

        if (!inserted) {
            updated.put(instance);
        }

        return updated;
    }

    private void saveInstance() {

        String instanceName = editInstanceName.getText()
                .toString()
                .trim();

        String jvmArguments = editJvmArguments.getText()
                .toString()
                .trim();

        if (instanceName.isEmpty()) {
            editInstanceName.setError("Enter instance name");
            editInstanceName.requestFocus();
            return;
        }

        if (selectedVersion == null
                || selectedVersion.trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Please select a Minecraft version",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String oldJson = isEditing
                ? prefs.getString(
                        "instance_" + editingInstanceName,
                        null
                )
                : null;

        // Older installations may have the instance only in instances_json.
        // Recover the complete object before editing so loader/account metadata
        // is not lost when the per-name preference key is absent.
        if (oldJson == null && isEditing) {
            JSONArray savedInstances = readInstances();
            for (int i = 0; i < savedInstances.length(); i++) {
                JSONObject saved = savedInstances.optJSONObject(i);
                if (saved != null && editingInstanceName.equals(
                        saved.optString("name", ""))) {
                    oldJson = saved.toString();
                    break;
                }
            }
        }

        try {

            String existingJson = prefs.getString(
                    "instance_" + instanceName,
                    null
            );

            if (existingJson != null
                    && (!isEditing
                    || !instanceName.equals(editingInstanceName))) {

                editInstanceName.setError(
                        "This instance name already exists"
                );

                editInstanceName.requestFocus();
                return;
            }

            // Start from the existing object so future/loader-specific metadata
            // is not discarded when the user changes ordinary settings.
            JSONObject instance = oldJson == null
                    ? new JSONObject()
                    : new JSONObject(oldJson);

            String stableId = instance.optString("id", "").trim();
            if (stableId.isEmpty()) {
                stableId = UUID.randomUUID().toString();
            }

            if (selectedVersion.contains("/") || selectedVersion.contains("\\")
                    || ".".equals(selectedVersion) || "..".equals(selectedVersion)) {
                throw new IllegalArgumentException("Invalid Minecraft profile ID");
            }

            String gameDirectoryPath = instance.optString("game_directory_path", "").trim();
            if (gameDirectoryPath.isEmpty()) {
                gameDirectoryPath = new java.io.File(getFilesDir(), ".minecraft").getCanonicalPath();
            }

            instance.put("id", stableId);
            instance.put("schema_version", Math.max(2, instance.optInt("schema_version", 1)));
            instance.put("game_directory_path", gameDirectoryPath);
            String instanceBaseVersion = selectedVersion;
            boolean loaderInstance = false;
            if (oldJson != null) {
                JSONObject old = new JSONObject(oldJson);
                loaderInstance = old.has("loader_version")
                        || !"Vanilla".equalsIgnoreCase(
                                old.optString("type", "Vanilla"));
                if (loaderInstance) {
                    String savedBaseVersion = old.optString(
                            "base_version",
                            old.optString("instance_version", "")
                    ).trim();
                    if (!savedBaseVersion.isEmpty()
                            && !savedBaseVersion.equals(
                                    old.optString("version", ""))) {
                        instanceBaseVersion = savedBaseVersion;
                    } else {
                        // Recover the inherited Minecraft version for older
                        // loader instances whose instance_version was saved
                        // incorrectly as the loader profile ID.
                        try {
                            File oldGameDirectory =
                                    MinecraftInstancePaths.resolveGameDirectory(this, old);
                            File oldProfile =
                                    MinecraftInstancePaths.resolveProfileJson(
                                            oldGameDirectory, old);
                            JSONObject oldMetadata =
                                    MinecraftVersionManager.readVersionMetadata(oldProfile);
                            String inherited = oldMetadata.optString(
                                    "inheritsFrom", "").trim();
                            if (!inherited.isEmpty()) {
                                instanceBaseVersion = inherited;
                            }
                        } catch (Exception ignored) {
                            // Keep the selected value; launch validation will
                            // report a missing or invalid base profile.
                        }
                    }
                }
            }

            instance.put("name", instanceName);
            instance.put("version", selectedVersion);
            instance.put("instance_version", instanceBaseVersion);
            if (loaderInstance) {
                instance.put("base_version", instanceBaseVersion);
            }
            instance.put("jvm_arguments", jvmArguments);
            instance.put("shared_data", btnSharedData.getText().toString());
            instance.put("java_runtime", convertRuntimeForStorage(
                    btnJavaRuntime.getText().toString()));
            instance.put("renderer", rendererForStorage(btnRenderer.getText().toString()));
            instance.put("type", instanceType);

            // Keep profile_json synchronized with the selected profile and the
            // instance's own game directory; never retain a stale profile path.
            java.io.File gameDirectory =
                    MinecraftInstancePaths.resolveGameDirectory(this, instance);
            java.io.File profileJson = new java.io.File(
                    new java.io.File(
                            new java.io.File(gameDirectory, "versions"),
                            selectedVersion),
                    selectedVersion + ".json");
            instance.put("profile_json", profileJson.getCanonicalPath());

            JSONArray updatedList = updateInstancesList(
                    instance,
                    isEditing ? editingInstanceName : null
            );

            String selected = prefs.getString(
                    "selected_instance",
                    ""
            );

            SharedPreferences.Editor editor = prefs.edit();

            editor.putString(
                    "instance_" + instanceName,
                    instance.toString()
            );

            editor.putString(
                    INSTANCES_KEY,
                    updatedList.toString()
            );

            if (!isEditing
                    || selected.equals(editingInstanceName)
                    || selected.equals(instanceName)) {

                editor.putString(
                        "selected_instance",
                        instanceName
                );
                editor.putString("selected_instance_id", stableId);
                editor.putString("selected_game_directory", gameDirectoryPath);

                editor.putString(
                        "instance_version",
                        selectedVersion
                );

                editor.putString(
                        "instance_type",
                        instanceType
                );

                editor.putString(
                        "instance_java",
                        convertRuntimeForStorage(
                                btnJavaRuntime.getText().toString()
                        )
                );

                editor.putString(
                        "instance_renderer",
                        rendererForStorage(btnRenderer.getText().toString())
                );

                editor.putString(
                        "instance_shared_data",
                        btnSharedData.getText().toString()
                );

                editor.putString(
                        "jvm_arguments",
                        jvmArguments
                );
            }

            if (isEditing
                    && !editingInstanceName.equals(instanceName)) {

                editor.remove(
                        "instance_" + editingInstanceName
                );
            }

            editor.apply();

            Toast.makeText(
                    this,
                    "Instance saved",
                    Toast.LENGTH_SHORT
            ).show();

            finish();

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Failed to save instance: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void copyIfPresent(
            JSONObject source,
            JSONObject target,
            String key) {

        if (source.has(key)) {
            targetPut(target, key, source.opt(key));
        }
    }

    private void targetPut(
            JSONObject target,
            String key,
            Object value) {

        try {
            target.put(key, value);
        } catch (Exception ignored) {
        }
    }

    private void confirmDeleteInstance() {

        if (!isEditing) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete Instance")
                .setMessage(
                        "Are you sure you want to delete this instance?"
                )
                .setPositiveButton(
                        "Delete",
                        (dialog, which) -> deleteInstance()
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteInstance() {

        if (!isEditing) {
            return;
        }

        JSONArray existing = readInstances();
        JSONArray updated = new JSONArray();

        for (int i = 0; i < existing.length(); i++) {

            JSONObject item = existing.optJSONObject(i);

            if (item == null) {
                continue;
            }

            if (!item.optString("name", "")
                    .equals(editingInstanceName)) {

                updated.put(item);
            }
        }

        SharedPreferences.Editor editor = prefs.edit();

        editor.remove(
                "instance_" + editingInstanceName
        );

        editor.putString(
                INSTANCES_KEY,
                updated.toString()
        );

        String selected = prefs.getString(
                "selected_instance",
                ""
        );

        if (editingInstanceName.equals(selected)) {

            editor.putString("selected_instance", "");
            editor.putString("instance_version", "");
            editor.putString("instance_type", "Vanilla");
            editor.putString("instance_java", "Auto");
            editor.putString("instance_renderer", "Auto");
            editor.putString("instance_shared_data", "Default");
            editor.putString("jvm_arguments", "");
        }

        editor.apply();

        Toast.makeText(
                this,
                "Instance deleted",
                Toast.LENGTH_SHORT
        ).show();

        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
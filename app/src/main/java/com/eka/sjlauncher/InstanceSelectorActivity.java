package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.EditText;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

public class InstanceSelectorActivity extends Activity {

    private static final String PREFS_NAME = "SJLauncher";
    private static final String INSTANCES_KEY = "instances_json";

    private static final int BG = Color.rgb(7, 26, 43);
    private static final int PANEL = Color.rgb(11, 33, 52);
    private static final int SELECTED = Color.rgb(11, 58, 91);
    private static final int BLUE = Color.rgb(0, 183, 255);
    private static final int GREEN = Color.rgb(0, 217, 154);
    private static final int WHITE = Color.rgb(231, 251, 255);
    private static final int MUTED = Color.rgb(142, 181, 199);

    private SharedPreferences prefs;
    private LinearLayout instanceList;
    private TextView emptyMessage;
    private TextView selectedSummary;
    private Button btnCreateInstance;
    private Button btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_instance_selector);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        btnBack = findViewById(R.id.btnBackInstance);
        btnCreateInstance = findViewById(R.id.btnCreateInstance);
        instanceList = findViewById(R.id.instanceList);

        btnBack.setOnClickListener(v -> finish());

        btnCreateInstance.setOnClickListener(v -> {
            startActivity(new Intent(
                    InstanceSelectorActivity.this,
                    CreateInstanceActivity.class
            ));
        });

        instanceList.removeAllViews();

        emptyMessage = new TextView(this);
        emptyMessage.setText(
                "No instances yet.\nCreate an instance to get started."
        );
        emptyMessage.setTextColor(MUTED);
        emptyMessage.setTextSize(14);
        emptyMessage.setGravity(Gravity.CENTER);
        emptyMessage.setPadding(dp(24), dp(28), dp(24), dp(28));
        emptyMessage.setVisibility(View.GONE);

        selectedSummary = new TextView(this);
        selectedSummary.setTextColor(BLUE);
        selectedSummary.setTextSize(12);
        selectedSummary.setPadding(dp(18), dp(8), dp(18), dp(8));
        selectedSummary.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshInstances();
    }

    private void refreshInstances() {

        instanceList.removeAllViews();

        JSONArray instances = readInstances();

        String selectedName =
                prefs.getString("selected_instance", "");

        boolean selectedFound = false;

        if (instances.length() == 0) {
            emptyMessage.setVisibility(View.VISIBLE);
            selectedSummary.setVisibility(View.GONE);
            instanceList.addView(emptyMessage);
            return;
        }

        emptyMessage.setVisibility(View.GONE);

        for (int i = 0; i < instances.length(); i++) {

            JSONObject instance = instances.optJSONObject(i);

            if (instance == null) {
                continue;
            }

            String name = instance.optString("name", "").trim();

            if (name.isEmpty()) {
                continue;
            }

            String version = getInstanceVersion(instance);

            String type = instance.optString(
                    "type",
                    instance.optString("engine", "Vanilla")
            );

            boolean selected = name.equals(selectedName);

            if (selected) {
                selectedFound = true;
            }

            instanceList.addView(
                    createInstanceRow(
                            instance,
                            name,
                            version,
                            type,
                            selected
                    )
            );
        }

        if (instanceList.getChildCount() == 0) {
            emptyMessage.setVisibility(View.VISIBLE);
            instanceList.addView(emptyMessage);
        }

        if (selectedFound) {

            JSONObject selected = getInstanceConfig(selectedName);

            if (selected != null) {

                selectedSummary.setText(
                        "Selected: " + selectedName
                                + "  •  " + getInstanceVersion(selected)
                );

                selectedSummary.setVisibility(View.VISIBLE);
                instanceList.addView(selectedSummary);
            }

        } else {
            selectedSummary.setVisibility(View.GONE);
        }
    }

    // Java instances + Rust/Horizon instances
    private JSONArray readInstances() {

        JSONArray result = new JSONArray();

        // Existing Java instance list
        try {

            JSONArray javaInstances = new JSONArray(
                    prefs.getString(INSTANCES_KEY, "[]")
            );

            for (int i = 0; i < javaInstances.length(); i++) {

                JSONObject item = javaInstances.optJSONObject(i);

                if (item != null) {
                    result.put(item);
                }
            }

        } catch (Exception ignored) {
        }

        // Horizon and retained legacy native instance metadata folders.
        File[] nativeRoots = {
                new File(getFilesDir(), "horizon-instances"),
                new File(getFilesDir(), "rust-instances")
        };

        for (File root : nativeRoots) {
            File[] folders = root.listFiles();
            if (folders == null) continue;

            for (File folder : folders) {
                if (!folder.isDirectory()) continue;
                File config = new File(folder, "instance.json");
                if (!config.isFile()) continue;

                try {
                    JSONObject item = readJsonFile(config);
                    if (item == null) continue;
                    String id = item.optString("id", folder.getName());
                    if (containsInstanceId(result, id)) continue;

                    String engine = item.optString("engine", "Rust Craft");
                    item.put("type", item.optString("type", engine));
                    item.put("storageType", "native");
                    result.put(item);
                } catch (Exception ignored) {
                }
            }
        }

        return result;
    }

    private JSONObject readJsonFile(File file) {

        StringBuilder content = new StringBuilder();

        try (BufferedReader reader =
                     new BufferedReader(new FileReader(file))) {

            String line;

            while ((line = reader.readLine()) != null) {
                content.append(line);
            }

            return new JSONObject(content.toString());

        } catch (Exception e) {
            return null;
        }
    }

    private boolean containsInstanceId(
            JSONArray array,
            String id
    ) {

        if (id == null || id.isEmpty()) {
            return false;
        }

        for (int i = 0; i < array.length(); i++) {

            JSONObject item = array.optJSONObject(i);

            if (item != null &&
                    id.equals(item.optString("id", ""))) {
                return true;
            }
        }

        return false;
    }

    private JSONObject getInstanceConfig(String name) {

        JSONArray instances = readInstances();

        for (int i = 0; i < instances.length(); i++) {

            JSONObject item = instances.optJSONObject(i);

            if (item != null &&
                    name.equals(item.optString("name", ""))) {
                return item;
            }
        }

        return null;
    }

    private String getInstanceVersion(JSONObject instance) {

        String version = instance.optString("version", "");

        if (version.trim().isEmpty()) {
            version = instance.optString(
                    "instance_version",
                    ""
            );
        }

        if (version.trim().isEmpty()) {
            version = "Not selected";
        }

        return version;
    }

    private View createInstanceRow(
            JSONObject instance,
            String name,
            String version,
            String type,
            boolean selected
    ) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12), dp(8), dp(8), dp(8));

        GradientDrawable background = new GradientDrawable();
        background.setColor(selected ? SELECTED : PANEL);
        background.setCornerRadius(dp(12));
        background.setStroke(
                dp(1),
                selected ? BLUE : Color.rgb(32, 66, 85)
        );

        card.setBackground(background);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(78)
                );

        cardParams.setMargins(dp(12), dp(5), dp(12), dp(5));
        card.setLayoutParams(cardParams);

        String engine = instance.optString("engine", "Java");
        String normalizedType = type == null ? "vanilla"
                : type.toLowerCase(java.util.Locale.ROOT)
                        .replace('_', ' ').replace('-', ' ').trim();

        ImageView icon = new ImageView(this);
        int logoResource = R.drawable.sj_logo;

        if ("Horizon".equalsIgnoreCase(engine)) {
            logoResource = R.drawable.horizon_android_logo;
        } else if ("Rust Craft".equalsIgnoreCase(engine)) {
            logoResource = R.drawable.sj_logo;
        } else if (normalizedType.contains("neoforge")) {
            logoResource = R.drawable.loader_neoforge;
        } else if (normalizedType.contains("forge")) {
            logoResource = R.drawable.loader_forge;
        } else if (normalizedType.contains("quilt")) {
            logoResource = R.drawable.loader_quilt;
        } else if (normalizedType.contains("fabric")) {
            logoResource = R.drawable.loader_fabric;
        }

        icon.setImageResource(logoResource);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setContentDescription(type + " instance logo");

        card.addView(
                icon,
                new LinearLayout.LayoutParams(dp(42), dp(52))
        );

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setGravity(Gravity.CENTER_VERTICAL);
        details.setPadding(dp(10), 0, dp(6), 0);

        TextView nameText = new TextView(this);
        nameText.setText(name);
        nameText.setTextColor(WHITE);
        nameText.setTextSize(15);
        nameText.setTypeface(null, Typeface.BOLD);
        nameText.setMaxLines(1);
        nameText.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        TextView versionText = new TextView(this);
        versionText.setText(version + "  •  " + type);
        versionText.setTextColor(MUTED);
        versionText.setTextSize(12);
        versionText.setMaxLines(1);
        versionText.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        details.addView(nameText);
        details.addView(versionText);

        card.addView(
                details,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        1
                )
        );

        TextView edit = new TextView(this);
        edit.setText("✎");
        edit.setTextColor(BLUE);
        edit.setTextSize(22);
        edit.setGravity(Gravity.CENTER);
        edit.setContentDescription("Edit " + name);
        edit.setBackgroundResource(
                android.R.drawable.list_selector_background
        );

        card.addView(
                edit,
                new LinearLayout.LayoutParams(dp(42), dp(52))
        );

        TextView check = new TextView(this);
        check.setText(selected ? "✓" : "");
        check.setTextColor(GREEN);
        check.setTextSize(20);
        check.setGravity(Gravity.CENTER);

        card.addView(
                check,
                new LinearLayout.LayoutParams(dp(28), dp(52))
        );

        ZalithAnimationPort.enter(card, 0L);
        card.setOnClickListener(v -> {
            ZalithAnimationPort.tap(v);
            selectInstance(name, instance);
        });

        edit.setOnClickListener(v -> {

            String storageType = instance.optString(
                    "storageType",
                    "java"
            );

            if ("native".equals(storageType)) {
                if ("Horizon".equalsIgnoreCase(
                        instance.optString("engine", ""))) {
                    openHorizonInstanceSettings(instance);
                } else {
                    Toast.makeText(
                            this,
                            "Settings for this native instance are not available yet.",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            } else {
                openEditInstance(name, type);
            }
        });

        return card;
    }

    private void selectInstance(
            String name,
            JSONObject instance
    ) {

        String version = getInstanceVersion(instance);

        String type = instance.optString(
                "type",
                instance.optString("engine", "Vanilla")
        );

        String engine = instance.optString(
                "engine",
                "Java"
        );

        SharedPreferences.Editor editor = prefs.edit();

        editor.putString("selected_instance", name);
        editor.putString("instance_version", version);
        editor.putString("instance_type", type);
        editor.putString("selected_engine", engine);

        editor.putString(
                "selected_instance_id",
                instance.optString("id", "")
        );

        String selectedGameDirectory = instance.optString(
                "game_directory_path",
                instance.optString("gameDirectory", "")
        ).trim();

        if (selectedGameDirectory.isEmpty()
                && !"native".equalsIgnoreCase(
                        instance.optString("storageType", "java"))) {
            selectedGameDirectory =
                    new File(getFilesDir(), ".minecraft").getAbsolutePath();
        }

        editor.putString(
                "selected_game_directory",
                selectedGameDirectory
        );

        editor.putString(
                "instance_java",
                instance.optString("java_runtime", "Auto")
        );

        editor.putString(
                "instance_renderer",
                instance.optString("renderer", "Auto")
        );

        editor.putString(
                "instance_shared_data",
                instance.optString("shared_data", "Default")
        );

        editor.putString(
                "jvm_arguments",
                instance.optString("jvm_arguments", "")
        );

        editor.putString(
                "instance_control_layout",
                instance.optString("control_layout", "Default")
        );

        editor.apply();

        Toast.makeText(
                this,
                "Selected: " + name + " (" + version + ")",
                Toast.LENGTH_SHORT
        ).show();

        refreshInstances();
    }

    private void openHorizonInstanceSettings(JSONObject instance) {
        String id = instance.optString("id", "").trim();
        if (id.isEmpty()) {
            Toast.makeText(this, "Invalid Horizon instance ID.", Toast.LENGTH_SHORT).show();
            return;
        }

        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setText(instance.optString("name", ""));
        nameInput.setHint("Instance name");

        EditText versionInput = new EditText(this);
        versionInput.setSingleLine(true);
        versionInput.setText(getInstanceVersion(instance));
        versionInput.setHint("Minecraft version");
        versionInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontal = dp(24);
        content.setPadding(horizontal, dp(8), horizontal, 0);
        content.addView(nameInput);
        content.addView(versionInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Horizon Instance Settings")
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Delete", null)
                .setPositiveButton("Save", null)
                .create();

        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Delete Horizon instance?")
                        .setMessage("This permanently deletes this instance and its local worlds, saves, logs, and resource packs. This cannot be undone.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (confirm, which) ->
                                deleteHorizonInstance(instance))
                        .show();
            });

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String version = versionInput.getText().toString().trim();

            if (name.isEmpty() || name.length() > 48) {
                nameInput.setError("Enter a name (maximum 48 characters)");
                return;
            }
            if (!version.matches("[0-9]+\\.[0-9]+(?:\\.[0-9]+)?")) {
                versionInput.setError("Enter a version such as 26.3");
                return;
            }

            try {
                File directory = HorizonInstanceStorage.getInstanceDirectory(this, id);
                File metadataFile = new File(directory, "instance.json");
                if (!metadataFile.isFile()) {
                    throw new java.io.IOException("Instance metadata not found");
                }

                JSONObject updated = readJsonFile(metadataFile);
                if (updated == null || !id.equals(updated.optString("id", ""))) {
                    throw new java.io.IOException("Instance metadata is invalid");
                }

                updated.put("name", name);
                updated.put("minecraft_version", version);
                updated.put("minecraftVersion", version);
                updated.put("version", version);

                File temporary = new File(directory, "instance.json.tmp");
                byte[] bytes = updated.toString(2).getBytes(StandardCharsets.UTF_8);
                try (FileOutputStream output = new FileOutputStream(temporary)) {
                    output.write(bytes);
                    output.flush();
                    output.getFD().sync();
                }
                if (!temporary.renameTo(metadataFile)) {
                    if (metadataFile.delete() && temporary.renameTo(metadataFile)) {
                        // Metadata replacement completed.
                    } else {
                        throw new java.io.IOException("Could not save instance metadata");
                    }
                }

                Toast.makeText(this, "Horizon instance updated.", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                refreshInstances();
            } catch (Exception error) {
                Toast.makeText(this, "Save failed: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
            });
        });

        dialog.show();
    }

    private void deleteHorizonInstance(JSONObject instance) {
        String id = instance.optString("id", "").trim();
        String name = instance.optString("name", "");
        if (id.isEmpty()) {
            Toast.makeText(this, "Invalid Horizon instance ID.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (id.equals(prefs.getString("selected_instance_id", ""))) {
            Toast.makeText(this,
                    "Select another instance before deleting this one.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        try {
            File root = new File(getFilesDir(), "horizon-instances").getCanonicalFile();
            File target = HorizonInstanceStorage.getInstanceDirectory(this, id).getCanonicalFile();
            String rootPath = root.getPath() + File.separator;
            if (!target.getPath().startsWith(rootPath)
                    || !target.getName().equals(id)
                    || !target.isDirectory()) {
                throw new java.io.IOException("Instance folder validation failed");
            }

            if (!deleteTreeSafely(target, root)) {
                throw new java.io.IOException("Could not completely delete instance data");
            }

            SharedPreferences.Editor editor = prefs.edit();
            if (id.equals(prefs.getString("selected_instance_id", ""))
                    || name.equals(prefs.getString("selected_instance", ""))) {
                editor.remove("selected_instance");
                editor.remove("selected_instance_id");
                editor.remove("instance_version");
                editor.remove("instance_type");
                editor.remove("selected_engine");
                editor.remove("selected_game_directory");
                editor.remove("instance_java");
                editor.remove("instance_renderer");
                editor.remove("instance_shared_data");
                editor.remove("jvm_arguments");
                editor.remove("instance_control_layout");
            }
            editor.apply();

            Toast.makeText(this, "Horizon instance deleted.", Toast.LENGTH_SHORT).show();
            refreshInstances();
        } catch (Exception error) {
            Toast.makeText(this, "Delete failed: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private boolean deleteTreeSafely(File target, File allowedRoot) throws java.io.IOException {
        File canonical = target.getCanonicalFile();
        File root = allowedRoot.getCanonicalFile();
        String rootPath = root.getPath() + File.separator;
        if (!canonical.getPath().startsWith(rootPath)) {
            throw new java.io.IOException("Refusing to delete outside Horizon instances");
        }

        if (canonical.isDirectory()) {
            File[] children = canonical.listFiles();
            if (children == null) {
                throw new java.io.IOException("Cannot read instance directory");
            }
            for (File child : children) {
                if (!deleteTreeSafely(child, root)) return false;
            }
        }
        return canonical.delete();
    }

    private void openEditInstance(String name, String type) {

        Intent intent = new Intent(
                this,
                InstanceSettingsActivity.class
        );

        intent.putExtra("edit_instance_name", name);
        intent.putExtra("instance_type", type);

        startActivity(intent);
    }

    private int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }
}

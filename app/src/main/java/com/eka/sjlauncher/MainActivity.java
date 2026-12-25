package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.app.ProgressDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;

public class MainActivity extends Activity {

    private TextView txtVersion;
    private ImageView txtInstanceIcon;
    private Button btnAccount, btnSettings, btnInstance;
    private Button btnEditInstance, btnPlay;
    private Button btnCustomControls, btnExecuteJar;
    private Button btnShareLog, btnGameDirectory;

    private PopupWindow instancePopup;
    private SharedPreferences prefs;

    private static final String PREFS_NAME = "SJLauncher";
    private static final String INSTANCES_KEY = "instances_json";

    private static final int BG = Color.rgb(7, 26, 43);
    private static final int PANEL = Color.rgb(11, 33, 52);
    private static final int SELECTED = Color.rgb(11, 58, 91);
    private static final int BLUE = Color.rgb(0, 183, 255);
    private static final int LIGHT_BLUE = Color.rgb(120, 210, 255);
    private static final int WHITE = Color.WHITE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean storageCreated = LauncherStorage.createAppStorage(this);

        if (!storageCreated) {
            Toast.makeText(
                    this,
                    "Failed to create SJ Launcher storage",
                    Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        File storage = LauncherStorage.getAppStorage(this);

        android.util.Log.d(
                "SJLauncher",
                "App Storage: " + storage.getAbsolutePath()
        );

        String[] folders = {
                "components",
                "runtimes",
                "runtimes/jre-8",
                "runtimes/jre-17",
                "runtimes/jre-21",
                "runtimes/jre-25"
        };

        for (String name : folders) {
            File folder = new File(storage, name);

            android.util.Log.d(
                    "SJLauncher",
                    name + " : " +
                            (folder.isDirectory() ? "CREATED" : "MISSING")
            );
        }

        SharedPreferences startupPrefs =
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        boolean componentsComplete =
                startupPrefs.getBoolean(
                        "components_installation_complete",
                        false
                );

        if (!componentsComplete) {
            startActivity(new Intent(
                    this,
                    InstallComponentsActivity.class
            ));

            finish();
            return;
        }

        setContentView(R.layout.activity_main);
prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        ensureDefaultInstance();

        txtVersion = findViewById(R.id.txtVersion);
        txtInstanceIcon = findViewById(R.id.txtInstanceIcon);
        btnAccount = findViewById(R.id.btnAccount);
        btnSettings = findViewById(R.id.btnSettings);
        btnInstance = findViewById(R.id.btnInstance);
        btnEditInstance = findViewById(R.id.btnEditInstance);
        btnPlay = findViewById(R.id.btnPlay);
        btnCustomControls = findViewById(R.id.btnCustomControls);
        btnExecuteJar = findViewById(R.id.btnExecuteJar);
        btnShareLog = findViewById(R.id.btnShareLog);
        btnGameDirectory = findViewById(R.id.btnGameDirectory);


        loadInstance();
        loadAccountButton();
        applyMainTranslations();

        btnAccount.setOnClickListener(v ->
                startActivity(new Intent(
                        this, AddAccountActivity.class)));

        btnSettings.setOnClickListener(v ->
                startActivity(new Intent(
                        this, SettingsActivity.class)));

        btnInstance.setOnClickListener(v -> showInstanceSelector());

        btnEditInstance.setOnClickListener(v -> openEditInstance());

        btnPlay.setOnClickListener(v -> {
            ZalithAnimationPort.tap(v);
            playSelectedInstance();
        });

        // Staggered launcher entrance, using the same gentle bottom-up
        // transition family as Zalith 2 while keeping SJ's native game path
        // and GLFW surface completely separate.
        ZalithAnimationPort.enter(findViewById(R.id.topBar), 0L);
        ZalithAnimationPort.enter(findViewById(R.id.txtLauncherTitle), 55L);
        ZalithAnimationPort.enter(btnCustomControls, 95L);
        ZalithAnimationPort.enter(btnExecuteJar, 135L);
        ZalithAnimationPort.enter(btnShareLog, 175L);
        ZalithAnimationPort.enter(btnGameDirectory, 215L);
        ZalithAnimationPort.enter(findViewById(R.id.bottomPanel), 115L);

        btnCustomControls.setOnClickListener(v ->
                startActivity(new Intent(
                        this, ControlLayoutActivity.class)));

        btnExecuteJar.setOnClickListener(v ->
                startActivity(new Intent(
                        this, ExecuteJarActivity.class)));

        btnShareLog.setOnClickListener(v -> shareLogFile());

        btnGameDirectory.setOnClickListener(v -> openGameDirectory());
    }
    
	@Override
protected void onResume() {
    super.onResume();

    if (prefs != null) {
        loadInstance();
        loadAccountButton();
        applyMainTranslations();
    }
}
    
	private void applyMainTranslations() {
    setLabel(
            findViewById(R.id.txtLauncherTitle),
            getString(R.string.launcher_title)
    );

    setLabel(btnCustomControls,
            getString(R.string.custom_controls));

    setLabel(btnExecuteJar,
            getString(R.string.execute_jar));

    setLabel(btnShareLog,
            getString(R.string.share_log_file));

    setLabel(btnGameDirectory,
            getString(R.string.open_game_directory));

    setLabel(btnPlay,
            getString(R.string.play));

    String selectedInstance = prefs.getString(
            "selected_instance", "Latest release");

    if ("Latest release".equalsIgnoreCase(selectedInstance)) {
        setLabel(btnInstance,
                getString(R.string.latest_release));
    }
}

    private void setLabel(android.widget.TextView view, String value) {
        if (view != null) {
            view.setText(value);
        }
    }

    private void ensureDefaultInstance() {
        if (prefs == null
                || prefs.getBoolean("default_instance_12111_created", false)) {
            return;
        }

        try {
            JSONArray instances = getInstancesArray();

            // Only seed a clean installation. Never replace or reorder
            // instances that the user has already created.
            if (instances.length() == 0) {
                String name = "Minecraft 1.21.11";
                JSONObject instance = new JSONObject();
                String stableId = java.util.UUID.randomUUID().toString();
                String gameDirectory = new File(
                        getFilesDir(), ".minecraft").getCanonicalPath();

                instance.put("id", stableId);
                instance.put("schema_version", 2);
                instance.put("game_directory_path", gameDirectory);
                instance.put("name", name);
                instance.put("version", "1.21.11");
                instance.put("instance_version", "1.21.11");
                instance.put("type", "Vanilla");
                instance.put("java_runtime", "Auto");
                instance.put("renderer", "opengles2");
                instance.put("jvm_arguments", "");
                instance.put("shared_data", "Default");

                instances.put(instance);

                prefs.edit()
                        .putString("instance_" + name, instance.toString())
                        .putString(INSTANCES_KEY, instances.toString())
                        .putString("selected_instance", name)
                        .putString("selected_instance_id", stableId)
                        .putString("selected_game_directory", gameDirectory)
                        .putString("game_directory_path", gameDirectory)
                        .putString("selected_engine", "Java")
                        .putString("instance_version", "1.21.11")
                        .putString("instance_type", "Vanilla")
                        .putString("instance_java", "Auto")
                        .putString("instance_renderer", "opengles2")
                        .putBoolean("default_instance_12111_created", true)
                        .apply();
            } else {
                prefs.edit()
                        .putBoolean("default_instance_12111_created", true)
                        .apply();
            }
        } catch (Exception e) {
            android.util.Log.e(
                    "SJLauncher",
                    "Could not create default Minecraft 1.21.11 instance",
                    e
            );
        }
    }

    private void loadAccountButton() {
        AccountDisplayHelper.bind(btnAccount, this);
    }

    
	private void loadInstance() {
    String name = prefs.getString(
            "selected_instance", "Latest release");

    String version = prefs.getString(
            "instance_version", "Not Selected");

    if (name == null || name.trim().isEmpty()) {
        name = "Latest release";
    }

    if (btnInstance != null) {
        if ("Latest release".equalsIgnoreCase(name)) {
            setLabel(
                    btnInstance,
                    getString(R.string.latest_release)
            );
        } else {
            btnInstance.setText(name);
        }
    }

    if (txtVersion != null) {
        if ("Not Selected".equalsIgnoreCase(version)) {
            setLabel(
                    txtVersion,
                    getString(R.string.not_selected)
            );
        } else {
            txtVersion.setText(version);
        }
    }

    updateSelectedInstanceLogo(name);
}

    private void updateSelectedInstanceLogo(String instanceName) {
        if (txtInstanceIcon == null) return;

        String type = prefs.getString("instance_type", "Vanilla");
        String selectedEngine = prefs.getString("selected_engine", "Java");
        if (instanceName == null
                || "Latest release".equalsIgnoreCase(instanceName)) {
            type = "Vanilla";
            selectedEngine = "Java";
        }

        String normalized = type == null
                ? "vanilla"
                : type.toLowerCase(java.util.Locale.ROOT)
                        .replace(" ", "")
                        .replace("-", "")
                        .replace("_", "");

        int logo = R.drawable.sj_logo;

        if ("Horizon".equalsIgnoreCase(selectedEngine)
                || normalized.contains("horizon")) {
            logo = R.drawable.horizon_android_logo;
        } else if (normalized.contains("neoforge")) {
            logo = R.drawable.loader_neoforge;
        } else if (normalized.contains("forge")) {
            logo = R.drawable.loader_forge;
        } else if (normalized.contains("quilt")) {
            logo = R.drawable.loader_quilt;
        } else if (normalized.contains("fabric")) {
            // Legacy Fabric uses the Fabric project mark.
            logo = R.drawable.loader_fabric;
        }

        txtInstanceIcon.setImageResource(logo);
        txtInstanceIcon.setVisibility(View.VISIBLE);
    }

    private void openEditInstance() {
        String selected = prefs.getString(
                "selected_instance", "");

        String engine = prefs.getString(
                "selected_engine", "Java");

        if (selected.trim().isEmpty()
                || "Latest release".equalsIgnoreCase(selected)) {
            toast("Please select an instance first");
            return;
        }

        if ("Horizon".equalsIgnoreCase(engine)) {
            toast("Horizon instance settings are not available yet");
            return;
        }

        Intent intent = new Intent(
                this, InstanceSettingsActivity.class);

        intent.putExtra("edit_instance_name", selected);
        intent.putExtra(
                "instance_type",
                prefs.getString("instance_type", "Vanilla"));

        startActivity(intent);
    }

    private void playSelectedInstance() {
        String instanceName = prefs.getString(
                "selected_instance", "");

        if (instanceName.trim().isEmpty()
                || "Latest release".equalsIgnoreCase(instanceName)) {
            toast("Please select or create an instance first");
            return;
        }

        String selectedId = prefs.getString(
                "selected_instance_id", "");

        String selectedEngine = prefs.getString(
                "selected_engine", "Java");

        JSONObject nativeInstance = findNativeInstance(
                selectedId,
                instanceName,
                selectedEngine
        );

        if ("Horizon".equalsIgnoreCase(selectedEngine)) {
            if (nativeInstance == null) {
                toast("Horizon instance metadata not found");
                return;
            }

            launchHorizonInstance(nativeInstance);
            return;
        }

        if (nativeInstance != null) {
            String nativeEngine = nativeInstance.optString(
                    "engine", "");

            if ("Horizon".equalsIgnoreCase(nativeEngine)) {
                launchHorizonInstance(nativeInstance);
            } else {
                toast("This native engine is not connected yet");
            }

            return;
        }

        String accountType = normalizeAccountType(prefs.getString(
                "selected_account_type", ""));

        String username = prefs.getString(
                "offline_username", "");

        if (!isJavaAccountTypeSupported(accountType)
                || ("offline".equals(accountType)
                && username.trim().isEmpty())) {

            toast("Please add and select a supported account first");

            startActivity(new Intent(
                    this, AddAccountActivity.class));
            return;
        }

        JSONObject config = getInstanceConfiguration(instanceName);

        if (config == null) {
            toast("Instance configuration not found. Edit and save the instance first.");
            return;
        }

        String type = config.optString(
                "type",
                prefs.getString("instance_type", "Vanilla"));

        String baseVersion = config.optString(
                "instance_version", "");

        if (baseVersion.trim().isEmpty()) {
            baseVersion = config.optString("version", "");
        }

        if (baseVersion.trim().isEmpty()
                || "Not Selected".equalsIgnoreCase(baseVersion.trim())) {
            toast("Minecraft version is missing. Edit the instance and select a version.");
            return;
        }

        String javaRuntime = config.optString(
                "java_runtime",
                prefs.getString("instance_java", "Auto"));

        javaRuntime = normalizeJavaRuntime(javaRuntime);

        String renderer = config.optString(
                "renderer",
                prefs.getString("instance_renderer", "Auto"));

        String jvmArguments = config.optString(
                "jvm_arguments",
                prefs.getString("jvm_arguments", ""));

        String instanceId = config.optString("id", "").trim();
        String gameDirectoryPath =
                config.optString("game_directory_path", "").trim();
        if (gameDirectoryPath.isEmpty()) {
            gameDirectoryPath =
                    new File(getFilesDir(), ".minecraft").getAbsolutePath();
        }

        SharedPreferences.Editor selectedEditor = prefs.edit()
                .putString("selected_instance", instanceName)
                .putString("instance_version", baseVersion)
                .putString("instance_type", type)
                .putString("instance_java", javaRuntime)
                .putString("instance_renderer", renderer)
                .putString("jvm_arguments", jvmArguments)
                .putString("selected_engine", "Java")
                .putString("selected_game_directory", gameDirectoryPath)
                .putString("game_directory_path", gameDirectoryPath);
        if (instanceId.isEmpty()) {
            selectedEditor.remove("selected_instance_id");
        } else {
            selectedEditor.putString("selected_instance_id", instanceId);
        }
        selectedEditor.apply();

        loadInstance();

        Intent intent = new Intent(this, LaunchActivity.class);
        intent.putExtra("auto_launch", true);
        intent.putExtra("instance_name", instanceName);
        intent.putExtra("minecraft_version", baseVersion);
        intent.putExtra("instance_type", type);

        startActivity(intent);
    }

    private void launchHorizonInstance(JSONObject instance) {

    String deviceProblem = HorizonEngineSupport.deviceProblem(this);
    if (deviceProblem != null) {
        toast(deviceProblem);
        return;
    }

    if (!HorizonEngineSupport.isNativeLibraryAvailable(this)) {
        toast("Horizon native engine is missing from this APK.");
        return;
    }

    String minecraftVersion = instance.optString(
            "minecraftVersion",
            instance.optString("version", "26.3")
    );
    String loader = instance.optString("loader", "Vanilla");
    if (!HorizonEngineSupport.supportsInstance(
            minecraftVersion,
            loader
    )) {
        toast("Horizon supports Minecraft 26.3 Vanilla only.");
        return;
    }

    String accountType = normalizeAccountType(
            prefs.getString("selected_account_type", "")
    );

    String offlineUsername = prefs.getString(
            "offline_username", ""
    );

    boolean offline = "offline".equals(accountType);

    if (!offline
            && !"microsoft".equals(accountType)
            && !"elyby".equals(accountType)) {
        toast("Please select a supported account.");
        return;
    }

    if (offline && offlineUsername.trim().isEmpty()) {
        toast("Offline username is missing.");
        return;
    }

    String engineHomePath = instance.optString(
            "engineHome", ""
    );

    String gameDirectoryPath = instance.optString(
            "gameDirectory", ""
    );

    if (engineHomePath.trim().isEmpty()
            || gameDirectoryPath.trim().isEmpty()) {
        toast("Horizon instance paths are missing.");
        return;
    }

    File engineHome = new File(engineHomePath);
    File gameDirectory = new File(gameDirectoryPath);

    if (!engineHome.isDirectory()) {
        toast("Horizon engine directory not found.");
        return;
    }

    if (!gameDirectory.exists() && !gameDirectory.mkdirs()) {
        toast("Cannot create Horizon game directory.");
        return;
    }

    if (!gameDirectory.isDirectory()) {
        toast("Invalid Horizon game directory.");
        return;
    }

    try {

        File sessionFile = null;

        if (!offline) {

            sessionFile =
                    HorizonSessionManager.createSessionFile(this);

            if (sessionFile == null
                    || !sessionFile.isFile()
                    || sessionFile.length() == 0) {
                toast("Account session is unavailable.");
                return;
            }
        }

        final File finalSessionFile = sessionFile;

        final String playerName =
                offline ? offlineUsername.trim() : "";

        final String renderer = prefs.getString(
                "instance_renderer", "Auto"
        );

        // Match Hyper Launcher: engine resources belong in the versioned Horizon home.
        final String installerHome = new File(
                engineHome,
                ".local/horizon-client/26.3"
        ).getAbsolutePath();

        final String installerCache =
                getCacheDir().getAbsolutePath();

        btnPlay.setEnabled(false);

        final HorizonInstallerDialog dialog =
                new HorizonInstallerDialog(this);

        dialog.show(
                "Checking Horizon Engine...",
                true,
                0f
        );

        new Thread(() -> {

            String error = null;

            try {

                boolean ready =
                        dev.horizon.android.HorizonInstaller.isReady(
                                installerHome
                        );

                if (!ready) {

                    File installerDirectory = new File(installerHome);
                    if (!installerDirectory.isDirectory()
                            && !installerDirectory.mkdirs()) {
                        throw new java.io.IOException(
                                "Cannot create Horizon installer directory: "
                                        + installerHome
                        );
                    }

                    copyHorizonEngineData(installerDirectory, (copied, total) -> {
                        boolean indeterminate = total <= 0;
                        float progress = total > 0
                                ? (float) copied / (float) total
                                : 0f;
                        runOnUiThread(() -> dialog.update(
                                "Copying Horizon engine data...",
                                indeterminate,
                                progress
                        ));
                    });

                    runOnUiThread(() ->
                            dialog.update(
                                    "Preparing Horizon Engine...",
                                    true,
                                    0f
                            )
                    );

                    error =
                            dev.horizon.android.HorizonInstaller.install(
                                    installerHome,
                                    installerCache,
                                    (stageIndex, label, done, total) -> {

                                        String status = label != null
                                                ? label
                                                : "Preparing Horizon Engine...";

                                        boolean indeterminate =
                                                total <= 0;

                                        float progress = total > 0
                                                ? (float) done / (float) total
                                                : 0f;

                                        runOnUiThread(() ->
                                                dialog.update(
                                                        status,
                                                        indeterminate,
                                                        progress
                                                )
                                        );
                                    }
                            );
                   
				   android.util.Log.e("SJHorizon",
        "Native install error: " + error);

boolean readyAfterInstall =
        dev.horizon.android.HorizonInstaller.isReady(installerHome);

android.util.Log.e("SJHorizon",
        "Ready after install: " + readyAfterInstall);

android.util.Log.e("SJHorizon",
        "Installer home: " + installerHome);

android.util.Log.e("SJHorizon",
        "Installer cache: " + installerCache);
                    
                    if (error == null || error.trim().isEmpty()) {

                        boolean installed =
                                dev.horizon.android.HorizonInstaller.isReady(
                                        installerHome
                                );

                        if (!installed) {
                            error = "Horizon installation did not complete.";
                        }
                    }
                }

            } catch (Throwable e) {

                error = e.getMessage();

                if (error == null || error.trim().isEmpty()) {
                    error = e.getClass().getSimpleName();
                }

                android.util.Log.e(
                        "SJHorizon",
                        "Native Horizon preparation failed",
                        e
                );
            }

            final String finalError = error;

            runOnUiThread(() -> {

                dialog.dismiss();
                btnPlay.setEnabled(true);

                if (finalError != null
                        && !finalError.trim().isEmpty()) {

                    android.util.Log.e(
                            "SJHorizon",
                            "Preparation failed: " + finalError
                    );

                    new android.app.AlertDialog.Builder(
                            MainActivity.this
                    )
                            .setTitle("Horizon Preparation Failed")
                            .setMessage(finalError)
                            .setPositiveButton("OK", null)
                            .show();

                    return;
                }

                startHorizonGame(
                        engineHome,
                        gameDirectory,
                        finalSessionFile,
                        playerName,
                        renderer
                );
            });

        }).start();

    } catch (Exception e) {

        btnPlay.setEnabled(true);

        android.util.Log.e(
                "SJHorizon",
                "Horizon launch failed",
                e
        );

        toast("Horizon launch failed: "
                + (e.getMessage() == null
                ? "Unknown error"
                : e.getMessage()));
    }
}
	
    private interface HorizonCopyProgress {
        void onProgress(long copiedBytes, long totalBytes);
    }

    private void copyHorizonEngineData(
            File installerDirectory,
            HorizonCopyProgress progress
    ) throws java.io.IOException {

        if (installerDirectory == null) {
            throw new java.io.IOException(
                    "Horizon installer directory is unavailable."
            );
        }

        File archive = new File(installerDirectory, "engine-data.zip");

        File partial = new File(
                installerDirectory,
                "engine-data.zip.host-partial"
        );

        try (
                java.io.InputStream input =
                        getAssets().open("engine-data.zip");
                java.io.FileOutputStream output =
                        new java.io.FileOutputStream(partial)
        ) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            long copiedBytes = 0L;
            long totalBytes = input.available();

            if (progress != null) {
                progress.onProgress(copiedBytes, totalBytes);
            }

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                copiedBytes += count;
                if (progress != null) {
                    progress.onProgress(copiedBytes, totalBytes);
                }
            }

            output.flush();
            output.getFD().sync();

        } catch (java.io.IOException error) {
            //noinspection ResultOfMethodCallIgnored
            partial.delete();
            throw new java.io.IOException(
                    "Could not copy Horizon engine-data.zip.",
                    error
            );
        }

        if (archive.exists() && !archive.delete()) {
            //noinspection ResultOfMethodCallIgnored
            partial.delete();
            throw new java.io.IOException(
                    "Could not replace the existing Horizon data archive."
            );
        }

        if (!partial.renameTo(archive)) {
            //noinspection ResultOfMethodCallIgnored
            partial.delete();
            throw new java.io.IOException(
                    "Could not finalize Horizon engine-data.zip."
            );
        }

        android.util.Log.i(
                "SJHorizon",
                "Horizon engine data copied to "
                        + archive.getAbsolutePath()
        );
    }

private void startHorizonGame(
        File engineHome,
        File gameDirectory,
        File sessionFile,
        String playerName,
        String renderer
) {

    try {

        Intent intent = new Intent(
                MainActivity.this,
                HorizonGameActivity.class
        );

        intent.putExtra(
                HorizonGameActivity.EXTRA_ENGINE_HOME,
                engineHome.getAbsolutePath()
        );

        intent.putExtra(
                HorizonGameActivity.EXTRA_GAME_DIR,
                gameDirectory.getAbsolutePath()
        );

        intent.putExtra(
                HorizonGameActivity.EXTRA_PLAYER_NAME,
                playerName
        );

        intent.putExtra(
                HorizonGameActivity.EXTRA_RENDERER,
                renderer
        );

        if (sessionFile != null) {
            intent.putExtra(
                    HorizonGameActivity.EXTRA_SESSION_FILE,
                    sessionFile.getAbsolutePath()
            );
        }

        startActivity(intent);

    } catch (Exception e) {

        android.util.Log.e(
                "SJHorizon",
                "Could not start Horizon",
                e
        );

        toast("Horizon launch failed: " + e.getMessage());
    }
}


    private String normalizeAccountType(String accountType) {

        if (accountType == null) {
            return "";
        }

        String value = accountType.trim().toLowerCase(
                java.util.Locale.US
        );

        value = value.replace(" ", "")
                .replace("_", "")
                .replace("-", "");

        if ("ely.by".equals(value)
                || "elyby".equals(value)
                || "ely".equals(value)) {
            return "elyby";
        }

        if ("msa".equals(value)
                || "microsoftaccount".equals(value)) {
            return "microsoft";
        }

        return value;
    }

    private boolean isJavaAccountTypeSupported(String accountType) {
        return "offline".equals(accountType)
                || "microsoft".equals(accountType)
                || "elyby".equals(accountType);
    }

    private String normalizeJavaRuntime(String runtime) {
        if (runtime == null || runtime.trim().isEmpty()
                || "Default".equalsIgnoreCase(runtime.trim())) {
            return "Auto";
        }

        return runtime.trim();
    }

    private JSONObject getInstanceConfiguration(String name) {
        try {
            String saved = prefs.getString("instance_" + name, null);

            if (saved != null && !saved.trim().isEmpty()) {
                return new JSONObject(saved);
            }

            JSONArray instances = getInstancesArray();

            for (int i = 0; i < instances.length(); i++) {
                JSONObject item = instances.optJSONObject(i);

                if (item != null
                        && name.equals(item.optString("name", ""))) {
                    return item;
                }
            }
        } catch (Exception e) {
            android.util.Log.e(
                    "SJLauncher",
                    "Could not read instance configuration",
                    e);
        }

        return null;
    }

    private JSONArray getInstancesArray() {
        try {
            return new JSONArray(
                    prefs.getString(INSTANCES_KEY, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private JSONObject findNativeInstance(
            String instanceId,
            String instanceName,
            String selectedEngine) {
        try {
            File root = new File(
                    getFilesDir(),
                    "rust-instances"
            );

            if (!root.isDirectory()) {
                return null;
            }

            File[] directories = root.listFiles();

            if (directories == null) {
                return null;
            }

            boolean allowNameFallback =
                    "Horizon".equalsIgnoreCase(selectedEngine)
                            && (instanceId == null || instanceId.trim().isEmpty());

            for (File directory : directories) {
                if (!directory.isDirectory()) {
                    continue;
                }

                File metadataFile = new File(
                        directory,
                        "instance.json"
                );

                if (!metadataFile.isFile()) {
                    continue;
                }

                try {
                    JSONObject item = new JSONObject(
                            readTextFile(metadataFile));

                    String id = item.optString("id", "");
                    String name = item.optString("name", "");

                    boolean idMatches =
                            instanceId != null
                                    && !instanceId.trim().isEmpty()
                                    && instanceId.equals(id);

                    boolean nameMatches =
                            allowNameFallback
                                    && instanceName != null
                                    && !instanceName.trim().isEmpty()
                                    && instanceName.equals(name)
                                    && "Horizon".equalsIgnoreCase(
                                    item.optString("engine", ""));

                    if (idMatches || nameMatches) {
                        return item;
                    }

                } catch (Exception e) {
                    android.util.Log.e(
                            "SJLauncher",
                            "Invalid native instance metadata",
                            e
                    );
                }
            }

        } catch (Exception e) {
            android.util.Log.e(
                    "SJLauncher",
                    "Could not scan native instances",
                    e
            );
        }

        return null;
    }

    private JSONArray getNativeInstances() {
        JSONArray result = new JSONArray();

        File root = new File(
                getFilesDir(),
                "rust-instances"
        );

        File[] directories = root.listFiles();

        if (directories == null) {
            return result;
        }

        for (File directory : directories) {
            if (!directory.isDirectory()) {
                continue;
            }

            File metadataFile = new File(
                    directory,
                    "instance.json"
            );

            if (!metadataFile.isFile()) {
                continue;
            }

            try {
                JSONObject item = new JSONObject(
                        readTextFile(metadataFile)
                );

                item.put("storageType", "native");

                result.put(item);

            } catch (Exception e) {
                android.util.Log.e(
                        "SJLauncher",
                        "Could not load native instance",
                        e
                );
            }
        }

        return result;
    }

    private String readTextFile(File file) throws Exception {
        FileInputStream input = new FileInputStream(file);

        try {
            ByteArrayOutputStream output =
                    new ByteArrayOutputStream();

            byte[] buffer = new byte[4096];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }

            return output.toString("UTF-8");

        } finally {
            input.close();
        }
    }

    private void showInstanceSelector() {
        JSONArray instances = getInstancesArray();
        JSONArray nativeInstances = getNativeInstances();
        ArrayList<JSONObject> items = new ArrayList<>();

        for (int i = 0; i < instances.length(); i++) {
            JSONObject item = instances.optJSONObject(i);
            if (item != null) items.add(item);
        }
        for (int i = 0; i < nativeInstances.length(); i++) {
            JSONObject item = nativeInstances.optJSONObject(i);
            if (item != null) items.add(item);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(14), 0, dp(14));
        root.setBackground(popupBackground());

        ListView list = new ListView(this);
        list.setBackgroundColor(Color.TRANSPARENT);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setVerticalScrollBarEnabled(true);
        list.setScrollbarFadingEnabled(false);
        list.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        list.setSelector(android.R.drawable.list_selector_background);
        list.setClipToPadding(false);

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            setLabel(empty, getString(R.string.no_instances));
            empty.setTextColor(Color.LTGRAY);
            empty.setGravity(Gravity.CENTER_VERTICAL);
            empty.setPadding(dp(17), 0, dp(17), 0);
            list.addHeaderView(empty, null, false);
        }

        TextView create = new TextView(this);
        create.setText("+  " + getString(R.string.create_new_instance));
        create.setTextColor(LIGHT_BLUE);
        create.setTextSize(15);
        create.setGravity(Gravity.CENTER_VERTICAL);
        create.setPadding(dp(17), 0, dp(17), 0);
        create.setMinHeight(dp(52));
        list.addFooterView(create, null, false);

        list.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return items.size();
            }

            @Override
            public JSONObject getItem(int position) {
                return items.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return createInstanceItem(getItem(position));
            }
        });

        create.setOnClickListener(v -> {
            if (instancePopup != null) instancePopup.dismiss();
            startActivity(new Intent(this, CreateInstanceActivity.class));
        });

        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(184)));

        instancePopup = new PopupWindow(
                root,
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true);
        instancePopup.setBackgroundDrawable(popupBackground());
        instancePopup.setOutsideTouchable(true);
        instancePopup.setFocusable(true);
        instancePopup.setElevation(dp(12));
        instancePopup.showAtLocation(
                findViewById(android.R.id.content),
                Gravity.BOTTOM,
                0,
                dp(190));
    }

    private View createInstanceItem(JSONObject instance) {
        String name = instance.optString(
                "name", "Unnamed Instance");

        String version = instance.optString(
                "instance_version",
                instance.optString("version", "Not Selected"));

        boolean nativeInstance = "native".equalsIgnoreCase(
                instance.optString("storageType", ""));

        String engine = instance.optString(
                "engine", "Java");

        String type = nativeInstance
                ? engine
                : instance.optString("type", "Vanilla");

        String selectedName = prefs.getString(
                "selected_instance", "");

        String selectedId = prefs.getString(
                "selected_instance_id", "");

        boolean selected;

        if (nativeInstance) {
            String itemId = instance.optString("id", "");

            selected = !itemId.trim().isEmpty()
                    && !selectedId.trim().isEmpty()
                    && itemId.equals(selectedId);

        } else {
            selected = name.equals(selectedName)
                    && !"Horizon".equalsIgnoreCase(
                    prefs.getString("selected_engine", ""));
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(17), 0, dp(12), 0);
        row.setMinimumHeight(dp(52));
        GradientDrawable rowBackground = new GradientDrawable();
        rowBackground.setColor(selected ? SELECTED : Color.TRANSPARENT);
        rowBackground.setCornerRadius(dp(8));
        row.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.argb(58, 0, 183, 255)),
                rowBackground,
                null
        ));

        ImageView icon = new ImageView(this);
        int logoResource = R.drawable.sj_logo;
        String normalizedType = type.toLowerCase(java.util.Locale.ROOT)
                .replace('_', ' ').replace('-', ' ').trim();

        if (nativeInstance || "Horizon".equalsIgnoreCase(engine)) {
            logoResource = R.drawable.horizon_android_logo;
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

        row.addView(icon, new LinearLayout.LayoutParams(
                dp(36), dp(36)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);

        TextView nameText = new TextView(this);
        nameText.setText(name);
        nameText.setTextColor(WHITE);
        nameText.setTextSize(15);

        TextView detail = new TextView(this);
        detail.setText(version + "  •  " + type);
        detail.setTextColor(Color.rgb(160, 185, 200));
        detail.setTextSize(12);

        texts.addView(nameText);
        texts.addView(detail);

        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, dp(52), 1);
        textParams.leftMargin = dp(19);
        row.addView(texts, textParams);

        TextView check = new TextView(this);
        check.setText(selected ? "✓" : "");
        check.setTextColor(BLUE);
        check.setTextSize(23);
        check.setGravity(Gravity.CENTER);

        row.addView(check, new LinearLayout.LayoutParams(
                dp(28), dp(52)));

        row.setOnClickListener(v -> {
            if (nativeInstance) {
                selectNativeInstance(instance);
            } else {
                selectInstance(name, version, type);
            }

            if (instancePopup != null) {
                instancePopup.dismiss();
            }

            loadInstance();
        });

        return row;
    }

    private void selectNativeInstance(JSONObject instance) {
        String name = instance.optString("name", "");
        String id = instance.optString("id", "");
        String version = instance.optString(
                "version", "Horizon 26.3");

        String engine = instance.optString(
                "engine", "Horizon");

        String gameDirectory = instance.optString(
                "gameDirectory", "");

        prefs.edit()
                .putString("selected_instance", name)
                .putString("instance_version", version)
                .putString("instance_type", "Vanilla")
                .putString("selected_engine", engine)
                .putString("selected_instance_id", id)
                .putString("selected_game_directory", gameDirectory)
                .putString("instance_renderer", "Auto")
                .apply();
    }

    private void selectInstance(
            String name,
            String version,
            String type) {

        SharedPreferences.Editor editor = prefs.edit();

        editor.putString("selected_instance", name);
        editor.putString("instance_version", version);
        editor.putString("instance_type", type);

        editor.putString("selected_engine", "Java");
        editor.remove("selected_instance_id");
        editor.putString(
                "selected_game_directory",
                new File(getFilesDir(), ".minecraft").getAbsolutePath());

        try {
            JSONObject config = getInstanceConfiguration(name);

            if (config != null) {
                String instanceId = config.optString("id", "").trim();
                if (instanceId.isEmpty()) {
                    editor.remove("selected_instance_id");
                } else {
                    editor.putString("selected_instance_id", instanceId);
                }

                String gameDirectoryPath =
                        config.optString("game_directory_path", "").trim();
                if (gameDirectoryPath.isEmpty()) {
                    gameDirectoryPath =
                            new File(getFilesDir(), ".minecraft").getAbsolutePath();
                }
                editor.putString("selected_game_directory", gameDirectoryPath);
                editor.putString("game_directory_path", gameDirectoryPath);

                editor.putString("instance_java",
                        normalizeJavaRuntime(
                                config.optString("java_runtime", "Auto")));

                editor.putString("jvm_arguments",
                        config.optString("jvm_arguments", ""));

                editor.putString("instance_renderer",
                        config.optString("renderer", "Auto"));

                editor.putString("instance_control_layout",
                        config.optString("control_layout", "Default"));

                editor.putString("instance_shared_data",
                        config.optString("shared_data", "Default"));
            }
        } catch (Exception e) {
            android.util.Log.e(
                    "SJLauncher",
                    "Could not select instance",
                    e);
        }

        editor.apply();
    }

    private void addDivider(LinearLayout parent) {
        View divider = new View(this);
        divider.setBackgroundColor(
                Color.argb(70, 255, 255, 255));

        parent.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private GradientDrawable popupBackground() {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(PANEL);
        drawable.setCornerRadius(dp(16));
        drawable.setStroke(
                dp(1),
                Color.argb(90, 0, 183, 255));

        return drawable;
    }

    private void shareLogFile() {
        LinearLayout options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(dp(8), dp(8), dp(8), dp(8));
        options.setBackgroundColor(PANEL);

        TextView uploadOption = createShareLogOption(
                "☁", getString(R.string.share_log_mclogs_option));
        TextView fileOption = createShareLogOption(
                "↗", getString(R.string.share_log_file_option));
        View divider = new View(this);
        divider.setBackgroundColor(Color.argb(70, 180, 210, 230));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dividerParams.setMargins(dp(12), dp(5), dp(12), dp(5));

        options.addView(uploadOption);
        options.addView(divider, dividerParams);
        options.addView(fileOption);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.share_log_dialog_title)
                .setView(options)
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        uploadOption.setOnClickListener(v -> {
            dialog.dismiss();
            new AlertDialog.Builder(this)
                    .setTitle(R.string.share_log_public_warning_title)
                    .setMessage(R.string.share_log_public_warning)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.share_log_upload_continue,
                            (warningDialog, which) -> collectAndShareLog(true))
                    .show();
        });
        fileOption.setOnClickListener(v -> {
            dialog.dismiss();
            collectAndShareLog(false);
        });
        dialog.show();
    }

    private TextView createShareLogOption(String icon, String label) {
        TextView option = new TextView(this);
        option.setText(icon + "     " + label);
        option.setTextColor(WHITE);
        option.setTextSize(16);
        option.setGravity(Gravity.CENTER_VERTICAL);
        option.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        option.setPadding(dp(16), 0, dp(16), 0);
        option.setMinHeight(dp(58));
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(10));
        option.setBackground(background);
        option.setClickable(true);
        option.setFocusable(true);
        return option;
    }

    private void collectAndShareLog(boolean uploadToMcLogs) {
        if (btnShareLog != null) {
            btnShareLog.setEnabled(false);
            btnShareLog.setText(R.string.collecting_log);
        }

        ProgressDialog progress = new ProgressDialog(this);
        progress.setMessage(getString(uploadToMcLogs
                ? R.string.share_log_mclogs_uploading
                : R.string.collecting_log));
        progress.setIndeterminate(true);
        progress.setCancelable(false);
        progress.show();

        new Thread(() -> {
            try {
                File logFile = SJLogCapture.capture(getApplicationContext());
                if (uploadToMcLogs) {
                    String shareUrl = McLogsApi.upload(logFile);
                    runOnUiThread(() -> {
                        progress.dismiss();
                        try {
                            android.content.ClipboardManager clipboard =
                                    (android.content.ClipboardManager)
                                            getSystemService(CLIPBOARD_SERVICE);
                            if (clipboard != null) {
                                clipboard.setPrimaryClip(android.content.ClipData
                                        .newPlainText("SJ Launcher log", shareUrl));
                            }
                            Toast.makeText(this,
                                    R.string.share_log_mclogs_copied,
                                    Toast.LENGTH_SHORT).show();

                            Intent shareIntent = new Intent(Intent.ACTION_SEND);
                            shareIntent.setType("text/plain");
                            shareIntent.putExtra(Intent.EXTRA_TEXT, shareUrl);
                            startActivity(Intent.createChooser(
                                    shareIntent, getString(R.string.share_log_dialog_title)));
                        } catch (Exception e) {
                            android.util.Log.e("SJLauncher",
                                    "Could not share uploaded log URL", e);
                            toast("Log uploaded: " + shareUrl);
                        } finally {
                            restoreShareLogButton();
                        }
                    });
                } else {
                    Uri uri = androidx.core.content.FileProvider.getUriForFile(
                            this, getPackageName() + ".provider", logFile);
                    runOnUiThread(() -> {
                        progress.dismiss();
                        try {
                            Intent intent = new Intent(Intent.ACTION_SEND);
                            intent.setType("text/plain");
                            intent.putExtra(Intent.EXTRA_SUBJECT, "SJ Launcher Log");
                            intent.putExtra(Intent.EXTRA_STREAM, uri);
                            intent.setClipData(android.content.ClipData.newUri(
                                    getContentResolver(), "SJ Launcher Log", uri));
                            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(
                                    intent, getString(R.string.share_log_dialog_title)));
                        } catch (Exception e) {
                            android.util.Log.e("SJLauncher",
                                    "Could not share diagnostic log", e);
                            toast("Log sharing failed: " + e.getMessage());
                        } finally {
                            restoreShareLogButton();
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("SJLauncher", "Log collection/sharing failed", e);
                runOnUiThread(() -> {
                    progress.dismiss();
                    restoreShareLogButton();
                    toast("Log sharing failed: " + e.getMessage());
                });
            }
        }, "SJ-Log-Share").start();
    }

    private void restoreShareLogButton() {
        if (btnShareLog != null) {
            btnShareLog.setEnabled(true);
            btnShareLog.setText(getString(R.string.share_log_file));
        }
    }

    private void openGameDirectory() {
        try {
            File gameDir = SJGamePaths.ensureGameDirectory(this);

            String authority = getPackageName() + ".documents";

            Uri initialUri = DocumentsContract.buildTreeDocumentUri(
                    authority,
                    gameDir.getAbsolutePath()
            );

            Intent intent = new Intent(
                    Intent.ACTION_OPEN_DOCUMENT_TREE
            );

            intent.putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    initialUri
            );

            intent.putExtra(
                    Intent.EXTRA_TITLE,
                    "SJ Launcher Game Directory"
            );

            startActivity(intent);

        } catch (Exception e) {
            android.util.Log.e(
                    "SJLauncher",
                    "Unable to open Game Directory",
                    e
            );

            toast("Unable to open Game Directory");
        }
    }

    private void toast(String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics().density);
    }
}

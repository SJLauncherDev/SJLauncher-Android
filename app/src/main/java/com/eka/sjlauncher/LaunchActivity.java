package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Button;
import android.app.ProgressDialog;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.File;
import java.io.StringWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class LaunchActivity extends Activity {

    private static final String TAG = "SJLaunchActivity";
    private static final String PREFS_NAME = "SJLauncher";

    private static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private TextView txtLaunchInstance;
    private TextView txtLaunchVersion;
    private TextView txtJavaRuntime;

    private Button btnLaunch;
    private Button btnBack;

    private LinearLayout layoutDownloadTasks;
    private TextView txtDownloadTasksTitle;
    private TextView txtDownloadTaskStage;
    private TextView txtDownloadTaskDetails;
    private ProgressBar progressDownloadTask;

    private SharedPreferences prefs;
    private MinecraftLaunchDialog launchDialog;
    private ExecutorService executor;
    private MinecraftSurfaceView minecraftSurfaceView;
    private SJCustomControlsOverlay customControlsOverlay;
    private boolean gameSurfaceModeActive;

    private volatile boolean isLaunching;
    private volatile boolean activityDestroyed;

    private boolean autoLaunchMode;

    private String requestedInstanceName;
    private String requestedMinecraftVersion;
    private String requestedInstanceType;

    @Override
protected void onCreate(Bundle savedInstanceState) {

    autoLaunchMode = getIntent().getBooleanExtra(
            "auto_launch",
            false
    );

    // Keep MainActivity visible behind the launch popup.
    if (autoLaunchMode) {
        setTheme(android.R.style.Theme_Translucent_NoTitleBar);
    }

    super.onCreate(savedInstanceState);

    prefs = getSharedPreferences(
            PREFS_NAME,
            MODE_PRIVATE
    );

    requestedInstanceName =
            getIntent().getStringExtra("instance_name");

    requestedMinecraftVersion =
            getIntent().getStringExtra("minecraft_version");

    requestedInstanceType =
            getIntent().getStringExtra("instance_type");

    executor = Executors.newSingleThreadExecutor();

    if (autoLaunchMode) {

        getWindow().setBackgroundDrawableResource(
                android.R.color.transparent
        );

        getWindow().setDimAmount(0f);

        // Automatic launch still needs a real Android Surface for GLFW/EGL.
        FrameLayout gameRoot = new FrameLayout(this);
        gameRoot.setBackgroundColor(Color.TRANSPARENT);
        setContentView(gameRoot);
        setupMinecraftSurface(gameRoot);

    } else {

        setContentView(R.layout.activity_launch);
        FrameLayout launchRoot = findViewById(R.id.launchRoot);
        if (launchRoot == null) {
            showError("Launch surface host is missing.");
            finish();
            return;
        }
        setupMinecraftSurface(launchRoot);

        txtLaunchInstance = findViewById(R.id.txtLaunchInstance);
        txtLaunchVersion = findViewById(R.id.txtLaunchVersion);
        txtJavaRuntime = findViewById(R.id.txtJavaRuntime);

        btnLaunch = findViewById(R.id.btnLaunch);
        btnBack = findViewById(R.id.btnBack);

        layoutDownloadTasks =
                findViewById(R.id.layoutDownloadTasks);

        txtDownloadTasksTitle =
                findViewById(R.id.txtDownloadTasksTitle);

        txtDownloadTaskStage =
                findViewById(R.id.txtDownloadTaskStage);

        txtDownloadTaskDetails =
                findViewById(R.id.txtDownloadTaskDetails);

        progressDownloadTask =
                findViewById(R.id.progressDownloadTask);

        if (txtLaunchInstance == null
                || txtLaunchVersion == null
                || txtJavaRuntime == null
                || btnLaunch == null
                || btnBack == null) {

            Toast.makeText(
                    this,
                    "Launch screen layout IDs are missing.",
                    Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        btnLaunch.setOnClickListener(v -> startLaunch());
        btnBack.setOnClickListener(v -> finish());

        if (layoutDownloadTasks != null) {
            layoutDownloadTasks.setVisibility(View.VISIBLE);
        }

        updateDownloadTaskUI(
                "Ready",
                "Waiting for Minecraft launch...",
                false
        );

        loadInstanceInfo();
    }

    if (autoLaunchMode) {
        startLaunch();
    }
}
    
	private void logJava21Libraries() {
    File libDir = new File(
            getFilesDir(),
            "runtimes/Internal-21/lib"
    );

    android.util.Log.i(
            "SJRuntimeCheck",
            "Runtime lib directory: " + libDir.getAbsolutePath()
    );

    android.util.Log.i(
            "SJRuntimeCheck",
            "Directory exists: " + libDir.exists()
    );

    android.util.Log.i(
            "SJRuntimeCheck",
            "libnet.so exists: " +
                    new File(libDir, "libnet.so").exists()
    );

    android.util.Log.i(
            "SJRuntimeCheck",
            "libnio.so exists: " +
                    new File(libDir, "libnio.so").exists()
    );

    File[] files = libDir.listFiles();

    if (files != null) {
        for (File file : files) {
            if (file.getName().endsWith(".so")) {
                android.util.Log.i(
                        "SJRuntimeCheck",
                        "Native library: " + file.getName()
                );
            }
        }
    } else {
        android.util.Log.e(
                "SJRuntimeCheck",
                "Cannot list Runtime lib directory"
        );
    }
}
	
    private String getSelectedInstanceName() {

        if (requestedInstanceName != null
                && !requestedInstanceName.trim().isEmpty()) {

            return requestedInstanceName.trim();
        }

        String name = prefs.getString(
                "selected_instance",
                "Latest release"
        );

        if (name == null || name.trim().isEmpty()) {
            return "Latest release";
        }

        return name.trim();
    }

    private void loadInstanceInfo() {
		
		if (txtLaunchInstance == null
        || txtLaunchVersion == null
        || txtJavaRuntime == null) {
    return;
}

        String instanceName = getSelectedInstanceName();

        String version = requestedMinecraftVersion;

        if (version == null || version.trim().isEmpty()) {
            version = prefs.getString("instance_version", "");
        }

        String javaRuntime = prefs.getString(
                "instance_java",
                "Auto"
        );

        if (version == null || version.trim().isEmpty()) {
            version = "Not Selected";
        }

        if (javaRuntime == null || javaRuntime.trim().isEmpty()) {
            javaRuntime = "Auto";
        }

        txtLaunchInstance.setText(
                "Instance: " + instanceName
        );

        txtLaunchVersion.setText(
                "Minecraft Version: " + version
        );

        txtJavaRuntime.setText(
                "Java Runtime: " + javaRuntime
        );

        setLaunchButtonEnabled(
                !isLaunching
                        && !"Not Selected".equalsIgnoreCase(
                        version.trim()
                )
        );
    }

    private int inferJavaMajor(String versionId) {
        if (versionId == null || versionId.trim().isEmpty()) {
            return 0;
        }

        String[] parts = versionId.trim().split("\\.");
        try {
            if (parts.length >= 2 && "1".equals(parts[0])) {
                int minor = Integer.parseInt(parts[1]);
                int patch = parts.length >= 3
                        ? Integer.parseInt(parts[2].replaceAll("[^0-9].*$", ""))
                        : 0;

                if (minor <= 16) return 8;
                if (minor == 17) return 16;
                if (minor < 20) return 17;
                if (minor == 20 && patch < 5) return 17;
                return 21;
            }

            int major = Integer.parseInt(parts[0]);
            if (major >= 26) return 25;
            if (major >= 21) return 21;

        } catch (Exception ignored) {
            // Unknown version format: keep the Auto runtime fallback.
        }

        return 0;
    }

    private String resolveSelectedPlayerName() throws Exception {
        String type = normalizeAccountType(prefs.getString("selected_account_type", "offline"));
        String selectedName = prefs.getString("selected_account_name", "");

        if (type == null || type.trim().isEmpty()
                || "offline".equalsIgnoreCase(type)) {
            return prefs.getString("offline_username", selectedName);
        }

        JSONArray accounts = new JSONArray(
                prefs.getString("accounts", "[]")
        );

        for (int i = 0; i < accounts.length(); i++) {
            JSONObject account = accounts.optJSONObject(i);
            if (account == null) {
                continue;
            }

            String accountType = normalizeAccountType(account.optString("type", ""));
            String accountName = account.optString(
                    "name",
                    account.optString("microsoft_username", "")
            );

            if (!type.equalsIgnoreCase(accountType)
                    || !selectedName.equalsIgnoreCase(accountName)) {
                continue;
            }

            if ("microsoft".equalsIgnoreCase(type)) {
                return account.optString("minecraft_username", "");
            }

            if ("elyby".equals(type)) {
                return account.optString("name", "");
            }
        }

        throw new IllegalStateException(
                "The selected " + type + " account was not found. Please select it again."
        );
    }

    private String normalizeAccountType(String value) {
        if (value == null) return "offline";
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT)
                .replace(".", "").replace("_", "").replace("-", "");
        if ("elyby".equals(normalized)) return "elyby";
        if ("microsoft".equals(normalized) || "msa".equals(normalized)) return "microsoft";
        if ("offline".equals(normalized) || "local".equals(normalized)) return "offline";
        return normalized;
    }

    public void showGameKeyboard() {
        if (minecraftSurfaceView != null) {
            minecraftSurfaceView.showSoftKeyboard();
        }
    }

    public void toggleGameMouseCapture() {
        if (minecraftSurfaceView != null) {
            minecraftSurfaceView.togglePointerCapture();
        }
    }

    private void setupMinecraftSurface(FrameLayout root) {
        minecraftSurfaceView = new MinecraftSurfaceView(this);
        root.addView(
                minecraftSurfaceView,
                0,
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                )
        );

        customControlsOverlay = com.eka.sjlauncher.core.SJHybridCore.createControlsOverlay(this);
        com.eka.sjlauncher.core.SJHybridCore.setControlsEnabled(customControlsOverlay, false);
        root.addView(
                customControlsOverlay,
                1,
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                )
        );
    }

    private void enterGameSurfaceMode() throws Exception {
        final CountDownLatch uiReady = new CountDownLatch(1);
        runOnUiThread(() -> {
            dismissProgress();
            gameSurfaceModeActive = true;
            if (customControlsOverlay != null) {
                com.eka.sjlauncher.core.SJHybridCore.reloadControls(customControlsOverlay);
                com.eka.sjlauncher.core.SJHybridCore.setControlsEnabled(customControlsOverlay, true);
            }
            if (!autoLaunchMode) {
                View scroll = findViewById(R.id.launchScrollView);
                if (scroll != null) scroll.setVisibility(View.GONE);
                if (layoutDownloadTasks != null) {
                    layoutDownloadTasks.setVisibility(View.GONE);
                }
            }
            getWindow().addFlags(
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            );
            uiReady.countDown();
        });
        if (!uiReady.await(5, TimeUnit.SECONDS)) {
            throw new Exception("Timed out preparing the Minecraft render surface.");
        }
    }

    private void restoreLaunchUi() {
        gameSurfaceModeActive = false;
        if (customControlsOverlay != null) {
            customControlsOverlay.setControlsEnabled(false);
        }
        View scroll = findViewById(R.id.launchScrollView);
        if (scroll != null) scroll.setVisibility(View.VISIBLE);
        if (layoutDownloadTasks != null) {
            layoutDownloadTasks.setVisibility(View.VISIBLE);
        }
        getWindow().clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        );
        getWindow().getDecorView().setSystemUiVisibility(0);
    }

    private void startLaunch() {

        if (isLaunching) {
            return;
        }

        if (executor == null || executor.isShutdown()) {
            showError("Launch worker is unavailable.");
            return;
        }

        String username;
        try {
            username = resolveSelectedPlayerName();
        } catch (Exception e) {
            showError(e.getMessage() == null
                    ? "Selected account could not be loaded."
                    : e.getMessage());
            return;
        }

        if (username == null || username.trim().isEmpty()) {
            showError("Selected account has no Minecraft player name.");
            return;
        }

        String instanceName = getSelectedInstanceName();

        if (instanceName.trim().isEmpty()) {
            showError("Select an instance first.");
            return;
        }

        isLaunching = true;
        setLaunchButtonEnabled(false);

        updateProgress(
                "Preparing",
                "Preparing Minecraft launch..."
        );

        showProgress("Preparing Minecraft...");

        final String finalUsername = username.trim();
        final String finalInstanceName = instanceName.trim();

        // Start a live Logcat stream before any Minecraft/native launch work.
        // This captures JNI logs and Java stack traces while the failure occurs.
        SJLogCapture.Session startedDiagnosticSession = null;
        try {
            startedDiagnosticSession = SJLogCapture.startSession(
                    getApplicationContext()
            );
            Log.i(TAG, "Live launch diagnostics started before Minecraft launch.");
        } catch (Exception diagnosticError) {
            Log.e(TAG, "Could not start live launch diagnostics; continuing launch.",
                    diagnosticError);
            // A diagnostic failure must never prevent the game from launching.
            // The Share Log action can still attempt a one-time Logcat snapshot.
        }
        final SJLogCapture.Session diagnosticSession = startedDiagnosticSession;

        try {

            executor.execute(() -> {

                String failure = null;

                try {

                    launchMinecraft(
                            finalUsername,
                            finalInstanceName
                    );

                } catch (Exception | LinkageError e) {

                    Log.e(TAG, "Minecraft launch failed", e);

                    failure = getFullStackTrace(e);
                }

                // Stop only after the native launch call has returned/thrown,
                // so the complete failure and JNI exception are in the file.
                if (diagnosticSession != null) {
                    diagnosticSession.stop(
                            failure == null
                                    ? "SUCCESS: native launch call returned."
                                    : "FAILED: " + failure
                    );
                }

                final String error = failure;

                runOnUiThread(() -> {

                    isLaunching = false;

                    dismissProgress();

                    if (activityDestroyed
                            || isFinishing()
                            || isDestroyed()) {
                        return;
                    }

                    if (!autoLaunchMode) {
                        restoreLaunchUi();
                    }

                    if (error != null) {

                        updateDownloadTaskUI(
                                "Launch failed",
                                error,
                                false
                        );

                        showDetailedError(error);

                    } else {

                        updateDownloadTaskUI(
                                "Launch request completed",
                                "Native launch call returned. "
                                        + "Minecraft rendering is not confirmed.",
                                false
                        );

                        if (!autoLaunchMode) {
                            showMessage(
                                    "Native launch returned. "
                                            + "Check whether Minecraft opened."
                            );
                        }
                    }

                    if (!autoLaunchMode) {
                        loadInstanceInfo();
                    }
                });
            });

        } catch (Exception e) {

            if (diagnosticSession != null) {
                diagnosticSession.stop("FAILED: launch worker could not start: "
                        + getFullStackTrace(e));
            }

            isLaunching = false;

            dismissProgress();
            setLaunchButtonEnabled(true);

            String error = getFullStackTrace(e);

            updateDownloadTaskUI(
                    "Launch worker failed",
                    error,
                    false
            );

            showDetailedError(error);
        }
    }

    // =========================================================
    // MINECRAFT LAUNCH
    // =========================================================

    private void launchMinecraft(
            String username,
            String instanceName) throws Exception {

        updateProgress(
                "Configuration",
                "Reading instance configuration..."
        );

        JSONObject instance =
                getInstanceConfiguration(instanceName);

        File gameDirectory =
                com.eka.sjlauncher.core.SJHybridCore.resolveGameDirectory(this, instance);

        String type = instance.optString(
                "type",
                "Vanilla"
        ).trim();

        String storedVersion = instance.optString(
                "version",
                ""
        ).trim();

        String normalizedType = type.toLowerCase(Locale.ROOT)
                .replace('_', ' ')
                .replace('-', ' ');

        String requestedVersion =
        requestedMinecraftVersion == null
                ? ""
                : requestedMinecraftVersion.trim();

boolean legacyFabric =
        normalizedType.equals("legacy fabric")
                || storedVersion.startsWith("legacyfabric-loader-")
                || requestedVersion.startsWith("legacyfabric-loader-");

boolean quilt =
        normalizedType.equals("quilt")
                || storedVersion.startsWith("quilt-loader-")
                || requestedVersion.startsWith("quilt-loader-");

boolean fabric =
        normalizedType.equals("fabric")
                || legacyFabric
                || quilt
                || storedVersion.startsWith("fabric-loader-")
                || requestedVersion.startsWith("fabric-loader-");

boolean forgeLike =
        normalizedType.equals("forge")
                || normalizedType.equals("neoforge")
                || normalizedType.equals("neo forge")
                || normalizedType.equals("optifine")
                || storedVersion.toLowerCase(Locale.ROOT).contains("-forge-")
                || storedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                || storedVersion.toLowerCase(Locale.ROOT).contains("optifine")
                || requestedVersion.toLowerCase(Locale.ROOT).contains("-forge-")
                || requestedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                || requestedVersion.toLowerCase(Locale.ROOT).contains("optifine");

        String baseVersion = instance.optString(
                "base_version",
                instance.optString("instance_version", "")
        ).trim();

boolean storedIsFabricProfile =
        storedVersion.startsWith("fabric-loader-")
                || storedVersion.startsWith("legacyfabric-loader-")
                || storedVersion.startsWith("quilt-loader-");

boolean requestedIsFabricProfile =
        requestedVersion.startsWith("fabric-loader-")
                || requestedVersion.startsWith("legacyfabric-loader-")
                || requestedVersion.startsWith("quilt-loader-");

boolean storedIsForgeProfile =
        forgeLike && !storedVersion.isEmpty() && !storedVersion.equals(baseVersion);

boolean requestedIsForgeProfile =
        forgeLike && !requestedVersion.isEmpty()
                && !requestedVersion.equals(baseVersion)
                && (requestedVersion.toLowerCase(Locale.ROOT).contains("forge")
                || requestedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                || requestedVersion.toLowerCase(Locale.ROOT).contains("optifine"));

String profileVersionId;

if (storedIsFabricProfile || storedIsForgeProfile) {
    profileVersionId = storedVersion;
} else if (requestedIsFabricProfile || requestedIsForgeProfile) {
    profileVersionId = requestedVersion;
} else {
    profileVersionId = "";
}

if (baseVersion.isEmpty()) {
    if (!requestedVersion.isEmpty()
            && !requestedIsFabricProfile
            && !requestedIsForgeProfile) {
        baseVersion = requestedVersion;
    } else if (!storedVersion.isEmpty()
            && !storedIsFabricProfile
            && !storedIsForgeProfile) {
        baseVersion = storedVersion;
    }
}

if (baseVersion.startsWith("fabric-loader-")) {
    String remaining =
            baseVersion.substring("fabric-loader-".length());

    int separator = remaining.lastIndexOf('-');

    if (separator > 0) {
        baseVersion = remaining.substring(separator + 1);
    }

} else if (baseVersion.startsWith("legacyfabric-loader-")) {
    String remaining =
            baseVersion.substring("legacyfabric-loader-".length());

    int separator = remaining.lastIndexOf('-');

    if (separator > 0) {
        baseVersion = remaining.substring(separator + 1);
    }

} else if (baseVersion.startsWith("quilt-loader-")) {
    String remaining =
            baseVersion.substring("quilt-loader-".length());

    int separator = remaining.lastIndexOf('-');

    if (separator > 0) {
        baseVersion = remaining.substring(separator + 1);
    }
}

// Recover the base Minecraft version from an existing loader profile.
if (baseVersion.isEmpty() && !profileVersionId.isEmpty()) {
    // Resolve the expected profile path from the selected instance root.
    // Do not read an arbitrary path copied into instance preferences.
    File savedProfile = new File(
            new File(
                    new File(gameDirectory, "versions"),
                    profileVersionId),
            profileVersionId + ".json"
    );

    if (savedProfile.isFile()) {
        JSONObject savedMetadata = com.eka.sjlauncher.core.SJHybridCore.resolveVersionMetadata(
                savedProfile,
                new File(gameDirectory, "versions")
        );
        String inheritedVersion = savedMetadata.optString("inheritsFrom", "").trim();
        if (!inheritedVersion.isEmpty()) {
            baseVersion = inheritedVersion;
        }
    }
}

if (baseVersion.isEmpty()) {
    throw new Exception(
            "Minecraft base version is missing.\n"
                    + "Instance: " + instanceName
                    + "\nInstance type: " + type
                    + "\nStored version: " + storedVersion
    );
}

        // -----------------------------------------------------
        // MOJANG METADATA
        // -----------------------------------------------------

        updateProgress(
                "Metadata",
                "Downloading Minecraft version manifest..."
        );

        String baseVersionId = baseVersion;

        JSONObject vanillaMetadata =
                MojangVersionResolver.resolve(
                        getApplicationContext(),
                        baseVersionId
                );

        if (!baseVersionId.equals(
                vanillaMetadata.optString("id", "")
        )) {

            throw new Exception(
                    "Downloaded Minecraft metadata ID mismatch."
            );
        }

        JSONObject javaVersionMetadata =
                vanillaMetadata.optJSONObject("javaVersion");
        int requiredJavaMajor = JavaRuntimeManager.resolveRequiredJavaMajor(
                javaVersionMetadata == null
                        ? 0
                        : javaVersionMetadata.optInt("majorVersion", 0),
                baseVersionId
        );
        if (requiredJavaMajor < 0) {
            throw new Exception(
                    "Could not determine the Java requirement for Minecraft "
                            + baseVersionId + "; Java metadata is unavailable."
            );
        }
        if (requiredJavaMajor > 25) {
            throw new Exception(
                    "Minecraft " + baseVersionId
                            + " requires Java " + requiredJavaMajor
                            + ", but this launcher only bundles runtimes through Java 25."
            );
        }

        String selectedJava = prefs.getString("instance_java", "Auto");
        boolean useAutoRuntime = selectedJava == null
                || selectedJava.trim().isEmpty()
                || "Auto".equalsIgnoreCase(selectedJava.trim())
                || "Default".equalsIgnoreCase(selectedJava.trim());
        String androidAbi = JavaRuntimeManager.getAndroidAbi();
        String recommendedRuntime = JavaRuntimeManager.recommendedVersion(
                requiredJavaMajor, androidAbi);
        if (useAutoRuntime && recommendedRuntime == null) {
            throw new Exception(
                    "No bundled Java runtime satisfies Minecraft " + baseVersionId
                            + " on Android ABI " + androidAbi + "."
            );
        }
        if (!useAutoRuntime) {
            int selectedJavaMajor =
                    com.eka.sjlauncher.core.SJHybridCore.getRuntimeMajorVersion(selectedJava);
            if (selectedJavaMajor <= 0) {
                throw new Exception("Unsupported Java runtime selection: " + selectedJava);
            }
            if (selectedJavaMajor < requiredJavaMajor) {
                throw new Exception(
                        "Minecraft " + baseVersionId + " requires Java "
                                + requiredJavaMajor + " or newer, but Java "
                                + selectedJavaMajor + " was selected."
                );
            }
            try {
                JavaRuntimeManager.getRuntimeArchiveForAbi(selectedJavaMajor, androidAbi);
            } catch (IllegalArgumentException unsupportedRuntime) {
                throw new Exception(
                        "Java " + selectedJavaMajor + " is unavailable on Android ABI "
                                + androidAbi + ".",
                        unsupportedRuntime
                );
            }
        }

        JSONObject launchMetadata = vanillaMetadata;

        String launchVersionId = baseVersionId;

        // -----------------------------------------------------
        // FABRIC / LEGACY FABRIC
        // -----------------------------------------------------

        if (fabric) {

            updateProgress(
                    "Loader Profile",
                    "Resolving loader profile..."
            );

            String loaderVersion = instance.optString(
                    "loader_version",
                    ""
            ).trim();

            String profileId = profileVersionId;

            String profileJsonPath = instance.optString(
                    "profile_json",
                    ""
            ).trim();

            // Recover loader version from profile ID.
            if (loaderVersion.isEmpty()) {

                String prefix = legacyFabric
                        ? "legacyfabric-loader-"
                        : (quilt ? "quilt-loader-" : "fabric-loader-");

                if (profileId.startsWith(prefix)) {

                    String remaining =
                            profileId.substring(prefix.length());

                    String suffix = "-" + baseVersionId;

                    if (remaining.endsWith(suffix)) {

                        loaderVersion = remaining.substring(
                                0,
                                remaining.length() - suffix.length()
                        ).trim();
                    }
                }
            }

            // Recover loader version from saved profile JSON.
            if (loaderVersion.isEmpty()
                    && !profileJsonPath.isEmpty()) {

                File savedProfileFile =
                        new File(profileJsonPath);

                if (savedProfileFile.isFile()) {

                    JSONObject savedProfile =
                            readJson(savedProfileFile);

                    String savedId = savedProfile.optString(
                            "id",
                            ""
                    );

                    String prefix = legacyFabric
                            ? "legacyfabric-loader-"
                            : (quilt ? "quilt-loader-" : "fabric-loader-");

                    if (savedId.startsWith(prefix)) {

                        String remaining =
                                savedId.substring(prefix.length());

                        String suffix = "-" + baseVersionId;

                        if (remaining.endsWith(suffix)) {

                            loaderVersion = remaining.substring(
                                    0,
                                    remaining.length() - suffix.length()
                            ).trim();
                        }
                    }
                }
            }

            if (loaderVersion.isEmpty()) {

                throw new Exception(
                        "Loader version is missing.\n"
                                + "Instance: " + instanceName
                                + "\nProfile ID: " + profileId
                                + "\nProfile JSON: " + profileJsonPath
                                + "\nPlease reinstall the loader instance."
                );
            }

            Log.i(TAG, "Loader version: " + loaderVersion);

            String apiBase = legacyFabric
                    ? "https://meta.legacyfabric.net/v2"
                    : (quilt
                    ? "https://meta.quiltmc.org/v3"
                    : "https://meta.fabricmc.net/v2");

            String encodedGame =
                    java.net.URLEncoder.encode(
                            baseVersionId,
                            "UTF-8"
                    );

            String encodedLoader =
                    java.net.URLEncoder.encode(
                            loaderVersion,
                            "UTF-8"
                    );

            String profileUrl = apiBase
                    + "/versions/loader/"
                    + encodedGame
                    + "/"
                    + encodedLoader
                    + "/profile/json";

            JSONObject profile = downloadJson(profileUrl);

            String profileIdFromJson =
                    profile.optString("id", "").trim();

            if (profileIdFromJson.isEmpty()) {

                throw new Exception(
                        "Loader API returned an invalid profile ID."
                );
            }

            MinecraftInstanceStore.validateProfileId(profileIdFromJson);

            String inherited = profile.optString(
                    "inheritsFrom",
                    ""
            );

            if (!baseVersionId.equals(inherited)) {

                throw new Exception(
                        "Loader profile base version mismatch.\n"
                                + "Expected: " + baseVersionId
                                + "\nReceived: " + inherited
                );
            }

            File profileDirectory = new File(
                    new File(gameDirectory, "versions"),
                    profileIdFromJson
            );

            if (!profileDirectory.isDirectory()
                    && !profileDirectory.mkdirs()) {

                throw new Exception(
                        "Could not create loader profile directory."
                );
            }

            File profileFile = new File(
                    profileDirectory,
                    profileIdFromJson + ".json"
            );

            writeJsonFile(profile, profileFile);

            launchMetadata = mergeMetadata(
                    vanillaMetadata,
                    profile
            );

            launchVersionId = profileIdFromJson;

            Log.i(TAG, "Loader profile: " + profileIdFromJson);
        }

        // -----------------------------------------------------
        // FORGE / NEOFORGE LOCAL INSTALLER PROFILE
        // -----------------------------------------------------

        if (forgeLike) {

            updateProgress(
                    "Loader Profile",
                    "Reading installed " + type + " profile..."
            );

            if (profileVersionId == null || profileVersionId.trim().isEmpty()) {
                throw new Exception(
                        type + " profile ID is missing. Reinstall this loader instance."
                );
            }

            String profilePath = instance.optString("profile_json", "").trim();
            File profileFile;

            if (!profilePath.isEmpty()) {
                profileFile = new File(profilePath);
            } else {
                profileFile = new File(
                        new File(
                                new File(gameDirectory, "versions"),
                                profileVersionId),
                        profileVersionId + ".json"
                );
            }

            // Forge-family profiles installed by SJLauncher must stay
            // inside this launcher's .minecraft/versions tree. Reject stale
            // or tampered preference paths instead of loading arbitrary JSON.
            File versionsRoot = new File(
                    gameDirectory,
                    "versions"
            ).getCanonicalFile();
            File expectedProfile = new File(
                    new File(versionsRoot, profileVersionId),
                    profileVersionId + ".json"
            ).getCanonicalFile();
            File actualProfile = profileFile.getCanonicalFile();

            if (!expectedProfile.equals(actualProfile)) {
                throw new Exception(
                        type + " profile path does not match its version ID. "
                                + "Expected: " + expectedProfile.getAbsolutePath()
                                + " but found: " + actualProfile.getAbsolutePath()
                );
            }

            if (!profileFile.isFile()) {
                throw new Exception(
                        type + " profile JSON was not found: "
                                + profileFile.getAbsolutePath()
                );
            }

            JSONObject profile = readJson(profileFile);
            String profileIdFromJson = profile.optString("id", "").trim();
            String inherited = profile.optString("inheritsFrom", "").trim();

            if (profileIdFromJson.isEmpty()) {
                throw new Exception(type + " profile JSON has no ID.");
            }

            if (!profileVersionId.equals(profileIdFromJson)) {
                throw new Exception(
                        type + " profile ID mismatch. Expected "
                                + profileVersionId + " but found "
                                + profileIdFromJson
                );
            }

            if (!baseVersionId.equals(inherited)) {
                throw new Exception(
                        type + " profile base version mismatch. Expected "
                                + baseVersionId + " but found "
                                + (inherited.isEmpty() ? "(missing)" : inherited)
                );
            }

            launchMetadata = mergeMetadata(vanillaMetadata, profile);
            launchVersionId = profileIdFromJson;

            Log.i(TAG, type + " profile loaded: " + profileIdFromJson);
        }

        // -----------------------------------------------------
        // INSTALL VANILLA VERSION
        // -----------------------------------------------------

        updateProgress(
                "Installation",
                "Installing Minecraft client and assets..."
        );

        gameDirectory = gameDirectory.getAbsoluteFile();

        MinecraftVersionInstaller.Result installResult =
                MinecraftVersionInstaller.install(
                        getApplicationContext(),
                        gameDirectory,
                        vanillaMetadata,
                        (stage, message) ->
                                updateProgress(stage, message)
                );

        if (installResult == null) {

            throw new Exception(
                    "Minecraft installer returned no result."
            );
        }

        if (!installResult.success) {

            throw new Exception(
                    "Minecraft installation failed: "
                            + installResult.message
            );
        }

        if (installResult.gameDirectory == null
                || installResult.versionDirectory == null
                || installResult.clientJar == null
                || installResult.librariesDirectory == null
                || installResult.nativesDirectory == null
                || installResult.assetsDirectory == null) {

            throw new Exception(
                    "Minecraft installer returned incomplete paths."
            );
        }

        gameDirectory = installResult.gameDirectory.getAbsoluteFile();

        // Re-validate the installed base-version layout through the Core
        // instance module before library resolution and JVM argument creation.
        MinecraftInstancePaths.Paths baseInstancePaths =
                com.eka.sjlauncher.core.SJHybridCore.resolveInstancePaths(
                        gameDirectory,
                        baseVersionId
                );

        if (!baseInstancePaths.isValid()) {
            throw new Exception(
                    "Installed Minecraft instance paths are invalid:\n"
                            + baseInstancePaths.getReport()
            );
        }

        if (!gameDirectory.isDirectory()
                && !gameDirectory.mkdirs()) {

            throw new Exception(
                    "Could not create game directory."
            );
        }

        prefs.edit()
                .putString(
                        "game_directory_path",
                        gameDirectory.getAbsolutePath()
                )
                .putString(
                        "selected_game_directory",
                        gameDirectory.getAbsolutePath()
                )
                .apply();

        // -----------------------------------------------------
        // LIBRARIES
        // -----------------------------------------------------

        updateProgress(
                "Libraries",
                "Downloading required libraries..."
        );

        MinecraftLibraryDownloader.Result libraryResult =
                com.eka.sjlauncher.core.SJHybridCore.downloadLibraries(
                        launchMetadata,
                        baseInstancePaths.librariesDirectory,
                        new MinecraftLibraryDownloader.ProgressListener() {
                            private long sampleBytes;
                            private long sampleTime;

                            @Override
                            public void onProgress(int completed, int total, String name) {
                                updateProgress(
                                        "Libraries",
                                        "Libraries: " + completed + "/" + total
                                                + "\n" + name
                                );
                            }

                            @Override
                            public void onBytes(long downloadedBytes, long totalBytes, String name) {
                                long now = android.os.SystemClock.elapsedRealtime();
                                if (sampleTime == 0L) {
                                    sampleTime = now;
                                    sampleBytes = downloadedBytes;
                                }
                                long elapsed = Math.max(1L, now - sampleTime);
                                long delta = Math.max(0L, downloadedBytes - sampleBytes);
                                long speed = delta * 1000L / elapsed;
                                if (elapsed >= 500L) {
                                    sampleTime = now;
                                    sampleBytes = downloadedBytes;
                                }

                                String sizeText = formatDownloadBytes(downloadedBytes)
                                        + " / "
                                        + (totalBytes > 0L
                                        ? formatDownloadBytes(totalBytes) : "unknown");
                                String speedText = formatDownloadBytes(speed) + "/s";
                                String details = name + "\n" + sizeText + " · " + speedText;

                                runOnUiThread(() -> {
                                    if (activityDestroyed || isFinishing() || isDestroyed()) {
                                        return;
                                    }
                                    updateDownloadTaskUI("Libraries", details, true);
                                    if (progressDownloadTask != null) {
                                        if (totalBytes > 0L) {
                                            progressDownloadTask.setIndeterminate(false);
                                            progressDownloadTask.setMax(1000);
                                            progressDownloadTask.setProgress((int) Math.min(
                                                    1000L, downloadedBytes * 1000L / totalBytes));
                                        } else {
                                            progressDownloadTask.setIndeterminate(true);
                                        }
                                    }
                                    showProgress("Libraries\n" + details);
                                });
                            }
                        }
                );

        if (libraryResult == null
                || !libraryResult.isSuccessful()) {

            throw new Exception(
                    "Library download failed: "
                            + (libraryResult == null
                            ? "No result"
                            : libraryResult.lastError)
            );
        }

        MinecraftInstanceStore.validateProfileId(launchVersionId);
        File launchJson = writeLaunchMetadata(
                gameDirectory,
                launchMetadata,
                launchVersionId
        );

        // -----------------------------------------------------
        // JAVA RUNTIME
        // -----------------------------------------------------

        updateProgress(
                "Runtime",
                "Checking Java runtime..."
        );

        File runtimeHome;

        if (useAutoRuntime) {
            runtimeHome = com.eka.sjlauncher.core.SJHybridCore.resolveRuntime(
                    getApplicationContext(),
                    recommendedRuntime
            );

            if (runtimeHome == null) {
                updateProgress(
                        "Runtime",
                        "Installing Java " + recommendedRuntime
                                + " for Minecraft..."
                );

                runtimeHome = com.eka.sjlauncher.core.SJHybridCore.installRuntime(
                        getApplicationContext(),
                        recommendedRuntime
                );
            }

            Log.i(TAG, "Minecraft requires Java major "
                    + requiredJavaMajor + "; selected runtime " + recommendedRuntime);

        } else {
            int selectedJavaMajor =
                    com.eka.sjlauncher.core.SJHybridCore.getRuntimeMajorVersion(selectedJava);

            if (selectedJavaMajor <= 0) {
                throw new Exception(
                        "Unsupported Java runtime selection: " + selectedJava
                );
            }

            if (requiredJavaMajor > 0
                    && selectedJavaMajor < requiredJavaMajor) {
                throw new Exception(
                        "Minecraft " + baseVersionId
                                + " requires Java " + requiredJavaMajor
                                + " or newer, but Java " + selectedJavaMajor
                                + " was selected."
                );
            }

            runtimeHome = com.eka.sjlauncher.core.SJHybridCore.resolveRuntime(
                    getApplicationContext(),
                    selectedJava
            );

            if (runtimeHome == null) {
                updateProgress(
                        "Runtime",
                        "Installing Java " + selectedJavaMajor + "..."
                );

                runtimeHome = com.eka.sjlauncher.core.SJHybridCore.installRuntime(
                        getApplicationContext(),
                        selectedJava
                );
            }
        }

        if (runtimeHome == null
                || !runtimeHome.isDirectory()) {

            throw new Exception(
                    "Compatible Java runtime not found for Minecraft "
                            + baseVersionId
                            + ". Selected runtime: " + selectedJava
            );
        }

        File javaExecutable =
                com.eka.sjlauncher.core.SJHybridCore.resolveJavaExecutable(runtimeHome);

        File jvmLibrary =
                com.eka.sjlauncher.core.SJHybridCore.resolveJvmLibrary(runtimeHome);

        if (javaExecutable == null
                || !javaExecutable.isFile()) {

            throw new Exception(
                    "Java executable not found:\n"
                            + runtimeHome.getAbsolutePath()
            );
        }
		
		if (jvmLibrary == null || !jvmLibrary.isFile()) {

    throw new Exception(
            "libjvm.so not found:\n"
                    + runtimeHome.getAbsolutePath()
    );
}

// JLI LIBRARY CHECK
File jliLibrary =
        JavaRuntimeManager.findJliLibrary(runtimeHome);

if (jliLibrary != null) {

    Log.i(TAG,
            "JLI library FOUND: "
                    + jliLibrary.getAbsolutePath());

} else {

    Log.w(TAG,
            "JLI library NOT FOUND: "
                    + runtimeHome.getAbsolutePath());
}

        JSONObject assetIndexObject =
                vanillaMetadata.optJSONObject("assetIndex");

        String assetsIndex = assetIndexObject != null
                ? assetIndexObject.optString("id", "")
                : vanillaMetadata.optString("assets", "");

        // -----------------------------------------------------
        // BUILD LAUNCH CONFIG
        // -----------------------------------------------------

        updateProgress(
                "Configuration",
                "Building Minecraft launch arguments..."
        );

        SJLaunchEngine.Config config =
                MinecraftLaunchConfigFactory.create(
                        getApplicationContext(),
                        runtimeHome,
                        launchJson,
                        new File(gameDirectory, "versions"),
                        gameDirectory,
                        installResult.librariesDirectory,
                        installResult.clientJar,
                        installResult.nativesDirectory,
                        installResult.assetsDirectory,
                        assetsIndex,
                        username,
                        launchVersionId,
                        1024
                );

        if (config == null) {

            throw new Exception(
                    "Launch configuration returned null."
            );
        }

        config.gameDirectory = gameDirectory;

        String rendererId = prefs.getString(
                "selected_renderer_id",
                null
        );

        if (rendererId == null || rendererId.trim().isEmpty()) {

            String rendererName = prefs.getString(
                    "selected_renderer",
                    "GL4ES"
            );

            rendererId =
                    VideoRendererActivity.getRendererId(
                            rendererName
                    );
        }

        config.renderer = rendererId;

        Log.i(TAG, "Instance: " + instanceName);
        Log.i(TAG, "Type: " + type);
        Log.i(TAG, "Base version: " + baseVersionId);
        Log.i(TAG, "Launch version: " + launchVersionId);
        Log.i(TAG, "Runtime: " + runtimeHome.getAbsolutePath());
        Log.i(TAG, "Java executable: " + javaExecutable.getAbsolutePath());
        Log.i(TAG, "JVM library: " + jvmLibrary.getAbsolutePath());
        Log.i(TAG, "Libraries downloaded: " + libraryResult.downloaded);
        Log.i(TAG, "Libraries skipped: " + libraryResult.skipped);
        Log.i(TAG, "Renderer: " + rendererId);

        // -----------------------------------------------------
        // NATIVE LAUNCH
        // -----------------------------------------------------

        updateProgress(
                "Launching",
                "Starting Java virtual machine..."
        );

        // The GLFW Android backend must own a valid Surface before the
        // Minecraft JVM starts creating its EGL window/context.
        if (minecraftSurfaceView == null
                || !minecraftSurfaceView.awaitSurfaceReady(30000L)) {
            throw new Exception(
                    "Android game surface did not become ready. "
                            + "GLFW/EGL launch was stopped before JVM startup."
            );
        }
        enterGameSurfaceMode();

        int result = com.eka.sjlauncher.core.SJHybridCore.launch(
                getApplicationContext(),
                config
        );

        if (result != 0) {

            throw new Exception(
                    "Native launch returned error code: " + result
            );
        }
    }

    // =========================================================
    // INSTANCE CONFIGURATION
    // =========================================================

    private JSONObject getInstanceConfiguration(
            String instanceName) throws Exception {

        String key = "instance_" + instanceName;

        String json = prefs.getString(key, "");

        if (json != null && !json.trim().isEmpty()) {

            JSONObject instance = new JSONObject(json);

            validateInstanceConfiguration(
                    instance,
                    instanceName
            );

            return instance;
        }

        String instancesJson = prefs.getString(
                "instances_json",
                "[]"
        );

        JSONArray instances = new JSONArray(instancesJson);

        for (int i = 0; i < instances.length(); i++) {

            JSONObject item = instances.optJSONObject(i);

            if (item == null) {
                continue;
            }

            String savedName = item.optString(
                    "name",
                    ""
            ).trim();

            if (instanceName.equals(savedName)) {

                JSONObject restored =
                        new JSONObject(item.toString());

                validateInstanceConfiguration(
                        restored,
                        instanceName
                );

                prefs.edit()
                        .putString(key, restored.toString())
                        .apply();

                return restored;
            }
        }

        throw new Exception(
                "Instance configuration not found.\n"
                        + "Instance: " + instanceName
                        + "\nPreference key: " + key
        );
    }

   private void validateInstanceConfiguration(
        JSONObject instance,
        String instanceName) throws Exception {

    String type = instance.optString(
            "type",
            requestedInstanceType == null
                    ? "Vanilla"
                    : requestedInstanceType
    ).trim();

    String normalizedType = type.toLowerCase(Locale.ROOT)
            .replace('_', ' ')
            .replace('-', ' ');

    String storedVersion = instance.optString(
            "version",
            ""
    ).trim();

    String baseVersion = instance.optString(
            "instance_version",
            ""
    ).trim();

    String requestedVersion =
            requestedMinecraftVersion == null
                    ? ""
                    : requestedMinecraftVersion.trim();

    boolean isFabric =
            normalizedType.equals("fabric")
                    || normalizedType.equals("legacy fabric")
                    || storedVersion.startsWith("fabric-loader-")
                    || storedVersion.startsWith("legacyfabric-loader-")
                    || requestedVersion.startsWith("fabric-loader-")
                    || requestedVersion.startsWith("legacyfabric-loader-");

    boolean isForgeLike =
            normalizedType.equals("forge")
                    || normalizedType.equals("neoforge")
                    || normalizedType.equals("neo forge")
                    || normalizedType.equals("optifine")
                    || storedVersion.toLowerCase(Locale.ROOT).contains("-forge-")
                    || storedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                    || storedVersion.toLowerCase(Locale.ROOT).contains("optifine")
                    || requestedVersion.toLowerCase(Locale.ROOT).contains("-forge-")
                    || requestedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                    || requestedVersion.toLowerCase(Locale.ROOT).contains("optifine");

    boolean hasBaseVersion =
            !baseVersion.isEmpty()
                    || (!requestedVersion.isEmpty()
                    && !requestedVersion.startsWith("fabric-loader-")
                    && !requestedVersion.startsWith("legacyfabric-loader-")
                    && !requestedVersion.toLowerCase(Locale.ROOT).contains("-forge-")
                    && !requestedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                    && !requestedVersion.toLowerCase(Locale.ROOT).contains("optifine"));

    boolean hasProfile =
            storedVersion.startsWith("fabric-loader-")
                    || storedVersion.startsWith("legacyfabric-loader-")
                    || storedVersion.startsWith("quilt-loader-")
                    || requestedVersion.startsWith("fabric-loader-")
                    || requestedVersion.startsWith("legacyfabric-loader-")
                    || requestedVersion.startsWith("quilt-loader-")
                    || storedVersion.toLowerCase(Locale.ROOT).contains("-forge-")
                    || storedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                    || storedVersion.toLowerCase(Locale.ROOT).contains("optifine")
                    || requestedVersion.toLowerCase(Locale.ROOT).contains("-forge-")
                    || requestedVersion.toLowerCase(Locale.ROOT).contains("neoforge")
                    || requestedVersion.toLowerCase(Locale.ROOT).contains("optifine");

    if (isFabric && (!hasBaseVersion || !hasProfile)) {
        throw new Exception(
                "Fabric instance configuration is incomplete.\n"
                        + "Minecraft base version: "
                        + (hasBaseVersion ? "Available" : "Missing")
                        + "\nFabric profile ID: "
                        + (hasProfile ? "Available" : "Missing")
                        + "\nInstance: " + instanceName
        );
    }

    if (isForgeLike && (!hasBaseVersion || !hasProfile)) {
        throw new Exception(
                type + " instance configuration is incomplete.\n"
                        + "Minecraft base version: "
                        + (hasBaseVersion ? "Available" : "Missing")
                        + "\nLoader profile ID: "
                        + (hasProfile ? "Available" : "Missing")
                        + "\nInstance: " + instanceName
        );
    }
}

    // =========================================================
    // METADATA MERGING
    // =========================================================

    private JSONObject mergeMetadata(
            JSONObject vanilla,
            JSONObject profile) throws Exception {

        JSONObject merged =
                new JSONObject(vanilla.toString());

        String mainClass = profile.optString(
                "mainClass",
                ""
        );

        if (!mainClass.trim().isEmpty()) {
            merged.put("mainClass", mainClass);
        }

        merged.put(
                "id",
                profile.optString(
                        "id",
                        vanilla.optString("id", "unknown")
                )
        );

        merged.put(
                "inheritsFrom",
                profile.optString(
                        "inheritsFrom",
                        vanilla.optString("id", "")
                )
        );

        JSONArray libraries =
                merged.optJSONArray("libraries");

        if (libraries == null) {
            libraries = new JSONArray();
        }

        JSONArray profileLibraries =
                profile.optJSONArray("libraries");

        if (profileLibraries != null) {
            for (int i = 0; i < profileLibraries.length(); i++) {
                JSONObject library = profileLibraries.optJSONObject(i);
                if (library == null) continue;

                String name = library.optString("name", "").trim();
                int existingIndex = -1;

                if (!name.isEmpty()) {
                    for (int j = 0; j < libraries.length(); j++) {
                        JSONObject baseLibrary = libraries.optJSONObject(j);
                        if (baseLibrary != null
                                && name.equals(baseLibrary.optString("name", "").trim())) {
                            existingIndex = j;
                            break;
                        }
                    }
                }

                // Loader metadata has precedence over the base profile when
                // it declares the same Maven coordinate.
                if (existingIndex >= 0) {
                    libraries.put(existingIndex, library);
                } else {
                    libraries.put(library);
                }
            }
        }

        merged.put("libraries", libraries);

        JSONObject vanillaArguments =
                merged.optJSONObject("arguments");

        JSONObject profileArguments =
                profile.optJSONObject("arguments");

        if (profileArguments != null) {

            if (vanillaArguments == null) {
                vanillaArguments = new JSONObject();
            }

            vanillaArguments.put(
                    "game",
                    mergeArgumentArrays(
                            vanillaArguments.optJSONArray("game"),
                            profileArguments.optJSONArray("game")
                    )
            );

            vanillaArguments.put(
                    "jvm",
                    mergeArgumentArrays(
                            vanillaArguments.optJSONArray("jvm"),
                            profileArguments.optJSONArray("jvm")
                    )
            );

            merged.put("arguments", vanillaArguments);
        }

        String legacyArguments =
                profile.optString(
                        "minecraftArguments",
                        ""
                );

        if (!legacyArguments.trim().isEmpty()) {

            merged.put(
                    "minecraftArguments",
                    legacyArguments
            );

            /*
             * Older Forge-family profiles use minecraftArguments.
             * MinecraftGameArgs prefers arguments.game whenever it
             * exists, so leaving the inherited vanilla array here
             * would silently discard the loader's legacy arguments.
             * Keep modern JVM arguments, but let the legacy game
             * argument parser handle the loader profile.
             */
            JSONObject mergedArguments =
                    merged.optJSONObject("arguments");

            if (mergedArguments != null) {
                mergedArguments.remove("game");
                if (mergedArguments.length() == 0) {
                    merged.remove("arguments");
                }
            }
        }

        return merged;
    }

    private JSONArray mergeArgumentArrays(
            JSONArray base,
            JSONArray additions) {

        JSONArray result = new JSONArray();

        if (base != null) {

            for (int i = 0; i < base.length(); i++) {
                result.put(base.opt(i));
            }
        }

        if (additions != null) {

            for (int i = 0; i < additions.length(); i++) {
                result.put(additions.opt(i));
            }
        }

        return result;
    }

    // =========================================================
    // FILE MANAGEMENT
    // =========================================================

    private File writeLaunchMetadata(
            File gameDirectory,
            JSONObject metadata,
            String versionId) throws Exception {

        File directory = new File(
                new File(gameDirectory, "sj_launch_metadata"),
                versionId
        );

        if (!directory.isDirectory()
                && !directory.mkdirs()) {

            throw new Exception(
                    "Could not create launch metadata directory:\n"
                            + directory.getAbsolutePath()
            );
        }

        File file = new File(
                directory,
                versionId + ".json"
        );

        writeJsonFile(metadata, file);

        return file;
    }

    private void writeJsonFile(
            JSONObject json,
            File file) throws Exception {

        File parent = file.getParentFile();

        if (parent != null
                && !parent.isDirectory()
                && !parent.mkdirs()) {

            throw new Exception(
                    "Could not create directory:\n"
                            + parent.getAbsolutePath()
            );
        }

        try (FileOutputStream output =
                     new FileOutputStream(file)) {

            output.write(
                    json.toString(2).getBytes(
                            StandardCharsets.UTF_8
                    )
            );

            output.flush();
            output.getFD().sync();
        }
    }

    private JSONObject readJson(File file) throws Exception {

        StringBuilder body = new StringBuilder();

        try (BufferedReader reader =
                     new BufferedReader(
                             new InputStreamReader(
                                     new FileInputStream(file),
                                     StandardCharsets.UTF_8
                             )
                     )) {

            String line;

            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        }

        return new JSONObject(body.toString());
    }

    // =========================================================
    // VERSION MANIFEST
    // =========================================================

    private String resolveVersionId(
            JSONObject manifest,
            String selectedVersion) throws Exception {

        JSONObject latest =
                manifest.optJSONObject("latest");

        if ("Latest release".equalsIgnoreCase(
                selectedVersion.trim())) {

            if (latest == null) {

                throw new Exception(
                        "Mojang manifest has no latest information."
                );
            }

            String release = latest.optString(
                    "release",
                    ""
            );

            if (release.trim().isEmpty()) {

                throw new Exception(
                        "Latest release ID is missing."
                );
            }

            return release;
        }

        JSONArray versions =
                manifest.optJSONArray("versions");

        if (versions != null) {

            for (int i = 0; i < versions.length(); i++) {

                JSONObject item =
                        versions.optJSONObject(i);

                if (item != null
                        && selectedVersion.equals(
                        item.optString("id", "")
                )) {

                    return selectedVersion;
                }
            }
        }

        throw new Exception(
                "Minecraft version not found: "
                        + selectedVersion
        );
    }

    private String findVersionUrl(
            JSONObject manifest,
            String versionId) throws Exception {

        JSONArray versions =
                manifest.optJSONArray("versions");

        if (versions != null) {

            for (int i = 0; i < versions.length(); i++) {

                JSONObject item =
                        versions.optJSONObject(i);

                if (item != null
                        && versionId.equals(
                        item.optString("id", "")
                )) {

                    String url = item.optString(
                            "url",
                            ""
                    );

                    if (!url.trim().isEmpty()) {
                        return url;
                    }

                    throw new Exception(
                            "Metadata URL missing for " + versionId
                    );
                }
            }
        }

        throw new Exception(
                "Metadata URL not found: " + versionId
        );
    }

    // =========================================================
    // NETWORK
    // =========================================================

    private JSONObject downloadJson(
            String urlString) throws Exception {

        HttpURLConnection connection = null;

        try {

            URL requestUrl = new URL(urlString);
            if (!"https".equalsIgnoreCase(requestUrl.getProtocol())) {
                throw new Exception("Only HTTPS metadata downloads are allowed.");
            }

            connection = (HttpURLConnection)
                    requestUrl.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(60000);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(true);

            connection.setRequestProperty(
                    "User-Agent",
                    "SJLauncher/1.0"
            );

            int status = connection.getResponseCode();

            if (!"https".equalsIgnoreCase(connection.getURL().getProtocol())) {
                throw new Exception("Metadata download redirected away from HTTPS.");
            }

            if (status < 200 || status >= 300) {

                throw new Exception(
                        "HTTP " + status
                                + " while downloading:\n"
                                + urlString
                );
            }

            StringBuilder body = new StringBuilder();

            try (InputStream input =
                         connection.getInputStream();

                 BufferedReader reader =
                         new BufferedReader(
                                 new InputStreamReader(
                                         input,
                                         StandardCharsets.UTF_8
                                 )
                         )) {

                String line;

                while ((line = reader.readLine()) != null) {
                    body.append(line);
                    if (body.length() > 10 * 1024 * 1024) {
                        throw new Exception("Minecraft metadata response is too large.");
                    }
                }
            }

            return new JSONObject(body.toString());

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    // =========================================================
    // ERROR HANDLING
    // =========================================================

    private String getFullStackTrace(
            Throwable throwable) {

        StringWriter writer = new StringWriter();

        try (PrintWriter printer =
                     new PrintWriter(writer)) {

            throwable.printStackTrace(printer);
        }

        return throwable.getClass().getName()
                + "\n"
                + String.valueOf(throwable.getMessage())
                + "\n\n"
                + writer;
    }

    // =========================================================
    // PROGRESS
    // =========================================================

    private static String formatDownloadBytes(long bytes) {
        if (bytes < 0L) return "unknown";
        if (bytes < 1024L) return bytes + " B";
        double value = bytes;
        String[] units = {"KB", "MB", "GB", "TB"};
        int unit = -1;
        do {
            value /= 1024.0;
            unit++;
        } while (value >= 1024.0 && unit < units.length - 1);
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit]);
    }

    private void updateProgress(
        String stage,
        String message) {

    runOnUiThread(() -> {

        if (activityDestroyed
                || isFinishing()
                || isDestroyed()) {
            return;
        }

        updateDownloadTaskUI(
                stage,
                message,
                true
        );

        showProgress(stage + "\n" + message);
    });
}

    private void updateDownloadTaskUI(
            String stage,
            String details,
            boolean active) {

        if (layoutDownloadTasks == null
                || txtDownloadTasksTitle == null
                || txtDownloadTaskStage == null
                || txtDownloadTaskDetails == null
                || progressDownloadTask == null) {
            return;
        }

        layoutDownloadTasks.setVisibility(View.VISIBLE);

        txtDownloadTasksTitle.setText(
                active
                        ? "Download Tasks · 1 in progress"
                        : "Download Tasks · 0 in progress"
        );

        txtDownloadTaskStage.setText(
                stage == null ? "Working" : stage
        );

        txtDownloadTaskDetails.setText(
                details == null ? "" : details
        );

        progressDownloadTask.setMax(1000);

        if (active) {

            progressDownloadTask.setVisibility(View.VISIBLE);
            progressDownloadTask.setProgress(0);
            progressDownloadTask.setIndeterminate(true);

        } else {

            // An idle or failed task is not a completed download. In particular,
            // nativeLaunch returning does not prove Minecraft reached its title screen.
            progressDownloadTask.setIndeterminate(false);
            progressDownloadTask.setProgress(0);
        }
    }

    private void showProgress(String message) {

    if (activityDestroyed
            || isFinishing()
            || isDestroyed()) {
        return;
    }

    if (launchDialog == null) {
        launchDialog = new MinecraftLaunchDialog(this);
        launchDialog.show();
    }

    launchDialog.setMessage(message);
}

    private void dismissProgress() {

    if (launchDialog != null) {
        launchDialog.dismiss();
        launchDialog = null;
    }
}

    private void setLaunchButtonEnabled(boolean enabled) {

        if (btnLaunch != null) {

            btnLaunch.setEnabled(enabled);
            btnLaunch.setAlpha(enabled ? 1f : 0.5f);
        }
    }

    // =========================================================
    // DIALOGS
    // =========================================================

    private void showError(String message) {

        Log.e(TAG, message);

        if (activityDestroyed
                || isFinishing()
                || isDestroyed()) {
            return;
        }

        if (autoLaunchMode) {

            updateDownloadTaskUI(
                    "Launch failed",
                    message,
                    false
            );
        }

        new AlertDialog.Builder(this)
                .setTitle("Launch Error")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showDetailedError(String details) {

        Log.e(TAG, "Minecraft launch failed:\n" + details);

        if (activityDestroyed
                || isFinishing()
                || isDestroyed()) {
            return;
        }

        TextView errorText = new TextView(this);

        errorText.setText(details);
        errorText.setTextIsSelectable(true);
        errorText.setTextSize(12);
        errorText.setTextColor(Color.WHITE);
        errorText.setPadding(32, 24, 32, 24);

        android.widget.ScrollView scrollView =
                new android.widget.ScrollView(this);

        scrollView.addView(errorText);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Minecraft Launch Error")
                .setView(scrollView)
                .setPositiveButton("OK", null)
                .setNeutralButton("Copy Error", null)
                .create();

        dialog.setOnShowListener(ignored -> {

            Button copyButton =
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL);

            copyButton.setOnClickListener(v -> {

                ClipboardManager clipboard =
                        (ClipboardManager) getSystemService(
                                CLIPBOARD_SERVICE
                        );

                if (clipboard != null) {

                    clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                    "SJ Launcher Error",
                                    details
                            )
                    );

                    Toast.makeText(
                            this,
                            "Error copied",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        });

        dialog.show();
    }

    private void showMessage(String message) {

        if (activityDestroyed
                || isFinishing()
                || isDestroyed()) {
            return;
        }

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    // =========================================================
    // ACTIVITY LIFECYCLE
    // =========================================================

    @Override
    protected void onResume() {
        super.onResume();

        if (gameSurfaceModeActive && customControlsOverlay != null) {
            customControlsOverlay.setControlsEnabled(true);
        }

        if (!autoLaunchMode
                && prefs != null
                && txtLaunchInstance != null) {

            loadInstanceInfo();
        }
    }

    @Override
    protected void onPause() {
        if (customControlsOverlay != null) {
            // Release every held key/mouse input when Android takes focus away.
            customControlsOverlay.setControlsEnabled(false);
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {

        activityDestroyed = true;
        gameSurfaceModeActive = false;
        if (customControlsOverlay != null) {
            customControlsOverlay.setControlsEnabled(false);
        }

        dismissProgress();

        if (executor != null) {
            executor.shutdown();
            executor = null;
        }

        super.onDestroy();
    }
}
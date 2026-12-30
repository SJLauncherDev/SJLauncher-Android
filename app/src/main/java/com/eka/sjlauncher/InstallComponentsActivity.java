package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.os.StatFs;
import android.text.format.Formatter;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class InstallComponentsActivity extends Activity {

    private static final String TAG = "InstallComponents";

    private static final int BLUE =
            Color.rgb(0, 174, 239);

    private static final int TEXT_COLOR =
            Color.rgb(213, 228, 242);

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private TextView titleText;
    private TextView headingText;
    private TextView descriptionText;
    private TextView storageText;
    private TextView readyText;
    private TextView progressText;
    private TextView statusText;

    private ProgressBar progressBar;
    private Button installButton;

    private final List<String> names =
            new ArrayList<>();

    private String deviceAbi;
    private volatile boolean installing = false;

    private int completed = 0;
    private int total = 0;

    private static final String[] COMPONENTS = {
            "Authlib Injector",
            "Caciocavallo",
            "Caciocavallo 17",
            "Launcher Components",
            "LWJGL 3.3.3 / 3.4.1"
    };

    private static final String[] JAVA_RUNTIMES = {
            "Java 8",
            "Java 17",
            "Java 21",
            "Java 25"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_install_components
        );

        initializeViews();

        deviceAbi = detectDeviceAbi();

        buildComponentList();

        updateStorageInfo();

        refreshStatuses();

        showReadyScreen();

        installButton.setOnClickListener(v -> {

            if (installing) {
                return;
            }

            if (completed == total) {
                openMainActivity();
            } else {
                startInstallation();
            }
        });
    }

    private void initializeViews() {

        titleText = findViewById(R.id.title);
        headingText = findViewById(R.id.headingText);
        descriptionText = findViewById(R.id.descriptionText);
        storageText = findViewById(R.id.storageText);
        readyText = findViewById(R.id.readyText);
        progressText = findViewById(R.id.progressText);
        statusText = findViewById(R.id.statusText);

        progressBar = findViewById(R.id.progressBar);
        installButton = findViewById(R.id.installButton);
    }

    private String detectDeviceAbi() {
        try {
            return JavaRuntimeManager.getAndroidAbi();
        } catch (Exception error) {
            Log.e(TAG, "Could not detect Android ABI", error);
            throw new IllegalStateException("Unsupported Android ABI", error);
        }
    }

    private void buildComponentList() {
        names.clear();
        for (String name : COMPONENTS) {
            names.add(name);
        }

        // JNA is installed from the bundled ABI-matching asset for every ABI.
        names.add("JNA");

        // Java 25 x86 is not published by the source repository.
        for (String version : new String[]{"8", "17", "21", "25"}) {
            if (runtimeAssetAvailable(version)) {
                names.add("Java " + version);
            }
        }

        total = names.size();
        progressBar.setMax(Math.max(total, 1));
    }

    private boolean runtimeAssetAvailable(String version) {
        try {
            int major = Integer.parseInt(version);
            JavaRuntimeManager.getRuntimeArchiveForAbi(major, deviceAbi);
            return true;
        } catch (Exception unavailable) {
            Log.i(TAG, "Java " + version + " is unavailable for " + deviceAbi);
            return false;
        }
    }

    private void updateStorageInfo() {

        try {

            StatFs stat = new StatFs(
                    getFilesDir().getAbsolutePath()
            );

            long available = stat.getAvailableBytes();

            String availableText =
                    Formatter.formatFileSize(this, available);

            storageText.setText(
                    "Recommended free space: at least 1 GB\n"
                            + "Available device storage: "
                            + availableText
            );

        } catch (Exception e) {

            storageText.setText(
                    "Recommended free space: at least 1 GB\n"
                            + "Available device storage: Unknown"
            );
        }
    }

    private void showReadyScreen() {

        titleText.setText("SJ Launcher");

        headingText.setText(
                "Install launcher components"
        );

        descriptionText.setText(
                "SJ Launcher needs to install Java runtimes, "
                        + "LWJGL libraries, launcher patches, and "
                        + "other support components before Minecraft "
                        + "can run. This process does not install "
                        + "Minecraft, game files, accounts, worlds, "
                        + "mods, resource packs, or shader packs."
        );

        progressBar.setVisibility(View.GONE);
        progressText.setVisibility(View.GONE);

        StringBuilder list = new StringBuilder();

        list.append("Ready to install:\n");

        for (String name : names) {

            if (!isInstalled(name)) {
                list.append("\u2022 ")
                        .append(name)
                        .append('\n');
            }
        }

        if (completed == total) {

            list = new StringBuilder(
                    "All launcher components are installed."
            );
        }

        readyText.setText(list.toString());
        readyText.setVisibility(View.VISIBLE);

        statusText.setVisibility(View.VISIBLE);

        statusText.setText(
                completed + " / " + total
                        + " launcher components installed."
        );

        installButton.setEnabled(true);

        installButton.setText(
                completed == total
                        ? "Continue"
                        : "Install Components"
        );

        installButton.setBackgroundTintList(
                ColorStateList.valueOf(BLUE)
        );

        installButton.setTextColor(Color.WHITE);
    }

    private void showInstallingScreen() {

        titleText.setText("SJ Launcher");

        headingText.setText(
                "Installing launcher components"
        );

        descriptionText.setText(
                "Keep SJ Launcher open while it installs each "
                        + "item once. If an item fails, check the "
                        + "installation log before retrying."
        );

        readyText.setVisibility(View.GONE);

        progressBar.setVisibility(View.VISIBLE);
        progressText.setVisibility(View.VISIBLE);
        statusText.setVisibility(View.VISIBLE);

        progressBar.setMax(Math.max(total, 1));
        progressBar.setProgress(completed);

        progressText.setText(
                completed + " / " + total
                        + " components installed"
        );

        installButton.setEnabled(false);
        installButton.setText("Installing...");

        installButton.setBackgroundTintList(
                ColorStateList.valueOf(
                        Color.rgb(25, 54, 76)
                )
        );

        installButton.setTextColor(TEXT_COLOR);
    }

    private void refreshStatuses() {

        completed = 0;

        for (String name : names) {

            if (isInstalled(name)) {
                completed++;
            }
        }

        progressBar.setMax(Math.max(total, 1));
        progressBar.setProgress(completed);

        progressText.setText(
                completed + " / " + total
                        + " components installed"
        );
    }

    /*
     * Shows the currently running installation stage.
     * Must be called on the main thread.
     */
    private void showCurrentInstallation(String message) {

        statusText.setVisibility(View.VISIBLE);
        statusText.setText(message);

        refreshStatuses();

        progressBar.setProgress(completed);
    }

    private boolean isInstalled(String name) {
        File components = new File(getFilesDir(), "components");

        switch (name) {
            case "Authlib Injector":
                return exists(new File(components, "auth_libs"),
                        "authlib-injector.jar", "nide8auth.jar");

            case "Caciocavallo":
                return exists(new File(components, "caciocavallo"),
                        "cacio-androidnw-1.10-SNAPSHOT.jar",
                        "cacio-shared-1.10-SNAPSHOT.jar", "ResConfHack.jar");

            case "Caciocavallo 17":
                return exists(new File(components, "caciocavallo17"),
                        "cacio-agent.jar", "cacio-shared-1.19.1-SNAPSHOT.jar",
                        "cacio-tta-1.19.1-SNAPSHOT.jar");

            case "Launcher Components":
                return exists(new File(components, "launcher"),
                        "HMCLTransformerDiscoveryService-1.0.jar",
                        "MioLaunchWrapper.jar", "MioLibPatcher.jar",
                        "forge_installer.jar");

            case "LWJGL 3.3.3 / 3.4.1":
                // Check every bundled LWJGL JAR, not only the two core
                // files. A partial extraction must remain retryable.
                return exists(new File(components, "lwjgl3/3.3.3"),
                        "lwjgl.jar",
                        "lwjgl-3.3.3-merged-modules.jar",
                        "lwjgl-freetype.jar",
                        "lwjgl-lwjglx.jar",
                        "lwjgl-nanovg.jar",
                        "lwjgl-openal.jar",
                        "lwjgl-shaderc.jar",
                        "lwjgl-spvc.jar",
                        "lwjgl-stb.jar",
                        "lwjgl-tinyfd.jar",
                        "lwjgl-vma.jar",
                        "lwjgl-vulkan.jar")
                        && exists(new File(components, "lwjgl3/3.4.1"),
                        "lwjgl.jar",
                        "lwjgl-3.4.1-merged-modules.jar",
                        "lwjgl-freetype.jar",
                        "lwjgl-lwjglx.jar",
                        "lwjgl-nanovg.jar",
                        "lwjgl-openal.jar",
                        "lwjgl-shaderc.jar",
                        "lwjgl-spng.jar",
                        "lwjgl-spvc.jar",
                        "lwjgl-stb.jar",
                        "lwjgl-tinyfd.jar",
                        "lwjgl-vma.jar",
                        "lwjgl-vulkan.jar");

            case "JNA":
                File jna = new File(getFilesDir(), "runtimes/jna");
                for (String version : new String[]{
                        "5.13.0", "5.14.0", "5.15.0", "5.16.0",
                        "5.17.0", "5.18.0", "5.19.1"}) {
                    File abiDirectory = new File(jna,
                            version + "/natives/" + deviceAbi);
                    if (RuntimeCompat.findRuntimeLibrary(
                            abiDirectory, "libjnidispatch.so") == null) {
                        return false;
                    }
                }
                return true;

            case "Java 8":
                return runtimeValid("8");
            case "Java 17":
                return runtimeValid("17");
            case "Java 21":
                return runtimeValid("21");
            case "Java 25":
                return runtimeValid("25");
            default:
                return false;
        }
    }

    private boolean exists(File dir, String... files) {

        if (!dir.isDirectory()) {
            return false;
        }

        for (String name : files) {

            File file = new File(dir, name);

            if (!file.isFile() || file.length() <= 0) {
                return false;
            }
        }

        return true;
    }

    private boolean containsJnaLibrary(File dir) {

        if (dir == null || !dir.isDirectory()) {
            return false;
        }

        File[] files = dir.listFiles();

        if (files == null) {
            return false;
        }

        for (File file : files) {

            if (file.isFile()
                    && "libjnidispatch.so".equals(file.getName())
                    && file.length() > 0) {

                return true;
            }

            if (file.isDirectory()
                    && containsJnaLibrary(file)) {

                return true;
            }
        }

        return false;
    }

    private boolean runtimeValid(String version) {

        File runtime = JavaRuntimeManager.findRuntimeHome(
                getApplicationContext(),
                version
        );

        return JavaRuntimeManager.isUsableRuntimeHome(
                runtime
        );
    }

    private boolean needsComponentInstallation() {

        for (String name : COMPONENTS) {

            if (!isInstalled(name)) {
                return true;
            }
        }

        return !isInstalled("JNA");
    }

    private void startInstallation() {

        if (installing) {
            return;
        }

        installing = true;

        showInstallingScreen();

        statusText.setText(
                "Preparing installation..."
        );

        new Thread(() -> {

            try {

                /*
                 * Install launcher components and JNA.
                 *
                 * SJComponentInstaller currently runs as
                 * one installation operation.
                 */
                if (needsComponentInstallation()) {

                    handler.post(() -> {

                        showCurrentInstallation(
                                "Currently installing: Launcher Components..."
                        );
                    });

                    SJComponentInstaller.install(
                            getApplicationContext()
                    );

                    handler.post(() -> {

                        refreshStatuses();

                        statusText.setText(
                                "Launcher components installation finished."
                        );
                    });
                }

                /*
                 * Install Java runtimes one by one.
                 */
                for (String version : new String[]{
                        "8", "17", "21", "25"
                }) {
                    if (!runtimeAssetAvailable(version)) {
                        continue;
                    }

                    if (runtimeValid(version)) {
                        continue;
                    }

                    final String current = version;

                    handler.post(() -> {

                        showCurrentInstallation(
                                "Currently installing: Java "
                                        + current + " runtime..."
                        );
                    });

                    JavaRuntimeManager.installRuntime(
                            getApplicationContext(),
                            version
                    );

                    if (!runtimeValid(version)) {

                        throw new IllegalStateException(
                                "Java " + version
                                        + " runtime validation failed."
                        );
                    }

                    handler.post(() -> {

                        refreshStatuses();

                        statusText.setText(
                                "Java " + current + " installed."
                        );
                    });
                }

                handler.post(() -> {

                    refreshStatuses();

                    installing = false;

                    showReadyScreen();

                    if (completed == total) {

                        statusText.setText(
                                "All components installed successfully."
                        );

                    } else {

                        statusText.setText(
                                "Some components are still missing."
                        );
                    }
                });

            } catch (Exception e) {

                Log.e(TAG, "Installation failed", e);

                handler.post(() -> {

                    refreshStatuses();

                    installing = false;

                    showReadyScreen();

                    statusText.setText(
                            "Installation failed: "
                                    + (e.getMessage() == null
                                    ? "Unknown error"
                                    : e.getMessage())
                    );

                    installButton.setText(
                            "Retry Installation"
                    );

                    Toast.makeText(
                            InstallComponentsActivity.this,
                            "Installation failed. Check the log.",
                            Toast.LENGTH_LONG
                    ).show();
                });
            }

        }).start();
    }

    private void openMainActivity() {

        getSharedPreferences(
                "SJLauncher",
                MODE_PRIVATE
        ).edit()
                .putBoolean(
                        "components_installation_complete",
                        true
                )
                .apply();

        Intent intent = new Intent(
                this,
                MainActivity.class
        );

        startActivity(intent);
        finish();
    }
}
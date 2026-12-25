package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VersionSelectActivity extends Activity {

    private static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private final String[] categories = {
            "Installed",
            "Release",
            "Snapshot",
            "April Fool",
            "Old-beta",
            "Old-alpha"
    };

    private final ArrayList<String> releaseVersions = new ArrayList<>();
    private final ArrayList<String> snapshotVersions = new ArrayList<>();
    private final ArrayList<String> aprilFoolVersions = new ArrayList<>();
    private final ArrayList<String> oldBetaVersions = new ArrayList<>();
    private final ArrayList<String> oldAlphaVersions = new ArrayList<>();

    private boolean loading = false;
    private AlertDialog loadingDialog;
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadVersionManifest();
    }

    private void loadVersionManifest() {
        if (loading) {
            return;
        }

        loading = true;
        showLoading();

        executor = Executors.newSingleThreadExecutor();

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(MANIFEST_URL);

                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setUseCaches(false);

                int responseCode = connection.getResponseCode();

                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw new Exception("HTTP " + responseCode);
                }

                StringBuilder result = new StringBuilder();

                try (InputStream inputStream = connection.getInputStream();
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(
                                     inputStream,
                                     StandardCharsets.UTF_8
                             )
                     )) {

                    String line;

                    while ((line = reader.readLine()) != null) {
                        result.append(line);
                    }
                }

                parseManifest(result.toString());

                runOnUiThread(() -> {
                    loading = false;
                    dismissLoading();

                    if (!isFinishing() && !isDestroyed()) {
                        showCategoryDialog();
                    }
                });

            } catch (Exception e) {
                final String error = e.getMessage();

                runOnUiThread(() -> {
                    loading = false;
                    dismissLoading();

                    if (!isFinishing() && !isDestroyed()) {
                        showErrorDialog(
                                "Unable to load Minecraft versions."
                                        + "\n\nCheck your internet connection."
                                        + (error != null
                                        ? "\n\nDetails: " + error
                                        : "")
                        );
                    }
                });

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }

                if (executor != null) {
                    executor.shutdown();
                    executor = null;
                }
            }
        });
    }

    private void parseManifest(String json) throws Exception {
        releaseVersions.clear();
        snapshotVersions.clear();
        aprilFoolVersions.clear();
        oldBetaVersions.clear();
        oldAlphaVersions.clear();

        JSONObject root = new JSONObject(json);
        JSONArray versions = root.getJSONArray("versions");

        for (int i = 0; i < versions.length(); i++) {
            JSONObject version = versions.getJSONObject(i);

            String id = version.optString("id", "");
            String type = version.optString("type", "");
            String releaseTime = version.optString("releaseTime", "");

            if (id.trim().isEmpty()) {
                continue;
            }

            if ("old_beta".equals(type)) {
                oldBetaVersions.add(id);

            } else if ("old_alpha".equals(type)) {
                oldAlphaVersions.add(id);

            } else if ("release".equals(type)) {
                if (isAprilFoolVersion(id, releaseTime)) {
                    aprilFoolVersions.add(id);
                } else {
                    releaseVersions.add(id);
                }

            } else if ("snapshot".equals(type)) {
                if (isAprilFoolVersion(id, releaseTime)) {
                    aprilFoolVersions.add(id);
                } else {
                    snapshotVersions.add(id);
                }
            }
        }
    }

    private boolean isAprilFoolVersion(String id, String releaseTime) {
        String lower = id.toLowerCase(java.util.Locale.ROOT);

        if (lower.contains("infinite")
                || lower.contains("potato")
                || lower.contains("craftmine")
                || lower.contains("oneblockatatime")
                || lower.contains("vote_update")
                || lower.contains("trickytrial")) {
            return true;
        }

        /*
         * Fallback classification using April 1 release dates.
         * This is a heuristic; it may classify an ordinary release
         * dated April 1 as an April Fool version.
         */
        if (releaseTime != null && releaseTime.length() >= 10) {
            String month = releaseTime.substring(5, 7);
            String day = releaseTime.substring(8, 10);

            return "04".equals(month) && "01".equals(day);
        }

        return false;
    }

    private void showCategoryDialog() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Version Select");

        builder.setItems(categories, (dialog, which) -> {
            String category = categories[which];

            switch (category) {
                case "Installed":
                    showVersions("Installed", getInstalledVersions());
                    break;

                case "Release":
                    showVersions("Release", releaseVersions);
                    break;

                case "Snapshot":
                    showVersions("Snapshot", snapshotVersions);
                    break;

                case "April Fool":
                    showVersions("April Fool", aprilFoolVersions);
                    break;

                case "Old-beta":
                    showVersions("Old-beta", oldBetaVersions);
                    break;

                case "Old-alpha":
                    showVersions("Old-alpha", oldAlphaVersions);
                    break;
            }
        });

        builder.setNegativeButton("CANCEL", (dialog, which) -> finish());
        builder.show();
    }

    private void showVersions(String title, List<String> versions) {
        if (versions == null || versions.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage("No versions found.")
                    .setPositiveButton("OK", null)
                    .setNegativeButton("BACK", (dialog, which) ->
                            showCategoryDialog())
                    .show();

            return;
        }

        String[] versionArray = versions.toArray(new String[0]);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(title);

        builder.setItems(versionArray, (dialog, which) -> {
            String selectedVersion = versionArray[which];

            Intent result = new Intent();
            result.putExtra("selected_version", selectedVersion);

            setResult(Activity.RESULT_OK, result);
            finish();
        });

        builder.setNegativeButton("BACK", (dialog, which) ->
                showCategoryDialog());

        builder.show();
    }

    private ArrayList<String> getInstalledVersions() {
        /*
         * TODO: Connect this to SJ Launcher's actual instance directory.
         * Returning an empty list prevents a placeholder text from
         * accidentally being selected as a Minecraft version.
         */
        return new ArrayList<>();
    }

    private void showLoading() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);

        int padding = dp(24);
        layout.setPadding(padding, padding, padding, padding);

        TextView text = new TextView(this);
        text.setText("Loading Minecraft versions...");
        text.setTextSize(16);

        layout.addView(text);

        loadingDialog = new AlertDialog.Builder(this)
                .setView(layout)
                .setCancelable(false)
                .create();

        loadingDialog.show();
    }

    private void dismissLoading() {
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }

        loadingDialog = null;
    }

    private void showErrorDialog(String message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Version Select")
                .setMessage(message)
                .setPositiveButton("RETRY", (dialog, which) ->
                        loadVersionManifest())
                .setNegativeButton("CANCEL", (dialog, which) ->
                        finish())
                .show();
    }

    private int dp(int value) {
        float density = getResources()
                .getDisplayMetrics()
                .density;

        return (int) (value * density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        dismissLoading();

        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }

        super.onDestroy();
    }
}

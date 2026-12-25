package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FabricInstallActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        if (btnAddAccount != null) AccountDisplayHelper.bind(btnAddAccount, this);
    }


    private Spinner fabricGameVersionSpinner;
    private Spinner fabricLoaderVersionSpinner;

    private CheckBox fabricOnlyStableCheckbox;

    private ProgressBar fabricProgressBar;

    private TextView fabricRetryText;
    private TextView btnFabricHome;

    private Button fabricRetryButton;
    private Button fabricInstallButton;
    private Button btnAddAccount;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final ArrayList<FabricVersion> gameVersions =
            new ArrayList<>();

    private final ArrayList<FabricVersion> loaderVersions =
            new ArrayList<>();

    private ArrayAdapter<FabricVersion> gameAdapter;
    private ArrayAdapter<FabricVersion> loaderAdapter;

    private boolean gameSpinnerReady = false;
    private int gameRequestId = 0;
    private int loaderRequestId = 0;

    private String selectedGameVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fabric_install);

        fabricGameVersionSpinner =
                findViewById(R.id.fabricGameVersionSpinner);

        fabricLoaderVersionSpinner =
                findViewById(R.id.fabricLoaderVersionSpinner);

        fabricOnlyStableCheckbox =
                findViewById(R.id.fabricOnlyStableCheckbox);

        fabricProgressBar =
                findViewById(R.id.fabricProgressBar);

        fabricRetryText =
                findViewById(R.id.fabricRetryText);

        fabricRetryButton =
                findViewById(R.id.fabricRetryButton);

        fabricInstallButton =
                findViewById(R.id.fabricInstallButton);

        btnFabricHome =
                findViewById(R.id.btnFabricHome);

        btnAddAccount =
                findViewById(R.id.btnAddAccount);
        AccountDisplayHelper.bind(btnAddAccount, this);

        // Add Account - unchanged
        btnAddAccount.setOnClickListener(v ->
                startActivity(new Intent(
                        FabricInstallActivity.this,
                        AddAccountActivity.class
                ))
        );

        // Game Version Spinner
        gameAdapter = new ArrayAdapter<>(
                this,
                R.layout.sj_spinner_item,
                android.R.id.text1,
                gameVersions
        );

        gameAdapter.setDropDownViewResource(
                R.layout.sj_spinner_dropdown_item
        );

        fabricGameVersionSpinner.setAdapter(gameAdapter);

        // Fabric Loader Spinner
        loaderAdapter = new ArrayAdapter<>(
                this,
                R.layout.sj_spinner_item,
                android.R.id.text1,
                loaderVersions
        );

        loaderAdapter.setDropDownViewResource(
                R.layout.sj_spinner_dropdown_item
        );

        fabricLoaderVersionSpinner.setAdapter(loaderAdapter);

        // Game Version Selection
        fabricGameVersionSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        if (!gameSpinnerReady
                                || position < 0
                                || position >= gameVersions.size()) {
                            return;
                        }

                        selectedGameVersion =
                                gameVersions.get(position).version;

                        loadLoaderVersions(selectedGameVersion);
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                }
        );

        // Stable Versions Filter
        fabricOnlyStableCheckbox.setOnCheckedChangeListener(
                (button, checked) -> loadGameVersions()
        );

        // Retry
        fabricRetryButton.setOnClickListener(
                v -> loadGameVersions()
        );

        // Install Fabric
        fabricInstallButton.setOnClickListener(v -> {

            if (selectedGameVersion == null
                    || fabricLoaderVersionSpinner.getSelectedItem()
                    == null) {

                Toast.makeText(
                        this,
                        "Select Game and Loader Version",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            FabricVersion loader = (FabricVersion)
                    fabricLoaderVersionSpinner.getSelectedItem();

            installFabricProfile(
                    selectedGameVersion,
                    loader.version
            );
        });

        // Home
        btnFabricHome.setOnClickListener(v -> finish());

        // Load Versions
        loadGameVersions();
    }

    // =====================================
    // LOAD GAME VERSIONS
    // =====================================

    private void loadGameVersions() {

        final int requestId = ++gameRequestId;
        final boolean stableOnly =
                fabricOnlyStableCheckbox.isChecked();

        runOnUiThread(() -> {

            gameSpinnerReady = false;

            fabricProgressBar.setVisibility(View.VISIBLE);
            fabricRetryText.setVisibility(View.GONE);
            fabricRetryButton.setVisibility(View.GONE);

            fabricInstallButton.setEnabled(false);
        });

        executor.execute(() -> {

            try {

                String json = downloadText(
                        "https://meta.fabricmc.net/v2/versions/game"
                );

                ArrayList<FabricVersion> result =
                        parseVersions(json, stableOnly);

                runOnUiThread(() -> {
                    if (requestId != gameRequestId
                            || isFinishing() || isDestroyed()) {
                        return;
                    }

                    gameVersions.clear();
                    gameVersions.addAll(result);

                    gameAdapter.notifyDataSetChanged();

                    fabricProgressBar.setVisibility(View.GONE);

                    if (gameVersions.isEmpty()) {

                        selectedGameVersion = null;

                        loaderVersions.clear();
                        loaderAdapter.notifyDataSetChanged();

                        showRetry("No game versions found.");

                        return;
                    }

                    gameSpinnerReady = true;

                    fabricGameVersionSpinner.setSelection(0);
                });

            } catch (Exception e) {

                runOnUiThread(() -> {
                    if (requestId != gameRequestId
                            || isFinishing() || isDestroyed()) {
                        return;
                    }

                    fabricProgressBar.setVisibility(View.GONE);

                    showRetry(
                            "Unable to load game versions: "
                                    + e.getMessage()
                    );
                });
            }
        });
    }

    // =====================================
    // PARSE GAME VERSIONS
    // =====================================

    private ArrayList<FabricVersion> parseVersions(
            String json,
            boolean stableOnly) throws Exception {

        ArrayList<FabricVersion> result =
                new ArrayList<>();

        JSONArray array = new JSONArray(json);

        for (int i = 0; i < array.length(); i++) {

            JSONObject object = array.getJSONObject(i);

            String version =
                    object.optString("version", "");

            boolean stable =
                    object.optBoolean("stable", false);

            if (version.isEmpty()) continue;

            if (stableOnly && !stable) continue;

            result.add(
                    new FabricVersion(version, stable)
            );
        }

        return result;
    }

    // =====================================
    // LOAD FABRIC LOADER VERSIONS
    // =====================================

    private void loadLoaderVersions(String gameVersion) {

        if (gameVersion == null || gameVersion.isEmpty()) {
            return;
        }

        final int requestId = ++loaderRequestId;
        final boolean stableOnly =
                fabricOnlyStableCheckbox.isChecked();

        runOnUiThread(() -> {

            fabricProgressBar.setVisibility(View.VISIBLE);
            fabricRetryText.setVisibility(View.GONE);
            fabricRetryButton.setVisibility(View.GONE);

            fabricInstallButton.setEnabled(false);
        });

        executor.execute(() -> {

            try {
                String game = URLEncoder.encode(
                        gameVersion,
                        StandardCharsets.UTF_8.name()
                );

                String json = downloadText(
                        "https://meta.fabricmc.net/v2/versions/loader/"
                                + game
                );

                ArrayList<FabricVersion> result =
                        parseLoaderVersions(json, stableOnly);

                runOnUiThread(() -> {
                    if (requestId != loaderRequestId
                            || isFinishing() || isDestroyed()) {
                        return;
                    }

                    loaderVersions.clear();
                    loaderVersions.addAll(result);

                    loaderAdapter.notifyDataSetChanged();

                    fabricProgressBar.setVisibility(View.GONE);

                    if (loaderVersions.isEmpty()) {

                        showRetry(
                                "No Fabric loader versions found."
                        );

                        return;
                    }

                    fabricLoaderVersionSpinner.setSelection(0);

                    fabricInstallButton.setEnabled(true);
                });

            } catch (Exception e) {

                runOnUiThread(() -> {
                    if (requestId != loaderRequestId
                            || isFinishing() || isDestroyed()) {
                        return;
                    }

                    fabricProgressBar.setVisibility(View.GONE);

                    showRetry(
                            "Unable to load Fabric loaders: "
                                    + e.getMessage()
                    );
                });
            }
        });
    }

    // =====================================
    // PARSE LOADER VERSIONS
    // =====================================

    private ArrayList<FabricVersion> parseLoaderVersions(
            String json,
            boolean stableOnly) throws Exception {

        ArrayList<FabricVersion> result =
                new ArrayList<>();

        JSONArray array = new JSONArray(json);

        for (int i = 0; i < array.length(); i++) {

            JSONObject item = array.getJSONObject(i);

            JSONObject loader =
                    item.optJSONObject("loader");

            if (loader == null) continue;

            String version =
                    loader.optString("version", "");

            boolean stable =
                    loader.optBoolean("stable", false);

            if (version.isEmpty()) continue;

            if (stableOnly && !stable) continue;

            result.add(
                    new FabricVersion(version, stable)
            );
        }

        return result;
    }

    // =====================================
    // INSTALL FABRIC PROFILE
    // =====================================

    private void installFabricProfile(
            String gameVersion,
            String loaderVersion) {

        fabricInstallButton.setEnabled(false);

        fabricProgressBar.setVisibility(View.VISIBLE);

        fabricRetryText.setVisibility(View.GONE);
        fabricRetryButton.setVisibility(View.GONE);

        executor.execute(() -> {

            try {
                com.eka.sjlauncher.core.SJHybridCore.prepareModLoaderBase(
                        this, gameVersion, null);

                String game = URLEncoder.encode(
                        gameVersion,
                        StandardCharsets.UTF_8.name()
                ).replace("+", "%20");

                String loader = URLEncoder.encode(
                        loaderVersion,
                        StandardCharsets.UTF_8.name()
                ).replace("+", "%20");

                String endpoint =
                        "https://meta.fabricmc.net/v2/versions/loader/"
                                + game + "/" + loader + "/profile/json";

                JSONObject profile =
                        new JSONObject(downloadText(endpoint));

                com.eka.sjlauncher.core.SJHybridCore.saveLoaderProfile(
                        this,
                        com.eka.sjlauncher.core.modloader.SJModLoaderModule.Loader.FABRIC,
                        gameVersion,
                        loaderVersion,
                        profile
                );

                runOnUiThread(() -> {

                    fabricProgressBar.setVisibility(View.GONE);

                    Toast.makeText(
                            this,
                            "Fabric profile installed. Base game files will be prepared during launch.",
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                });

            } catch (Exception e) {

                runOnUiThread(() -> {

                    fabricProgressBar.setVisibility(View.GONE);

                    fabricInstallButton.setEnabled(true);

                    showRetry(
                            "Fabric install failed: "
                                    + e.getMessage()
                    );
                });
            }
        });
    }

    // =====================================
    // DOWNLOAD TEXT
    // =====================================

    private String downloadText(
            String urlString) throws Exception {

        HttpURLConnection connection = null;
        try {
            URL current = new URL(urlString);
            if (!"https".equalsIgnoreCase(current.getProtocol())
                    || current.getHost() == null || current.getHost().isEmpty()
                    || current.getUserInfo() != null) {
                throw new java.io.IOException("Only valid HTTPS URLs are allowed.");
            }

            for (int redirects = 0; redirects <= 5; redirects++) {
                if (!"https".equalsIgnoreCase(current.getProtocol())
                        || current.getHost() == null || current.getHost().isEmpty()
                        || current.getUserInfo() != null) {
                    throw new java.io.IOException("Blocked non-HTTPS redirect target.");
                }

                connection = (HttpURLConnection) current.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("User-Agent", "SJLauncher");

                int code = connection.getResponseCode();
                if (code == 301 || code == 302 || code == 303
                        || code == 307 || code == 308) {
                    String location = connection.getHeaderField("Location");
                    connection.disconnect();
                    connection = null;
                    if (location == null || location.trim().isEmpty()) {
                        throw new java.io.IOException("Redirect is missing Location.");
                    }
                    if (redirects == 5) {
                        throw new java.io.IOException("Too many HTTPS redirects.");
                    }
                    current = new URL(current, location.trim());
                    continue;
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new java.io.IOException("HTTP Error: " + code);
                }

                StringBuilder result = new StringBuilder();
                try (InputStream input = connection.getInputStream();
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(input, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) result.append(line);
                }
                return result.toString();
            }
            throw new java.io.IOException("Too many HTTPS redirects.");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
    // =====================================
    // RETRY
    // =====================================

    private void showRetry(String message) {

        fabricRetryText.setText(message);

        fabricRetryText.setVisibility(View.VISIBLE);

        fabricRetryButton.setVisibility(View.VISIBLE);

        fabricInstallButton.setEnabled(false);
    }

    // =====================================
    // DESTROY
    // =====================================

    @Override
    protected void onDestroy() {

        super.onDestroy();

        executor.shutdownNow();
    }
}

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

public class QuiltInstallActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        if (btnAddAccount != null) AccountDisplayHelper.bind(btnAddAccount, this);
    }


    private Spinner gameVersionSpinner;
    private Spinner loaderVersionSpinner;
    private CheckBox onlyStableCheckbox;
    private ProgressBar progressBar;
    private TextView retryText;
    private TextView homeButton;
    private Button retryButton;
    private Button installButton;
    private Button btnAddAccount;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final ArrayList<String> gameVersions =
            new ArrayList<>();

    private final ArrayList<String> loaderVersions =
            new ArrayList<>();

    private ArrayAdapter<String> gameAdapter;
    private ArrayAdapter<String> loaderAdapter;

    private static final String API =
            "https://meta.quiltmc.org/v3";

    private boolean loadingGameVersions = false;
    private int loaderRequestId = 0;

    private String currentGameVersion = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quilt_install);

        gameVersionSpinner =
                findViewById(R.id.quiltGameVersionSpinner);
        loaderVersionSpinner =
                findViewById(R.id.quiltLoaderVersionSpinner);
        onlyStableCheckbox =
                findViewById(R.id.quiltOnlyStableCheckbox);
        progressBar =
                findViewById(R.id.quiltProgressBar);
        retryText =
                findViewById(R.id.quiltRetryText);
        retryButton =
                findViewById(R.id.quiltRetryButton);
        installButton =
                findViewById(R.id.quiltInstallButton);
        homeButton =
                findViewById(R.id.btnQuiltHome);
        btnAddAccount =
                findViewById(R.id.btnAddAccount);
        AccountDisplayHelper.bind(btnAddAccount, this);

        // ADD ACCOUNT
        btnAddAccount.setOnClickListener(v -> {
            startActivity(new Intent(
                    QuiltInstallActivity.this,
                    AddAccountActivity.class
            ));
        });

        // HOME
        homeButton.setOnClickListener(v -> {
            Intent intent = new Intent(
                    QuiltInstallActivity.this,
                    MainActivity.class
            );
            intent.addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
            );
            startActivity(intent);
            finish();
        });

        // GAME VERSION ADAPTER
        gameAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                gameVersions
        );
        gameAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );
        gameVersionSpinner.setAdapter(gameAdapter);

        // LOADER VERSION ADAPTER
        loaderAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                loaderVersions
        );
        loaderAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );
        loaderVersionSpinner.setAdapter(loaderAdapter);

        // GAME VERSION SELECT
        gameVersionSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        if (position >= 0
                                && position < gameVersions.size()) {
                            String selected =
                                    gameVersions.get(position);

                            if (!selected.equals(currentGameVersion)) {
                                currentGameVersion = selected;
                                loadLoaderVersions(selected);
                            }
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                }
        );

        // STABLE CHECKBOX
        onlyStableCheckbox.setOnCheckedChangeListener(
                (buttonView, isChecked) -> {
                    currentGameVersion = "";
                    loaderVersions.clear();
                    loaderAdapter.notifyDataSetChanged();
                    loadGameVersions();
                }
        );

        // RETRY
        retryButton.setOnClickListener(v -> {
            currentGameVersion = "";
            loadGameVersions();
        });

        // INSTALL
        installButton.setOnClickListener(v -> {
            String gameVersion = getSelectedGameVersion();
            String loaderVersion = getSelectedLoaderVersion();

            if (gameVersion == null || loaderVersion == null) {
                Toast.makeText(
                        this,
                        "Select game and loader versions",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            installQuiltProfile(gameVersion, loaderVersion);
        });

        loadGameVersions();
    }

    private void installQuiltProfile(
            String gameVersion,
            String loaderVersion) {

        if (isFinishing() || isDestroyed()) return;

        installButton.setEnabled(false);
        showLoading(true);
        hideError();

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

                String endpoint = API + "/versions/loader/"
                        + game + "/" + loader + "/profile/json";

                JSONObject profile = new JSONObject(downloadText(endpoint));
                com.eka.sjlauncher.core.SJHybridCore.saveLoaderProfile(
                        this,
                        com.eka.sjlauncher.core.modloader.SJModLoaderModule.Loader.QUILT,
                        gameVersion,
                        loaderVersion,
                        profile
                );

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    showLoading(false);
                    Toast.makeText(
                            this,
                            "Quilt profile saved. Base Minecraft files will be prepared during launch.",
                            Toast.LENGTH_LONG
                    ).show();
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);
                    finish();
                });

            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    showLoading(false);
                    installButton.setEnabled(true);
                    showError("Quilt installation failed: "
                            + (error.getMessage() == null
                            ? error.getClass().getSimpleName()
                            : error.getMessage()));
                });
            }
        });
    }

    private void loadGameVersions() {
        if (loadingGameVersions || isFinishing()) {
            return;
        }

        loadingGameVersions = true;
        final boolean onlyStable = onlyStableCheckbox.isChecked();

        showLoading(true);
        hideError();

        executor.execute(() -> {
            try {
                String response =
                        downloadText(API + "/versions/game");

                JSONArray array = new JSONArray(response);
                ArrayList<String> result = new ArrayList<>();

                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.getJSONObject(i);
                    String version = item.optString("version", "");
                    boolean stable = item.optBoolean("stable", false);

                    if (!version.isEmpty()
                            && (!onlyStable || stable)) {
                        result.add(version);
                    }
                }

                runOnUiThread(() -> {
                    loadingGameVersions = false;

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    gameVersions.clear();
                    gameVersions.addAll(result);
                    gameAdapter.notifyDataSetChanged();
                    showLoading(false);

                    if (gameVersions.isEmpty()) {
                        loaderVersions.clear();
                        loaderAdapter.notifyDataSetChanged();
                        currentGameVersion = "";
                        showError("No Minecraft versions found.");
                        return;
                    }

                    hideError();
                    currentGameVersion = "";
                    gameVersionSpinner.setSelection(0);

                    String selected = gameVersions.get(0);
                    currentGameVersion = selected;
                    loadLoaderVersions(selected);
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    loadingGameVersions = false;

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    showLoading(false);
                    showError(
                            "Unable to load Minecraft versions: "
                                    + e.getMessage()
                    );
                });
            }
        });
    }

    private void loadLoaderVersions(String gameVersion) {
        if (gameVersion == null
                || gameVersion.isEmpty()
                || isFinishing()) {
            return;
        }

        // Ignore late responses from a previously selected game version.
        // The executor is single-threaded, but users can change the spinner
        // while a request is queued or in flight.
        final int requestId = ++loaderRequestId;
        final boolean onlyStable = onlyStableCheckbox.isChecked();

        showLoading(true);
        hideError();

        executor.execute(() -> {
            try {
                String encodedVersion = URLEncoder.encode(
                        gameVersion,
                        StandardCharsets.UTF_8.name()
                );

                String response = downloadText(
                        API + "/versions/loader/" + encodedVersion
                );

                JSONArray array = new JSONArray(response);
                ArrayList<String> result = new ArrayList<>();

                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.getJSONObject(i);
                    JSONObject loader = item.optJSONObject("loader");

                    if (loader == null) {
                        continue;
                    }

                    String version = loader.optString("version", "");
                    boolean stable = loader.optBoolean(
                            "stable",
                            !version.toLowerCase().contains("beta")
                    );

                    if (!version.isEmpty()
                            && (!onlyStable || stable)) {
                        result.add(version);
                    }
                }

                runOnUiThread(() -> {
                    if (requestId != loaderRequestId
                            || isFinishing() || isDestroyed()) {
                        return;
                    }

                    loaderVersions.clear();
                    loaderVersions.addAll(result);
                    loaderAdapter.notifyDataSetChanged();
                    showLoading(false);

                    if (loaderVersions.isEmpty()) {
                        showError("No Quilt Loader versions found.");
                    } else {
                        hideError();
                        loaderVersionSpinner.setSelection(0);
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (requestId != loaderRequestId
                            || isFinishing() || isDestroyed()) {
                        return;
                    }

                    showLoading(false);
                    showError(
                            "Unable to load Quilt Loader versions: "
                                    + e.getMessage()
                    );
                });
            }
        });
    }

    private String downloadText(String address) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL current = new URL(address);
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
                if (code < 200 || code >= 300) {
                    throw new java.io.IOException("HTTP " + code);
                }

                StringBuilder output = new StringBuilder();
                try (InputStream input = connection.getInputStream();
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(input, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) output.append(line);
                }
                return output.toString();
            }
            throw new java.io.IOException("Too many HTTPS redirects.");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
    private String getSelectedGameVersion() {
        Object selected = gameVersionSpinner.getSelectedItem();
        return selected == null ? null : selected.toString();
    }

    private String getSelectedLoaderVersion() {
        Object selected = loaderVersionSpinner.getSelectedItem();
        return selected == null ? null : selected.toString();
    }

    private void showLoading(boolean loading) {
        progressBar.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );
        installButton.setEnabled(
                !loading && !loaderVersions.isEmpty()
        );
    }

    private void showError(String message) {
        retryText.setText(message);
        retryText.setVisibility(View.VISIBLE);
        retryButton.setVisibility(View.VISIBLE);
        installButton.setEnabled(false);
    }

    private void hideError() {
        retryText.setVisibility(View.GONE);
        retryButton.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}

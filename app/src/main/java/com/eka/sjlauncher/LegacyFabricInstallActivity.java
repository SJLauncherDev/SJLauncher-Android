package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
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
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LegacyFabricInstallActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        if (accountButton != null) AccountDisplayHelper.bind(accountButton, this);
    }


    private static final String API =
            "https://meta.legacyfabric.net/v2";

    private Spinner gameSpinner, loaderSpinner;
    private CheckBox stableCheckbox;
    private ProgressBar progress;

    // Correct view types
    private TextView errorText, homeButton;
    private Button retryButton, installButton, accountButton;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final ArrayList<String> games = new ArrayList<>();
    private final ArrayList<String> loaders = new ArrayList<>();

    private boolean busy = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_legacy_fabric_install);

        gameSpinner = findViewById(
                R.id.legacyFabricGameVersionSpinner);
        loaderSpinner = findViewById(
                R.id.legacyFabricLoaderVersionSpinner);
        stableCheckbox = findViewById(
                R.id.legacyFabricOnlyStableCheckbox);
        progress = findViewById(
                R.id.legacyFabricProgressBar);
        errorText = findViewById(
                R.id.legacyFabricRetryText);
        retryButton = findViewById(
                R.id.legacyFabricRetryButton);
        installButton = findViewById(
                R.id.legacyFabricInstallButton);
        homeButton = findViewById(
                R.id.btnLegacyFabricHome);
        accountButton = findViewById(
                R.id.btnAddAccount);
        AccountDisplayHelper.bind(accountButton, this);

        stableCheckbox.setChecked(true);
        installButton.setEnabled(false);

        homeButton.setOnClickListener(v -> finish());

        accountButton.setOnClickListener(v ->
                startActivity(new Intent(
                        this, AddAccountActivity.class)));

        retryButton.setOnClickListener(v -> loadGames());

        stableCheckbox.setOnCheckedChangeListener(
                (button, checked) -> {
                    if (!busy) loadGames();
                });

        gameSpinner.setOnItemSelectedListener(
                new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            android.widget.AdapterView<?> parent,
                            View view, int position, long id) {
                        if (!busy && position >= 0
                                && position < games.size()) {
                            loadLoaders(games.get(position));
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            android.widget.AdapterView<?> parent) {}
                });

        installButton.setOnClickListener(v -> installProfile());

        loadGames();
    }

    private void loadGames() {
        if (busy) return;
        busy = true;
        showLoading(true);
        installButton.setEnabled(false);

        boolean stableOnly = stableCheckbox.isChecked();

        executor.execute(() -> {
            try {
                JSONArray array = new JSONArray(
                        request(API + "/versions/game"));

                ArrayList<String> result = new ArrayList<>();

                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item == null) continue;

                    String version = item.optString("version", "");
                    boolean stable =
                            item.optBoolean("stable", false);

                    if (!version.isEmpty()
                            && (!stableOnly || stable)) {
                        result.add(version);
                    }
                }

                runOnUiThread(() -> {
                    busy = false;
                    games.clear();
                    games.addAll(result);
                    setSpinner(gameSpinner, games);
                    showLoading(false);

                    if (games.isEmpty()) {
                        showError("No Legacy Fabric game versions found.");
                        return;
                    }

                    hideError();
                    gameSpinner.setSelection(0);
                    loadLoaders(games.get(0));
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    showLoading(false);
                    showError("Game versions: " + message(e));
                });
            }
        });
    }

    private void loadLoaders(String gameVersion) {
        if (busy || gameVersion == null) return;

        busy = true;
        showLoading(true);
        installButton.setEnabled(false);

        boolean stableOnly = stableCheckbox.isChecked();

        executor.execute(() -> {
            try {
                String game = encode(gameVersion);

                JSONArray array = new JSONArray(
                        request(API + "/versions/loader/" + game));

                ArrayList<String> result = new ArrayList<>();

                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item == null) continue;

                    JSONObject loader = item.optJSONObject("loader");
                    if (loader == null) continue;

                    String version = loader.optString("version", "");
                    boolean stable = item.optBoolean(
                            "stable",
                            loader.optBoolean("stable", false));

                    if (!version.isEmpty()
                            && (!stableOnly || stable)
                            && !result.contains(version)) {
                        result.add(version);
                    }
                }

                runOnUiThread(() -> {
                    busy = false;
                    loaders.clear();
                    loaders.addAll(result);
                    setSpinner(loaderSpinner, loaders);
                    showLoading(false);
                    installButton.setEnabled(!loaders.isEmpty());

                    if (loaders.isEmpty()) {
                        showError("No Legacy Fabric loader versions found.");
                    } else {
                        hideError();
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    showLoading(false);
                    showError("Loader versions: " + message(e));
                });
            }
        });
    }

    private void installProfile() {
        if (busy) return;

        Object selectedGame = gameSpinner.getSelectedItem();
        Object selectedLoader = loaderSpinner.getSelectedItem();

        if (selectedGame == null || selectedLoader == null) {
            showError("Select a game and loader version.");
            return;
        }

        String gameVersion = selectedGame.toString();
        String loaderVersion = selectedLoader.toString();

        busy = true;
        installButton.setEnabled(false);
        showLoading(true);
        hideError();

        executor.execute(() -> {
            try {
                ForgeLikeInstaller.prepareBaseMinecraft(this, gameVersion, null);

                String url = API + "/versions/loader/"
                        + encode(gameVersion) + "/"
                        + encode(loaderVersion) + "/profile/json";

                JSONObject profile = new JSONObject(request(url));

                String profileId = profile.optString("id", "").trim();

                if (profileId.isEmpty()) {
                    profileId = "legacyfabric-loader-"
                            + loaderVersion + "-" + gameVersion;
                    profile.put("id", profileId);
                }

                MinecraftInstanceStore.validateProfileId(profileId);

                String inherited = profile.optString(
                        "inheritsFrom", "").trim();

                if (!gameVersion.equals(inherited)) {
                    profile.put("inheritsFrom", gameVersion);
                }

                File gameDir = new File(getFilesDir(), ".minecraft");
                File profileDir = new File(
                        new File(gameDir, "versions"), profileId);

                if (!profileDir.isDirectory()
                        && !profileDir.mkdirs()) {
                    throw new Exception(
                            "Cannot create profile directory: "
                                    + profileDir.getAbsolutePath());
                }

                File profileFile = new File(
                        profileDir, profileId + ".json");

                try (FileOutputStream out =
                             new FileOutputStream(profileFile)) {
                    out.write(profile.toString(2).getBytes(
                            StandardCharsets.UTF_8));
                    out.flush();
                    out.getFD().sync();
                }

                String instanceName = "Legacy Fabric " + gameVersion;
                JSONObject instance = new JSONObject();
                instance.put("name", instanceName);
                instance.put("version", profileId);
                instance.put("instance_version", gameVersion);
                instance.put("type", "Legacy Fabric");
                instance.put("loader_version", loaderVersion);
                instance.put("profile_json", profileFile.getCanonicalPath());

                MinecraftInstanceStore.saveJavaInstance(this, instance);

                runOnUiThread(() -> {
                    busy = false;
                    showLoading(false);

                    Toast.makeText(
                            this,
                            "Profile saved. Minecraft files still need to be installed.",
                            Toast.LENGTH_LONG
                    ).show();

                    Intent intent = new Intent(
                            this, MainActivity.class);
                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);
                    finish();
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    showLoading(false);
                    installButton.setEnabled(true);
                    showError("Profile install failed: " + message(e));
                });
            }
        });
    }

    private String request(String urlText) throws Exception {
        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(urlText).openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setUseCaches(false);
            connection.setRequestProperty(
                    "User-Agent", "SJLauncher/1.0");

            int status = connection.getResponseCode();

            if (status < 200 || status >= 300) {
                throw new Exception("HTTP " + status);
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            connection.getInputStream(),
                            StandardCharsets.UTF_8))) {

                StringBuilder result = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    result.append(line);
                }

                return result.toString();
            }

        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String encode(String value) throws Exception {
        return URLEncoder.encode(value, "UTF-8")
                .replace("+", "%20");
    }

    private void setSpinner(Spinner spinner,
                            ArrayList<String> values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new ArrayList<>(values));

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void showLoading(boolean show) {
        progress.setVisibility(show ? View.VISIBLE : View.GONE);

        if (show) {
            errorText.setVisibility(View.GONE);
            retryButton.setVisibility(View.GONE);
        }
    }

    private void showError(String text) {
        errorText.setText(text);
        errorText.setVisibility(View.VISIBLE);
        retryButton.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorText.setVisibility(View.GONE);
        retryButton.setVisibility(View.GONE);
    }

    private String message(Exception e) {
        return e.getMessage() == null
                ? e.getClass().getSimpleName()
                : e.getMessage();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}

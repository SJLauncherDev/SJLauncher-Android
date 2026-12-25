package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OptiFineInstallActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        if (accountButton != null) AccountDisplayHelper.bind(accountButton, this);
    }


    private Spinner gameSpinner, optiFineSpinner;
    private ProgressBar progress;
    private TextView statusText, homeButton;
    private Button retryButton, installButton, accountButton;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final List<OptiFineGroup> groups =
            new ArrayList<>();

    private boolean loading = false;
    private boolean updatingSpinners = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_optifine_install);

        gameSpinner = findViewById(
                R.id.optiFineGameVersionSpinner);

        optiFineSpinner = findViewById(
                R.id.optiFineLoaderVersionSpinner);

        progress = findViewById(
                R.id.optiFineProgressBar);

        statusText = findViewById(
                R.id.optiFineStatusText);

        retryButton = findViewById(
                R.id.optiFineRetryButton);

        installButton = findViewById(
                R.id.optiFineInstallButton);

        homeButton = findViewById(
                R.id.btnOptiFineHome);

        accountButton = findViewById(
                R.id.btnAddAccount);
        AccountDisplayHelper.bind(accountButton, this);

        installButton.setEnabled(false);

        homeButton.setOnClickListener(v -> finish());

        accountButton.setOnClickListener(v ->
                startActivity(new Intent(
                        this,
                        AddAccountActivity.class
                )));

        retryButton.setOnClickListener(v ->
                loadOptiFineVersions());

        gameSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        if (!updatingSpinners
                                && position >= 0
                                && position < groups.size()) {

                            showOptiFineVersions(position);
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                });

        optiFineSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        updateInstallButton();
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                        installButton.setEnabled(false);
                    }
                });

        installButton.setOnClickListener(v ->
                installSelectedVersion());

        loadOptiFineVersions();
    }

    private void loadOptiFineVersions() {
        if (loading) return;

        loading = true;
        installButton.setEnabled(false);
        showLoading(true);
        hideError();

        executor.execute(() -> {
            try {
                String html = InstallerMetadataCache.readFresh(
                        OptiFineInstallActivity.this, "optifine-downloads.html");
                if (html == null) {
                    html = request("https://optifine.net/downloads");
                    InstallerMetadataCache.write(
                            OptiFineInstallActivity.this, "optifine-downloads.html", html);
                }

                List<OptiFineGroup> result = parseOptiFinePage(html);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading = false;
                    showLoading(false);
                    groups.clear();
                    groups.addAll(result);
                    if (groups.isEmpty()) {
                        showError("No OptiFine versions found.");
                        return;
                    }
                    ArrayList<String> gameVersions = new ArrayList<>();
                    for (OptiFineGroup group : groups) {
                        gameVersions.add(group.minecraftVersion);
                    }
                    setSpinner(gameSpinner, gameVersions);
                    updatingSpinners = true;
                    gameSpinner.setSelection(0);
                    updatingSpinners = false;
                    showOptiFineVersions(0);
                    hideError();
                    updateInstallButton();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading = false;
                    showLoading(false);
                    showError("Failed to load versions: " + message(e));
                });
            }
        });
    }

    private List<OptiFineGroup> parseOptiFinePage(
            String html) {

        List<OptiFineGroup> result =
                new ArrayList<>();

        Pattern headingPattern = Pattern.compile(
                "<h2[^>]*>\\s*Minecraft\\s+([^<]+)\\s*</h2>",
                Pattern.CASE_INSENSITIVE);

        Matcher headingMatcher =
                headingPattern.matcher(html);

        List<Integer> positions = new ArrayList<>();
        List<String> headings = new ArrayList<>();

        while (headingMatcher.find()) {
            headings.add(cleanText(
                    headingMatcher.group(1)));
            positions.add(headingMatcher.end());
        }

        for (int i = 0; i < headings.size(); i++) {

            int start = positions.get(i);

            int end = i + 1 < positions.size()
                    ? positions.get(i + 1)
                    : html.length();

            String section = html.substring(start, end);

            List<OptiFineVersion> versions =
                    parseSection(section);

            if (!versions.isEmpty()) {
                OptiFineGroup group =
                        new OptiFineGroup();

                group.minecraftVersion = headings.get(i);
                group.versions.addAll(versions);

                result.add(group);
            }
        }

        Collections.sort(result,
                (a, b) -> compareVersions(
                        b.minecraftVersion,
                        a.minecraftVersion));

        for (OptiFineGroup group : result) {
            Collections.sort(
                    group.versions,
                    (a, b) -> compareVersions(
                            b.versionName,
                            a.versionName));
        }

        return result;
    }

    private List<OptiFineVersion> parseSection(
            String section) {

        List<OptiFineVersion> result =
                new ArrayList<>();

        Pattern rowPattern = Pattern.compile(
                "<tr[^>]*class\\s*=\\s*[\"'][^\"']*downloadLine[^\"']*[\"'][^>]*>(.*?)</tr>",
                Pattern.CASE_INSENSITIVE
                        | Pattern.DOTALL);

        Matcher rowMatcher =
                rowPattern.matcher(section);

        while (rowMatcher.find()) {

            String row = rowMatcher.group(1);

            String name = extractVersionName(row);
            String url = extractDownloadUrl(row);

            if (name != null && !name.isEmpty()
                    && url != null && !url.isEmpty()) {

                OptiFineVersion version =
                        new OptiFineVersion();

                version.versionName = name;
                version.downloadUrl = url;

                result.add(version);
            }
        }

        return result;
    }

    private String extractVersionName(String row) {

        Pattern pattern = Pattern.compile(
                "<td[^>]*class\\s*=\\s*[\"'][^\"']*colFile[^\"']*[\"'][^>]*>(.*?)</td>",
                Pattern.CASE_INSENSITIVE
                        | Pattern.DOTALL);

        Matcher matcher = pattern.matcher(row);

        if (matcher.find()) {
            return cleanText(matcher.group(1));
        }

        return null;
    }

    private String extractDownloadUrl(String row) {

        Pattern pattern = Pattern.compile(
                "<td[^>]*class\\s*=\\s*[\"'][^\"']*colMirror[^\"']*[\"'][^>]*>.*?<a[^>]*href\\s*=\\s*[\"']([^\"']+)[\"']",
                Pattern.CASE_INSENSITIVE
                        | Pattern.DOTALL);

        Matcher matcher = pattern.matcher(row);

        if (matcher.find()) {

            String url = matcher.group(1).trim();

            if (url.startsWith("//")) {
                url = "https:" + url;
            } else if (url.startsWith("/")) {
                url = "https://optifine.net" + url;
            } else if (url.startsWith("http://")) {
                url = url.replace(
                        "http://", "https://");
            }

            return url;
        }

        return null;
    }

    private void showOptiFineVersions(int position) {

        if (position < 0 || position >= groups.size()) {
            return;
        }

        OptiFineGroup group = groups.get(position);

        ArrayList<String> versions =
                new ArrayList<>();

        for (OptiFineVersion version : group.versions) {
            versions.add(version.versionName);
        }

        installButton.setEnabled(false);

        setSpinner(optiFineSpinner, versions);

        if (!versions.isEmpty()) {
            optiFineSpinner.setSelection(0);
            hideError();
        } else {
            showError("No OptiFine versions available.");
        }
        updateInstallButton();
    }

    private void updateInstallButton() {
        int gamePosition = gameSpinner.getSelectedItemPosition();
        int loaderPosition = optiFineSpinner.getSelectedItemPosition();

        boolean validGame = gamePosition >= 0 && gamePosition < groups.size();
        boolean validLoader = validGame
                && loaderPosition >= 0
                && loaderPosition < groups.get(gamePosition).versions.size();

        installButton.setEnabled(!loading && validLoader);
    }

    private void installSelectedVersion() {

        int gamePosition =
                gameSpinner.getSelectedItemPosition();

        int loaderPosition =
                optiFineSpinner.getSelectedItemPosition();

        if (gamePosition < 0
                || gamePosition >= groups.size()) {
            showError("Select a game version.");
            return;
        }

        OptiFineGroup group = groups.get(gamePosition);

        if (loaderPosition < 0
                || loaderPosition >= group.versions.size()) {
            showError("Select an OptiFine version.");
            return;
        }

        OptiFineVersion selected =
                group.versions.get(loaderPosition);

        if (loading) return;

        loading = true;
        installButton.setEnabled(false);
        retryButton.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        statusText.setVisibility(View.VISIBLE);
        statusText.setText("Preparing Minecraft " + group.minecraftVersion + "...");

        executor.execute(() -> {
            try {
                ForgeLikeInstaller.InstallResult result =
                        com.eka.sjlauncher.core.SJHybridCore.installOptiFine(
                                getApplicationContext(),
                                group.minecraftVersion,
                                selected.versionName,
                                selected.downloadUrl,
                                (stage, message) -> runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    statusText.setText(stage + "\n" + message);
                                })
                        );

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading = false;
                    progress.setVisibility(View.GONE);
                    statusText.setText("OptiFine installed: " + result.profileId);
                    Toast.makeText(
                            this,
                            "OptiFine instance created: " + result.instanceName,
                            Toast.LENGTH_LONG
                    ).show();
                    finish();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading = false;
                    progress.setVisibility(View.GONE);
                    showError("OptiFine installation failed: " + message(error));
                    updateInstallButton();
                });
            }
        });
    }

    private void setSpinner(
            Spinner spinner,
            List<String> values) {

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        new ArrayList<>(values));

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        spinner.setAdapter(adapter);
    }

    private String request(String urlText)
            throws Exception {

        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(urlText).openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setUseCaches(false);

            connection.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0");

            int status = connection.getResponseCode();

            if (status < 200 || status >= 300) {
                throw new Exception("HTTP " + status);
            }

            StringBuilder result = new StringBuilder();

            try (BufferedReader reader =
                         new BufferedReader(
                                 new InputStreamReader(
                                         connection.getInputStream(),
                                         "UTF-8"))) {

                String line;

                while ((line = reader.readLine()) != null) {
                    result.append(line).append("\n");
                }
            }

            return result.toString();

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String cleanText(String text) {

        if (text == null) return "";

        return text.replaceAll("<[^>]+>", "")
                .replace("&nbsp;", " ")
                .replace("&#160;", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private int compareVersions(String first, String second) {

        if (first == null) return -1;
        if (second == null) return 1;

        Matcher a = Pattern.compile(
                "(\\d+(?:\\.\\d+)*)").matcher(first);

        Matcher b = Pattern.compile(
                "(\\d+(?:\\.\\d+)*)").matcher(second);

        if (!a.find() || !b.find()) {
            return first.compareToIgnoreCase(second);
        }

        String[] partsA = a.group(1).split("\\.");
        String[] partsB = b.group(1).split("\\.");

        int max = Math.max(partsA.length, partsB.length);

        for (int i = 0; i < max; i++) {

            int valueA = i < partsA.length
                    ? parseNumber(partsA[i]) : 0;

            int valueB = i < partsB.length
                    ? parseNumber(partsB[i]) : 0;

            if (valueA != valueB) {
                return Integer.compare(valueA, valueB);
            }
        }

        return first.compareToIgnoreCase(second);
    }

    private int parseNumber(String value) {
        try {
            return Integer.parseInt(value);
        } catch (Exception e) {
            return 0;
        }
    }

    private void showLoading(boolean show) {
        progress.setVisibility(
                show ? View.VISIBLE : View.GONE);

        if (show) {
            statusText.setVisibility(View.GONE);
            retryButton.setVisibility(View.GONE);
        }
    }

    private void showError(String message) {
        statusText.setText(message);
        statusText.setVisibility(View.VISIBLE);
        retryButton.setVisibility(View.VISIBLE);
        installButton.setEnabled(false);
    }

    private void hideError() {
        statusText.setVisibility(View.GONE);
        retryButton.setVisibility(View.GONE);
    }

    private String message(Exception e) {
        return e.getMessage() == null
                ? e.getClass().getSimpleName()
                : e.getMessage();
    }

    private static class OptiFineGroup {
        String minecraftVersion;
        List<OptiFineVersion> versions =
                new ArrayList<>();
    }

    private static class OptiFineVersion {
        String versionName;
        String downloadUrl;
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}

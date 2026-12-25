package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ForgeInstallActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(findViewById(R.id.btnAddAccount), this);
    }


    private static final int BG = Color.rgb(7, 26, 43);
    private static final int CYAN = Color.rgb(56, 201, 255);
    private static final int TEXT = Color.rgb(217, 244, 255);

    private Spinner gameSpinner;
    private Spinner forgeSpinner;
    private ProgressBar progressBar;
    private TextView statusText;
    private Button retryButton;
    private Button installButton;

    private final Map<String, List<String>> forgeVersions =
            new LinkedHashMap<>();

    private final List<String> gameVersions =
            new ArrayList<>();

    private boolean loading = false;
    private boolean installing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forge_install);

        gameSpinner = findViewById(R.id.forgeGameVersionSpinner);
        forgeSpinner = findViewById(R.id.forgeLoaderVersionSpinner);
        progressBar = findViewById(R.id.forgeProgressBar);
        statusText = findViewById(R.id.forgeStatusText);
        retryButton = findViewById(R.id.forgeRetryButton);
        installButton = findViewById(R.id.forgeInstallButton);

        Button addAccountButton = findViewById(R.id.btnAddAccount);
        AccountDisplayHelper.bind(addAccountButton, this);
        TextView homeButton = findViewById(R.id.btnForgeHome);

        addAccountButton.setOnClickListener(v -> {
            startActivity(new Intent(
                    ForgeInstallActivity.this,
                    AddAccountActivity.class
            ));
        });

        homeButton.setOnClickListener(v -> finish());

        retryButton.setOnClickListener(v -> loadForgeVersions());

        installButton.setOnClickListener(v -> installSelectedForge());

        loadForgeVersions();
    }

    private void loadForgeVersions() {
        if (loading || installing) return;

        loading = true;
        forgeVersions.clear();
        gameVersions.clear();
        setLoading(true);
        statusText.setText("Loading Forge versions...");
        retryButton.setVisibility(View.GONE);

        new Thread(() -> {
            try {
                String xml = InstallerMetadataCache.readFresh(
                        ForgeInstallActivity.this, "forge-maven-metadata.xml");
                if (xml == null) {
                    HttpURLConnection connection = null;
                    try {
                        URL url = new URL(
                                "https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml");
                        connection = (HttpURLConnection) url.openConnection();
                        connection.setRequestMethod("GET");
                        connection.setConnectTimeout(12000);
                        connection.setReadTimeout(15000);
                        connection.setRequestProperty("User-Agent", "SJLauncher");
                        int response = connection.getResponseCode();
                        if (response != HttpURLConnection.HTTP_OK) {
                            throw new Exception("HTTP error: " + response);
                        }
                        StringBuilder body = new StringBuilder();
                        try (java.io.BufferedReader reader = new java.io.BufferedReader(
                                new java.io.InputStreamReader(connection.getInputStream(), "UTF-8"))) {
                            String line;
                            while ((line = reader.readLine()) != null) body.append(line).append('\n');
                        }
                        xml = body.toString();
                        InstallerMetadataCache.write(
                                ForgeInstallActivity.this, "forge-maven-metadata.xml", xml);
                    } finally {
                        if (connection != null) connection.disconnect();
                    }
                }

                Map<String, List<String>> parsed = parseForgeMetadata(xml);
                if (parsed.isEmpty()) throw new Exception("No Forge versions found in metadata.");

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    forgeVersions.clear();
                    forgeVersions.putAll(parsed);
                    loading = false;
                    setLoading(false);
                    displayGameVersions();
                    statusText.setText("Select game and Forge versions.");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading = false;
                    setLoading(false);
                    showError("Could not load Forge versions.\n" + errorMessage(e));
                });
            }
        }, "SJForgeVersions").start();
    }

    private Map<String, List<String>> parseForgeMetadata(String xml) throws Exception {
        Map<String, List<String>> parsed = new LinkedHashMap<>();
        XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
        XmlPullParser parser = factory.newPullParser();
        parser.setInput(new java.io.StringReader(xml));
        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && "version".equals(parser.getName())) {
                String fullVersion = parser.nextText();
                if (fullVersion != null && fullVersion.contains("-")) {
                    String[] parts = fullVersion.split("-", 2);
                    if (parts.length == 2) {
                        String minecraft = parts[0].trim();
                        String forge = parts[1].trim();
                        if (!minecraft.isEmpty() && !forge.isEmpty()) {
                            parsed.computeIfAbsent(minecraft, ignored -> new ArrayList<>()).add(forge);
                        }
                    }
                }
            }
            event = parser.next();
        }
        return parsed;
    }

    private void displayGameVersions() {

        gameVersions.clear();
        gameVersions.addAll(forgeVersions.keySet());

        Collections.sort(gameVersions, (a, b) ->
                compareVersions(b, a));

        if (gameVersions.isEmpty()) {
            showError("No Forge versions found.");
            return;
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                gameVersions
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        gameSpinner.setAdapter(adapter);

        gameSpinner.setOnItemSelectedListener(
                new android.widget.AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            android.widget.AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        displayForgeVersions(position);
                    }

                    @Override
                    public void onNothingSelected(
                            android.widget.AdapterView<?> parent) {
                    }
                }
        );

        displayForgeVersions(0);

        statusText.setText("Select game and Forge versions.");
        retryButton.setVisibility(View.GONE);
    }

    private void displayForgeVersions(int position) {

        if (position < 0 || position >= gameVersions.size()) return;

        String minecraftVersion = gameVersions.get(position);

        List<String> versions =
                forgeVersions.get(minecraftVersion);

        if (versions == null) return;

        List<String> sorted = new ArrayList<>(versions);

        Collections.sort(sorted, (a, b) ->
                compareVersions(b, a));

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                sorted
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        forgeSpinner.setAdapter(adapter);

        installButton.setEnabled(!sorted.isEmpty());
    }

    private void installSelectedForge() {

        if (loading || installing) return;

        int gamePosition = gameSpinner.getSelectedItemPosition();
        int forgePosition = forgeSpinner.getSelectedItemPosition();

        if (gamePosition < 0 || gamePosition >= gameVersions.size()) {
            showError("Select a Minecraft version.");
            return;
        }

        String minecraftVersion = gameVersions.get(gamePosition);

        List<String> versions = forgeVersions.get(minecraftVersion);

        if (versions == null || forgePosition < 0
                || forgePosition >= forgeSpinner.getCount()) {
            showError("Select a Forge version.");
            return;
        }

        String forgeVersion =
                String.valueOf(forgeSpinner.getSelectedItem());

        installing = true;
        setLoading(true);
        installButton.setEnabled(false);
        retryButton.setVisibility(View.GONE);
        statusText.setText("Downloading Forge installer...");

        new Thread(() -> {
            try {
                ForgeLikeInstaller.InstallResult result =
                        com.eka.sjlauncher.core.SJHybridCore.installModLoader(
                                ForgeInstallActivity.this,
                                ForgeLikeInstaller.Loader.FORGE,
                                minecraftVersion,
                                forgeVersion,
                                (stage, message) -> runOnUiThread(() -> {
                                    if (!isFinishing()) {
                                        statusText.setText(stage + ": " + message);
                                    }
                                })
                        );

                runOnUiThread(() -> {
                    installing = false;
                    setLoading(false);
                    statusText.setText(
                            "Forge installed successfully.\n"
                                    + "Instance: " + result.instanceName
                                    + "\nProfile: " + result.profileId
                    );
                    Toast.makeText(
                            ForgeInstallActivity.this,
                            "Forge installed and instance selected.",
                            Toast.LENGTH_LONG
                    ).show();
                });

            } catch (Exception e) {
                String message = e.getMessage() == null
                        ? "Unknown Forge installation error"
                        : e.getMessage();

                runOnUiThread(() -> {
                    installing = false;
                    setLoading(false);
                    showError("Forge installation failed:\n" + message);
                });
            }
        }, "SJForgeInstaller").start();
    }

    private void setLoading(boolean value) {
        progressBar.setVisibility(value ? View.VISIBLE : View.GONE);
        gameSpinner.setEnabled(!value);
        forgeSpinner.setEnabled(!value);
        installButton.setEnabled(!value && forgeSpinner.getCount() > 0);
    }

    private void showError(String message) {
        statusText.setText(message);
        retryButton.setVisibility(View.VISIBLE);
        installButton.setEnabled(false);
    }

    private String errorMessage(Exception e) {
        String message = e.getMessage();
        return message == null ? "Unknown error" : message;
    }

    private int compareVersions(String a, String b) {
        String[] first = a.split("[.-]");
        String[] second = b.split("[.-]");

        int length = Math.max(first.length, second.length);

        for (int i = 0; i < length; i++) {
            String x = i < first.length ? first[i] : "0";
            String y = i < second.length ? second[i] : "0";

            int result;

            try {
                result = Integer.compare(
                        Integer.parseInt(x),
                        Integer.parseInt(y)
                );
            } catch (NumberFormatException e) {
                result = x.compareToIgnoreCase(y);
            }

            if (result != 0) return result;
        }

        return 0;
    }
}
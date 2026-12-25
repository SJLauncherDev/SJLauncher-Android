package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

public class NeoForgeInstallActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(findViewById(R.id.btnAddAccount), this);
    }


    private static final String METADATA_URL =
            "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml";

    private Spinner gameVersionSpinner;
    private Spinner loaderVersionSpinner;

    private ProgressBar progressBar;
    private TextView statusText;

    private Button retryButton;
    private Button installButton;

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Map<String, List<String>> versionGroups =
            new TreeMap<>(new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    return compareVersions(b, a);
                }
            });

    private final List<String> gameVersions =
            new ArrayList<>();

    private boolean loading = false;
    private boolean installing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_neoforge_install);

        gameVersionSpinner =
                findViewById(R.id.neoForgeGameVersionSpinner);

        loaderVersionSpinner =
                findViewById(R.id.neoForgeLoaderVersionSpinner);

        progressBar =
                findViewById(R.id.neoForgeProgressBar);

        statusText =
                findViewById(R.id.neoForgeStatusText);

        retryButton =
                findViewById(R.id.neoForgeRetryButton);

        installButton =
                findViewById(R.id.neoForgeInstallButton);

        Button addAccount =
                findViewById(R.id.btnAddAccount);
        AccountDisplayHelper.bind(addAccount, this);

        TextView home =
                findViewById(R.id.btnNeoForgeHome);

        addAccount.setOnClickListener(v -> {
            try {
                startActivity(new Intent(
                        NeoForgeInstallActivity.this,
                        AddAccountActivity.class
                ));
            } catch (Exception e) {
                Toast.makeText(
                        this,
                        "Add Account screen is unavailable",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        home.setOnClickListener(v -> finish());

        retryButton.setOnClickListener(v ->
                loadNeoForgeVersions()
        );

        gameVersionSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id
                    ) {
                        if (position >= 0 &&
                                position < gameVersions.size()) {

                            displayLoaderVersions(
                                    gameVersions.get(position)
                            );
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent
                    ) {
                        installButton.setEnabled(false);
                    }
                }
        );

        loaderVersionSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id
                    ) {
                        updateInstallButton();
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent
                    ) {
                        installButton.setEnabled(false);
                    }
                }
        );

        installButton.setOnClickListener(v ->
                prepareNeoForge()
        );

        loadNeoForgeVersions();
    }

    private void loadNeoForgeVersions() {
        if (loading || installing || isFinishing() || isDestroyed()) return;

        loading = true;
        versionGroups.clear();
        gameVersions.clear();
        installButton.setEnabled(false);
        retryButton.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        statusText.setVisibility(View.VISIBLE);
        statusText.setTextColor(0xFFFFFFFF);
        statusText.setText("Loading NeoForge versions...");

        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String xml = InstallerMetadataCache.readFresh(
                        NeoForgeInstallActivity.this, "neoforge-maven-metadata.xml");
                if (xml == null) {
                    URL url = new URL(METADATA_URL);
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(12000);
                    connection.setReadTimeout(15000);
                    connection.setRequestProperty("User-Agent", "SJLauncher/1.0");
                    int responseCode = connection.getResponseCode();
                    if (responseCode != HttpURLConnection.HTTP_OK) {
                        throw new Exception("Server response: " + responseCode);
                    }
                    StringBuilder body = new StringBuilder();
                    try (java.io.BufferedReader reader = new java.io.BufferedReader(
                            new java.io.InputStreamReader(connection.getInputStream(), "UTF-8"))) {
                        String line;
                        while ((line = reader.readLine()) != null) body.append(line).append('\n');
                    }
                    xml = body.toString();
                    InstallerMetadataCache.write(
                            NeoForgeInstallActivity.this, "neoforge-maven-metadata.xml", xml);
                }

                List<String> allVersions = parseNeoForgeMetadata(xml);
                buildGroups(allVersions);

                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading = false;
                    progressBar.setVisibility(View.GONE);
                    if (versionGroups.isEmpty()) {
                        showError("No NeoForge versions were found.");
                        return;
                    }
                    displayGameVersions();
                    statusText.setVisibility(View.VISIBLE);
                    statusText.setTextColor(0xFFFFFFFF);
                    statusText.setText("Select a Minecraft version.");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading = false;
                    progressBar.setVisibility(View.GONE);
                    showError("Failed to load NeoForge versions.\n"
                            + (e.getMessage() == null ? "Please check your internet connection." : e.getMessage()));
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private List<String> parseNeoForgeMetadata(String xml) throws Exception {
        List<String> versions = new ArrayList<>();
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document document = builder.parse(new java.io.ByteArrayInputStream(
                xml.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        NodeList nodes = document.getElementsByTagName("version");
        for (int i = 0; i < nodes.getLength(); i++) {
            String version = nodes.item(i).getTextContent().trim();
            if (!version.isEmpty() && getMinecraftVersion(version) != null) {
                versions.add(version);
            }
        }
        return versions;
    }

    private void buildGroups(List<String> versions) {

        versionGroups.clear();

        for (String neoVersion : versions) {

            String mcVersion =
                    getMinecraftVersion(neoVersion);

            if (mcVersion == null) {
                continue;
            }

            List<String> list =
                    versionGroups.get(mcVersion);

            if (list == null) {
                list = new ArrayList<>();
                versionGroups.put(mcVersion, list);
            }

            if (!list.contains(neoVersion)) {
                list.add(neoVersion);
            }
        }

        for (List<String> list : versionGroups.values()) {

            Collections.sort(
                    list,
                    (a, b) -> compareVersions(b, a)
            );
        }
    }

    /*
     * NeoForge version mapping:
     *
     * 20.1.x  -> Minecraft 1.20.1
     * 20.4.x  -> Minecraft 1.20.4
     * 21.0.x  -> Minecraft 1.21
     * 21.1.x  -> Minecraft 1.21.1
     * 21.11.x -> Minecraft 1.21.11
     * 26.1.x  -> Minecraft 26.1
     */

    private String getMinecraftVersion(String neoVersion) {

        String version =
                neoVersion.split("-")[0];

        String[] parts =
                version.split("\\.");

        try {

            if (parts.length < 2) {
                return null;
            }

            int first =
                    Integer.parseInt(parts[0]);

            int second =
                    Integer.parseInt(parts[1]);

            if (first >= 26) {
                return first + "." + second;
            }

            if (first >= 20) {

                if (second == 0) {
                    return "1." + first;
                }

                return "1." + first + "." + second;
            }

        } catch (NumberFormatException ignored) {
            return null;
        }

        return null;
    }

    private void displayGameVersions() {

        gameVersions.clear();
        gameVersions.addAll(versionGroups.keySet());

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        gameVersions
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        gameVersionSpinner.setAdapter(adapter);

        if (!gameVersions.isEmpty()) {
            gameVersionSpinner.setSelection(0);
            displayLoaderVersions(gameVersions.get(0));
        }
    }

    private void displayLoaderVersions(String mcVersion) {

        List<String> versions =
                versionGroups.get(mcVersion);

        if (versions == null) {
            versions = new ArrayList<>();
        }

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        new ArrayList<>(versions)
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        loaderVersionSpinner.setAdapter(adapter);

        updateInstallButton();
    }

    private void updateInstallButton() {

        boolean valid =
                !loading
                        && !installing
                        && gameVersionSpinner.getSelectedItem() != null
                        && loaderVersionSpinner.getSelectedItem() != null;

        installButton.setEnabled(valid);
    }

    private void prepareNeoForge() {

        Object game = gameVersionSpinner.getSelectedItem();
        Object loader = loaderVersionSpinner.getSelectedItem();

        if (loading || installing || game == null || loader == null) {
            showError("Please select a Minecraft and NeoForge version.");
            return;
        }

        String mcVersion = game.toString();
        String neoVersion = loader.toString();

        installing = true;
        gameVersionSpinner.setEnabled(false);
        loaderVersionSpinner.setEnabled(false);
        retryButton.setVisibility(View.GONE);
        installButton.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        statusText.setVisibility(View.VISIBLE);
        statusText.setTextColor(0xFFFFFFFF);
        statusText.setText("Preparing NeoForge installer...");

        executor.execute(() -> {
            try {
                ForgeLikeInstaller.InstallResult result =
                        com.eka.sjlauncher.core.SJHybridCore.installModLoader(
                                NeoForgeInstallActivity.this,
                                ForgeLikeInstaller.Loader.NEOFORGE,
                                mcVersion,
                                neoVersion,
                                (stage, message) -> mainHandler.post(() -> {
                                    if (!isFinishing() && !isDestroyed()) {
                                        statusText.setText(stage + ": " + message);
                                    }
                                })
                        );

                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;

                    installing = false;
                    progressBar.setVisibility(View.GONE);
                    gameVersionSpinner.setEnabled(true);
                    loaderVersionSpinner.setEnabled(true);
                    updateInstallButton();

                    statusText.setTextColor(0xFF00E6A0);
                    statusText.setText(
                            "NeoForge installed successfully.\n"
                                    + "Instance: " + result.instanceName
                                    + "\nProfile: " + result.profileId
                    );

                    Toast.makeText(
                            NeoForgeInstallActivity.this,
                            "NeoForge installed and instance selected.",
                            Toast.LENGTH_LONG
                    ).show();
                });

            } catch (Exception e) {
                String message = e.getMessage() == null
                        ? "Unknown NeoForge installation error"
                        : e.getMessage();

                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;

                    installing = false;
                    progressBar.setVisibility(View.GONE);
                    gameVersionSpinner.setEnabled(true);
                    loaderVersionSpinner.setEnabled(true);
                    showError("NeoForge installation failed:\n" + message);
                });
            }
        });
    }

    private void showError(String message) {

        statusText.setVisibility(View.VISIBLE);
        statusText.setTextColor(0xFFFF6B6B);
        statusText.setText(message);

        retryButton.setVisibility(View.VISIBLE);
        installButton.setEnabled(false);
    }

    private static int compareVersions(String a, String b) {

        String[] first = a.split("[.-]");
        String[] second = b.split("[.-]");

        int length =
                Math.max(first.length, second.length);

        for (int i = 0; i < length; i++) {

            String x =
                    i < first.length ? first[i] : "0";

            String y =
                    i < second.length ? second[i] : "0";

            try {

                int nx = Integer.parseInt(x);
                int ny = Integer.parseInt(y);

                if (nx != ny) {
                    return Integer.compare(nx, ny);
                }

            } catch (NumberFormatException e) {

                int result =
                        x.compareToIgnoreCase(y);

                if (result != 0) {
                    return result;
                }
            }
        }

        return 0;
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();

        executor.shutdownNow();
    }
}

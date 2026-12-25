package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ContentProjectDetailsActivity extends Activity {

    private TextView titleView;
    private TextView descriptionView;
    private TextView versionsView;

    private Button backButton;
    private Button websiteButton;

    private String projectId = "";
    private String source = "modrinth";
    private String slug = "";

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_content_project_details);

        titleView = findViewById(R.id.txtDetailsTitle);
        descriptionView =
                findViewById(R.id.txtDetailsDescription);

        versionsView =
                findViewById(R.id.txtDetailsVersions);

        backButton = findViewById(R.id.btnDetailsBack);
        websiteButton = findViewById(R.id.btnDetailsWebsite);

        projectId = getIntent().getStringExtra("project_id");
        slug = getIntent().getStringExtra("project_slug");
        source = getIntent().getStringExtra("project_source");

        String title =
                getIntent().getStringExtra("project_title");

        if (projectId == null) projectId = "";
        if (slug == null) slug = "";
        if (source == null) source = "modrinth";
        if (title == null) title = "Project Details";

        titleView.setText(title);

        backButton.setOnClickListener(v -> finish());

        websiteButton.setOnClickListener(v -> openWebsite());

        loadDetails();
    }

    private void loadDetails() {

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                String apiUrl;

                if ("curseforge".equals(source)) {

                    String key = getString(
                            R.string.curseforge_api_key
                    ).trim();

                    if (key.isEmpty()
                            || "YOUR_CURSEFORGE_API_KEY".equals(key)) {
                        throw new Exception(
                                "CurseForge API key is not configured."
                        );
                    }

                    apiUrl =
                            "https://api.curseforge.com/v1/mods/"
                            + projectId;

                } else {

                    apiUrl =
                            "https://api.modrinth.com/v2/project/"
                            + projectId;
                }

                connection = (HttpURLConnection)
                        new URL(apiUrl).openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);

                connection.setRequestProperty(
                        "User-Agent",
                        "SJLauncher/1.0 (com.eka.sjlauncher)"
                );

                if ("curseforge".equals(source)) {
                    connection.setRequestProperty(
                            "x-api-key",
                            getString(R.string.curseforge_api_key)
                    );
                }

                int code = connection.getResponseCode();

                if (code < 200 || code >= 300) {
                    throw new Exception("HTTP error: " + code);
                }

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                connection.getInputStream(),
                                StandardCharsets.UTF_8
                        )
                );

                StringBuilder result = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    result.append(line);
                }

                reader.close();

                JSONObject root =
                        new JSONObject(result.toString());

                JSONObject data = "curseforge".equals(source)
                        ? root.optJSONObject("data")
                        : root;

                if (data == null) {
                    throw new Exception("Project details unavailable.");
                }

                String description;

                if ("curseforge".equals(source)) {
                    description =
                            data.optString("description", "");

                } else {
                    description =
                            data.optString("body", "");

                    if (description.isEmpty()) {
                        description =
                                data.optString("description", "");
                    }
                }

                String finalDescription =
                        description.isEmpty()
                                ? "No description available."
                                : description;

                handler.post(() ->
                        descriptionView.setText(finalDescription)
                );

                loadVersions();

            } catch (Exception e) {

                String error = e.getMessage();

                handler.post(() -> {
                    descriptionView.setText(
                            error == null
                                    ? "Unable to load description."
                                    : error
                    );

                    versionsView.setText(
                            "Versions unavailable."
                    );
                });

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void loadVersions() {

        if ("curseforge".equals(source)) {
            handler.post(() ->
                    versionsView.setText(
                            "CurseForge versions require the version API integration."
                    )
            );
            return;
        }

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                String apiUrl =
                        "https://api.modrinth.com/v2/project/"
                        + projectId
                        + "/version";

                connection = (HttpURLConnection)
                        new URL(apiUrl).openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);

                connection.setRequestProperty(
                        "User-Agent",
                        "SJLauncher/1.0 (com.eka.sjlauncher)"
                );

                int code = connection.getResponseCode();

                if (code < 200 || code >= 300) {
                    throw new Exception("Version API error: " + code);
                }

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                connection.getInputStream(),
                                StandardCharsets.UTF_8
                        )
                );

                StringBuilder response = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }

                reader.close();

                org.json.JSONArray versions =
                        new org.json.JSONArray(response.toString());

                StringBuilder output = new StringBuilder();

                for (int i = 0; i < versions.length(); i++) {

                    JSONObject version =
                            versions.optJSONObject(i);

                    if (version == null) continue;

                    output.append(
                            version.optString("name", "Unknown version")
                    );

                    output.append("\nMinecraft: ");

                    org.json.JSONArray gameVersions =
                            version.optJSONArray("game_versions");

                    if (gameVersions != null) {
                        for (int j = 0; j < gameVersions.length(); j++) {
                            if (j > 0) output.append(", ");
                            output.append(gameVersions.optString(j));
                        }
                    }

                    output.append("\n\n");
                }

                String finalOutput = output.length() == 0
                        ? "No versions found."
                        : output.toString();

                handler.post(() ->
                        versionsView.setText(finalOutput)
                );

            } catch (Exception e) {

                handler.post(() ->
                        versionsView.setText(
                                "Unable to load versions."
                        )
                );

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void openWebsite() {

        String url;

        if ("curseforge".equals(source)) {
            url = "https://www.curseforge.com/minecraft/"
                    + getIntent().getStringExtra("content_type")
                    + "/" + slug;
        } else {
            String type =
                    getIntent().getStringExtra("content_type");

            if ("shader".equals(type)) type = "shader";
            else if ("resourcepack".equals(type)) type = "resourcepack";
            else type = "mod";

            url = "https://modrinth.com/"
                    + type + "/" + slug;
        }

        try {
            startActivity(new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(url)
            ));
        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Unable to open website",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}

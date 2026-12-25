package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BrowseContentActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(findViewById(R.id.btnAccount), this);
    }


    private EditText editSearch;

    private Button btnSearch;
    private Button btnBack;
    private Button btnAccount;

    private Button btnModrinth;
    private Button btnCurseForge;

    private Button btnMods;
    private Button btnShaders;
    private Button btnResources;
    private Button btnModpacks;

    private LinearLayout resultContainer;

    private ProgressBar progressBar;
    private TextView statusText;

    private String selectedType = "mod";
    private String selectedSource = "modrinth";

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_browse_content);

        bindViews();

        String category =
                getIntent().getStringExtra("content_type");

        String query =
                getIntent().getStringExtra("search_query");

        if ("shader".equals(category)
                || "shaders".equals(category)) {
            selectedType = "shader";
        } else if ("resourcepack".equals(category)
                || "resourcepacks".equals(category)) {
            selectedType = "resourcepack";
        } else if ("modpack".equals(category)
                || "modpacks".equals(category)) {
            selectedType = "modpack";
        }

        editSearch.setText(query == null ? "" : query);

        setupButtons();
        updateSelections();

        btnBack.setOnClickListener(v -> finish());

        btnAccount.setOnClickListener(v -> {
            try {
                startActivity(new Intent(
                        BrowseContentActivity.this,
                        AddAccountActivity.class
                ));
            } catch (Exception e) {
                Toast.makeText(
                        this,
                        "Unable to open Add Account",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        loadProjects(editSearch.getText().toString().trim());
    }

    private void bindViews() {

        editSearch = findViewById(R.id.editBrowseSearch);

        btnSearch = findViewById(R.id.btnBrowseSearch);
        btnBack = findViewById(R.id.btnBrowseBack);
        btnAccount = findViewById(R.id.btnAccount);
        AccountDisplayHelper.bind(btnAccount, this);

        btnModrinth = findViewById(R.id.btnSourceModrinth);
        btnCurseForge = findViewById(R.id.btnSourceCurseForge);

        btnMods = findViewById(R.id.btnBrowseMods);
        btnShaders = findViewById(R.id.btnBrowseShaders);
        btnResources = findViewById(R.id.btnBrowseResources);
        btnModpacks = findViewById(R.id.btnBrowseModpacks);

        resultContainer =
                findViewById(R.id.browseResultContainer);

        progressBar =
                findViewById(R.id.browseProgress);

        statusText =
                findViewById(R.id.txtBrowseStatus);
    }

    private void setupButtons() {

        btnSearch.setOnClickListener(v ->
                loadProjects(
                        editSearch.getText().toString().trim()
                )
        );

        btnModrinth.setOnClickListener(v -> {
            selectedSource = "modrinth";
            updateSelections();
            loadProjects(editSearch.getText().toString().trim());
        });

        btnCurseForge.setOnClickListener(v -> {
            selectedSource = "curseforge";
            updateSelections();
            loadProjects(editSearch.getText().toString().trim());
        });

        btnMods.setOnClickListener(v -> {
            selectedType = "mod";
            updateSelections();
            loadProjects(editSearch.getText().toString().trim());
        });

        btnShaders.setOnClickListener(v -> {
            selectedType = "shader";
            updateSelections();
            loadProjects(editSearch.getText().toString().trim());
        });

        btnResources.setOnClickListener(v -> {
            selectedType = "resourcepack";
            updateSelections();
            loadProjects(editSearch.getText().toString().trim());
        });

        btnModpacks.setOnClickListener(v -> {
            selectedType = "modpack";
            updateSelections();
            loadProjects(editSearch.getText().toString().trim());
        });
    }

    private void updateSelections() {

        setTab(btnModrinth,
                "modrinth".equals(selectedSource));

        setTab(btnCurseForge,
                "curseforge".equals(selectedSource));

        setTab(btnMods,
                "mod".equals(selectedType));

        setTab(btnShaders,
                "shader".equals(selectedType));

        setTab(btnResources,
                "resourcepack".equals(selectedType));

        setTab(btnModpacks,
                "modpack".equals(selectedType));
    }

    private void setTab(Button button, boolean selected) {

        button.setBackgroundResource(
                selected
                        ? R.drawable.sj_content_tab_selected
                        : R.drawable.sj_content_tab
        );

        button.setTextColor(
                selected
                        ? Color.rgb(7, 26, 43)
                        : Color.rgb(231, 251, 255)
        );
    }

    private void loadProjects(String query) {

        final String type = selectedType;
        final String source = selectedSource;
        final String search = query == null ? "" : query;

        resultContainer.removeAllViews();

        progressBar.setVisibility(View.VISIBLE);
        statusText.setText("Searching...");

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                JSONArray hits;

                if ("modrinth".equals(source)) {

                    String facets = URLEncoder.encode(
                            "[[\"project_type:" + type + "\"]]",
                            "UTF-8"
                    );

                    String url =
                            "https://api.modrinth.com/v2/search"
                            + "?query=" + URLEncoder.encode(search, "UTF-8")
                            + "&facets=" + facets
                            + "&limit=20";

                    connection = openConnection(url);

                    JSONObject response =
                            new JSONObject(readResponse(connection));

                    hits = response.optJSONArray("hits");

                } else {

                    String apiKey = getString(
                            R.string.curseforge_api_key
                    ).trim();

                    if (apiKey.isEmpty()
                            || "YOUR_CURSEFORGE_API_KEY".equals(apiKey)) {
                        throw new Exception(
                                "CurseForge API key is not configured."
                        );
                    }

                    int classId;

                    if ("mod".equals(type)) {
                        classId = 6;
                    } else if ("resourcepack".equals(type)) {
                        classId = 12;
                    } else if ("modpack".equals(type)) {
                        classId = 4471;
                    } else {
                        classId = 6552;
                    }

                    String url =
                            "https://api.curseforge.com/v1/mods/search"
                            + "?gameId=432"
                            + "&classId=" + classId
                            + "&pageSize=20"
                            + "&searchFilter="
                            + URLEncoder.encode(search, "UTF-8");

                    connection = openConnection(url);
                    connection.setRequestProperty("x-api-key", apiKey);

                    JSONObject response =
                            new JSONObject(readResponse(connection));

                    hits = response.optJSONArray("data");
                }

                final JSONArray results = hits;

                handler.post(() -> {

                    if (!type.equals(selectedType)
                            || !source.equals(selectedSource)) {
                        return;
                    }

                    progressBar.setVisibility(View.GONE);
                    resultContainer.removeAllViews();

                    if (results == null || results.length() == 0) {
                        statusText.setText("No content found.");
                        return;
                    }

                    statusText.setText(
                            results.length() + " results found"
                    );

                    for (int i = 0; i < results.length(); i++) {

                        JSONObject item =
                                results.optJSONObject(i);

                        if (item != null) {
                            addProjectCard(item, source);
                        }
                    }
                });

            } catch (Exception e) {

                String error = e.getMessage();

                handler.post(() -> {

                    if (!type.equals(selectedType)
                            || !source.equals(selectedSource)) {
                        return;
                    }

                    progressBar.setVisibility(View.GONE);

                    statusText.setText(
                            "Unable to load content."
                    );

                    Toast.makeText(
                            this,
                            error == null ? "Network error" : error,
                            Toast.LENGTH_LONG
                    ).show();
                });

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private HttpURLConnection openConnection(String url)
            throws Exception {

        HttpURLConnection connection =
                (HttpURLConnection) new URL(url).openConnection();

        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);

        connection.setRequestProperty(
                "User-Agent",
                "SJLauncher/1.0 (com.eka.sjlauncher)"
        );

        connection.setRequestProperty(
                "Accept",
                "application/json"
        );

        return connection;
    }

    private String readResponse(HttpURLConnection connection)
            throws Exception {

        int code = connection.getResponseCode();

        InputStream stream =
                code >= 200 && code < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();

        if (stream == null) {
            throw new Exception("HTTP error: " + code);
        }

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        stream,
                        StandardCharsets.UTF_8
                )
        );

        StringBuilder result = new StringBuilder();
        String line;

        while ((line = reader.readLine()) != null) {
            result.append(line);
        }

        reader.close();

        if (code < 200 || code >= 300) {
            throw new Exception("HTTP error: " + code);
        }

        return result.toString();
    }

    private void addProjectCard(
            JSONObject item,
            String source
    ) {

        final String title;
        final String author;
        final String description;
        final String id;
        final String slug;
        final String icon;

        final int downloads;

        if ("modrinth".equals(source)) {

            title = item.optString("title", "Unknown");
            author = item.optString("author", "Unknown");
            description = item.optString("description", "");
            id = item.optString("project_id", "");
            slug = item.optString("slug", "");
            icon = item.optString("icon_url", "");
            downloads = item.optInt("downloads", 0);

        } else {

            title = item.optString("name", "Unknown");
            description = item.optString("summary", "");
            id = item.optString("id", "");

            JSONArray authors = item.optJSONArray("authors");

            author = authors != null && authors.length() > 0
                    ? authors.optJSONObject(0).optString("name", "Unknown")
                    : "Unknown";

            slug = item.optString("slug", "");

            JSONObject logo = item.optJSONObject("logo");

            icon = logo == null
                    ? ""
                    : logo.optString("url", "");

            downloads = item.optInt("downloadCount", 0);
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(11, 33, 52));
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), Color.rgb(0, 183, 255));

        card.setBackground(bg);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        -1,
                        -2
                );

        params.setMargins(0, dp(6), 0, dp(8));

        card.setLayoutParams(params);

        TextView category = makeText(
                getCategoryLabel(),
                11,
                true
        );

        category.setTextColor(Color.rgb(0, 217, 154));

        TextView titleView = makeText(
                title,
                17,
                true
        );

        TextView authorView = makeText(
                "by " + author,
                12,
                false
        );

        TextView descriptionView = makeText(
                description,
                13,
                false
        );

        descriptionView.setMaxLines(3);

        TextView downloadsView = makeText(
                "Downloads: " + downloads,
                12,
                false
        );

        Button details = new Button(this);
        details.setText("VIEW DETAILS");
        details.setTextColor(Color.rgb(0, 217, 154));
        details.setBackgroundResource(R.drawable.sj_menu_button);

        details.setOnClickListener(v -> {

            Intent intent = new Intent(
                    BrowseContentActivity.this,
                    ContentProjectDetailsActivity.class
            );

            intent.putExtra("project_id", id);
            intent.putExtra("project_slug", slug);
            intent.putExtra("project_title", title);
            intent.putExtra("project_source", source);
            intent.putExtra("project_icon", icon);
            intent.putExtra("content_type", selectedType);

            startActivity(intent);
        });

        card.addView(category);
        card.addView(titleView);
        card.addView(authorView);
        card.addView(descriptionView);
        card.addView(downloadsView);
        card.addView(details);

        resultContainer.addView(card);
    }

    private String getCategoryLabel() {

        if ("shader".equals(selectedType)) {
            return "☀ SHADER PACK";
        }

        if ("resourcepack".equals(selectedType)) {
            return "📦 RESOURCE PACK";
        }

        if ("modpack".equals(selectedType)) {
            return "📚 MODPACK";
        }

        return "🧩 MOD";
    }

    private TextView makeText(
            String value,
            int size,
            boolean bold
    ) {

        TextView text = new TextView(this);

        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(Color.rgb(234, 244, 255));

        if (bold) {
            text.setTypeface(null, Typeface.BOLD);
        }

        text.setPadding(0, dp(3), 0, dp(3));

        return text;
    }

    private int dp(float value) {
        return (int) (value *
                getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}

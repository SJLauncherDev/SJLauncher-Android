package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

public class InstanceContentActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(findViewById(R.id.btnAccount), this);
    }


    private Button btnAccount;
    private Button btnBrowse;
    private Button btnUpload;
    private Button btnCheckUpdates;
    private Button btnFilter;

    private Button btnMods;
    private Button btnShaderPacks;
    private Button btnResourcePacks;
    private Button btnModpacks;

    private EditText editSearch;
    private TextView txtInstanceName;
    private TextView txtNoMods;

    private String selectedCategory = "mods";
    private String filterMode = "All";

    private static final int REQUEST_UPLOAD = 501;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_instance_content);

        bindViews();
        loadInstanceName();
        setupListeners();
        updateCategorySelection();
    }

    private void bindViews() {
        btnAccount = findViewById(R.id.btnAccount);
        AccountDisplayHelper.bind(btnAccount, this);
        btnBrowse = findViewById(R.id.btnBrowse);
        btnUpload = findViewById(R.id.btnUpload);
        btnCheckUpdates = findViewById(R.id.btnCheckUpdates);
        btnFilter = findViewById(R.id.btnFilter);

        btnMods = findViewById(R.id.btnMods);
        btnShaderPacks = findViewById(R.id.btnShaderPacks);
        btnResourcePacks = findViewById(R.id.btnResourcePacks);
        btnModpacks = findViewById(R.id.btnModpacks);

        editSearch = findViewById(R.id.editSearch);
        txtInstanceName = findViewById(R.id.txtInstanceName);
        txtNoMods = findViewById(R.id.txtNoMods);
    }

    private void loadInstanceName() {
        String instanceName = getSharedPreferences(
                "SJLauncher",
                MODE_PRIVATE
        ).getString("selected_instance", "Selected Instance");

        if (instanceName == null || instanceName.trim().isEmpty()) {
            instanceName = "Selected Instance";
        }

        txtInstanceName.setText(instanceName);
    }

    private void setupListeners() {

        btnAccount.setOnClickListener(v ->
                startActivity(new Intent(
                        InstanceContentActivity.this,
                        AddAccountActivity.class
                ))
        );

        btnBrowse.setOnClickListener(v -> openBrowseContent());

        btnUpload.setOnClickListener(v -> openUploadPicker());

        btnCheckUpdates.setOnClickListener(v ->
                Toast.makeText(
                        this,
                        "Update checking is not connected yet",
                        Toast.LENGTH_SHORT
                ).show()
        );

        btnFilter.setOnClickListener(v -> showFilterMenu());

        btnMods.setOnClickListener(v -> {
            selectedCategory = "mods";
            updateCategorySelection();
            updateEmptyMessage();
        });

        btnShaderPacks.setOnClickListener(v -> {
            selectedCategory = "shaders";
            updateCategorySelection();
            updateEmptyMessage();
        });

        btnResourcePacks.setOnClickListener(v -> {
            selectedCategory = "resourcepacks";
            updateCategorySelection();
            updateEmptyMessage();
        });

        btnModpacks.setOnClickListener(v -> {
            selectedCategory = "modpacks";
            updateCategorySelection();
            updateEmptyMessage();
        });

        editSearch.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || actionId == EditorInfo.IME_ACTION_GO) {

                openBrowseContent();
                return true;
            }

            return false;
        });
    }

    private void updateCategorySelection() {
        setSelected(btnMods, "mods".equals(selectedCategory));
        setSelected(btnShaderPacks, "shaders".equals(selectedCategory));
        setSelected(btnResourcePacks,
                "resourcepacks".equals(selectedCategory));
        setSelected(btnModpacks,
                "modpacks".equals(selectedCategory));
    }

    private void setSelected(Button button, boolean selected) {
        button.setBackgroundResource(
                selected
                        ? R.drawable.sj_content_tab_selected
                        : R.drawable.sj_content_tab
        );

        button.setTextColor(
                selected
                        ? 0xFF071A2B
                        : 0xFFD9F4FF
        );
    }

    private void updateEmptyMessage() {
        if ("shaders".equals(selectedCategory)) {
            txtNoMods.setText("No shaderpacks found.");
        } else if ("resourcepacks".equals(selectedCategory)) {
            txtNoMods.setText("No resourcepacks found.");
        } else if ("modpacks".equals(selectedCategory)) {
            txtNoMods.setText("Browse available modpacks.");
        } else {
            txtNoMods.setText("No mods found.");
        }
    }

    private void showFilterMenu() {
        PopupMenu popup = new PopupMenu(this, btnFilter);

        popup.getMenu().add("All");
        popup.getMenu().add("Installed");
        popup.getMenu().add("Updates available");

        popup.setOnMenuItemClickListener(item -> {
            filterMode = item.getTitle().toString();
            btnFilter.setText(filterMode);

            if ("Installed".equals(filterMode)) {
                txtNoMods.setText("No installed content found.");
            } else if ("Updates available".equals(filterMode)) {
                txtNoMods.setText("No updates available.");
            } else {
                updateEmptyMessage();
            }

            return true;
        });

        popup.show();
    }

    // Open internal SJ Launcher Browse Content screen
    private void openBrowseContent() {

        String query = editSearch.getText().toString().trim();

        String apiCategory;

        if ("shaders".equals(selectedCategory)) {
            apiCategory = "shader";
        } else if ("resourcepacks".equals(selectedCategory)) {
            apiCategory = "resourcepack";
        } else if ("modpacks".equals(selectedCategory)) {
            apiCategory = "modpack";
        } else {
            apiCategory = "mod";
        }

        Intent intent = new Intent(
                InstanceContentActivity.this,
                BrowseContentActivity.class
        );

        intent.putExtra("content_type", apiCategory);
        intent.putExtra("search_query", query);

        startActivity(intent);
    }

    private void openUploadPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        try {
            startActivityForResult(intent, REQUEST_UPLOAD);
        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Unable to open file picker",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_UPLOAD
                && resultCode == RESULT_OK
                && data != null
                && data.getData() != null) {

            Uri selectedFile = data.getData();

            Toast.makeText(
                    this,
                    "File selected. Mod installation is not connected yet.",
                    Toast.LENGTH_LONG
            ).show();

            android.util.Log.d(
                    "SJLauncher",
                    "Selected file: " + selectedFile
            );
        }
    }
}

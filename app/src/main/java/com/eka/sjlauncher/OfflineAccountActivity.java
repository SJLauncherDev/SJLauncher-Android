package com.eka.sjlauncher;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class OfflineAccountActivity extends Activity {

    private static final String PREFS_NAME = "SJLauncher";
    private static final String ACCOUNTS_KEY = "accounts";

    private EditText username;
    private Button btnSave;
    private Button btnBack;
    private Button btnHome;

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_offline_account);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        username = findViewById(R.id.username);
        btnSave = findViewById(R.id.btnSave);
        btnBack = findViewById(R.id.btnBack);
        btnHome = findViewById(R.id.btnHome);

        // Previously selected offline username
        String savedName = prefs.getString("offline_username", "");
        if (!savedName.isEmpty()) {
            username.setText(savedName);
            username.setSelection(savedName.length());
        }

        btnBack.setOnClickListener(v -> finish());
        btnHome.setOnClickListener(v -> finish());

        btnSave.setOnClickListener(v -> saveOfflineAccount());
    }

    private void saveOfflineAccount() {

        String name = username.getText().toString().trim();

        if (!name.matches("[A-Za-z0-9_]{3,16}")) {
            username.setError(
                    "Use 3-16 letters, numbers or underscores"
            );
            username.requestFocus();
            return;
        }

        JSONArray accounts = getAccounts();
        boolean exists = false;

        for (int i = 0; i < accounts.length(); i++) {

            JSONObject item = accounts.optJSONObject(i);

            if (item == null) continue;

            if ("offline".equalsIgnoreCase(
                    item.optString("type", ""))
                    && name.equalsIgnoreCase(
                    item.optString("name", ""))) {

                exists = true;
                break;
            }
        }

        if (!exists) {
            try {
                JSONObject account = new JSONObject();
                account.put("type", "offline");
                account.put("name", name);
                accounts.put(account);

            } catch (JSONException e) {
                Toast.makeText(
                        this,
                        "Unable to create account",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }
        }

        boolean saved = prefs.edit()
                .putString(ACCOUNTS_KEY, accounts.toString())
                .putString("selected_account_name", name)
                .putString("selected_account_type", "offline")
                .putString("offline_username", name)
                .commit();

        if (!saved) {
            Toast.makeText(
                    this,
                    "Unable to save account",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Toast.makeText(
                this,
                exists
                        ? "Account selected: " + name
                        : "Account created: " + name,
                Toast.LENGTH_SHORT
        ).show();

        setResult(RESULT_OK);
        finish();
    }

    private JSONArray getAccounts() {

        try {
            return new JSONArray(
                    prefs.getString(ACCOUNTS_KEY, "[]")
            );
        } catch (JSONException e) {
            return new JSONArray();
        }
    }
}

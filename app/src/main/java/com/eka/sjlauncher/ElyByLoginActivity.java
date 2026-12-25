package com.eka.sjlauncher;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ElyByLoginActivity extends Activity {

    private static final String PREFS_NAME = "SJLauncher";
    private static final String ACCOUNTS_KEY = "accounts";
    private static final String SELECTED_NAME = "selected_account_name";
    private static final String SELECTED_TYPE = "selected_account_type";

    private static final String AUTH_URL =
            "https://authserver.ely.by/auth/authenticate";

    private EditText edtUsername;
    private EditText edtPassword;
    private Button btnLogin;
    private Button btnBack;
    private TextView txtStatus;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private SharedPreferences prefs;

    private final int BG = Color.rgb(7, 26, 43);
    private final int PANEL = Color.rgb(11, 33, 52);
    private final int GREEN = Color.rgb(0, 214, 165);
    private final int TEXT = Color.rgb(217, 244, 255);
    private final int MUTED = Color.rgb(160, 184, 200);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ely_by_login);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        edtUsername = findViewById(R.id.edtElyUsername);
        edtPassword = findViewById(R.id.edtElyPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnBack = findViewById(R.id.btnBack);
        txtStatus = findViewById(R.id.txtStatus);

        btnBack.setOnClickListener(v -> finish());
        btnLogin.setOnClickListener(v -> login());
    }

    private void login() {

        String username = edtUsername.getText().toString().trim();
        String password = edtPassword.getText().toString();

        if (username.isEmpty()) {
            edtUsername.setError("Enter your Ely.by username or email");
            edtUsername.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            edtPassword.setError("Enter your password");
            edtPassword.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        btnLogin.setText("Signing in...");

        if (txtStatus != null) {
            txtStatus.setText("Connecting to Ely.by...");
        }

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {
                JSONObject agent = new JSONObject();
                agent.put("name", "Minecraft");
                agent.put("version", 1);

                JSONObject request = new JSONObject();
                request.put("username", username);
                request.put("password", password);
                request.put("agent", agent);
                request.put("requestUser", true);
                request.put(
                        "clientToken",
                        UUID.randomUUID().toString().replace("-", "")
                );

                URL url = new URL(AUTH_URL);
                connection = (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setDoOutput(true);

                connection.setRequestProperty(
                        "Content-Type", "application/json; charset=UTF-8"
                );

                connection.setRequestProperty(
                        "Accept", "application/json"
                );

                byte[] body = request.toString()
                        .getBytes(StandardCharsets.UTF_8);

                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body);
                }

                int status = connection.getResponseCode();

                InputStream stream =
                        status >= 200 && status < 300
                                ? connection.getInputStream()
                                : connection.getErrorStream();

                StringBuilder responseText = new StringBuilder();

                if (stream != null) {
                    try (BufferedReader reader =
                                 new BufferedReader(
                                         new InputStreamReader(
                                                 stream,
                                                 StandardCharsets.UTF_8))) {

                        String line;

                        while ((line = reader.readLine()) != null) {
                            responseText.append(line);
                        }
                    }
                }

                JSONObject response =
                        new JSONObject(responseText.toString());

                if (status < 200 || status >= 300) {
                    String error = response.optString(
                            "errorMessage",
                            response.optString(
                                    "error",
                                    "Login failed (HTTP " + status + ")"
                            )
                    );

                    throw new Exception(error);
                }

                String accessToken =
                        response.optString("accessToken", "");

                JSONObject profile =
                        response.optJSONObject("selectedProfile");

                if (accessToken.isEmpty() || profile == null) {
                    throw new Exception(
                            "No selected Minecraft profile found."
                    );
                }

                String profileName = profile.optString("name", "");
                String profileId = profile.optString("id", "");

                if (profileName.isEmpty() || profileId.isEmpty()) {
                    throw new Exception("Minecraft profile is incomplete.");
                }

                saveAccount(
                        username,
                        profileName,
                        profileId,
                        accessToken
                );

                runOnUiThread(() -> {

                    Toast.makeText(
                            this,
                            "Ely.by account saved: " + profileName,
                            Toast.LENGTH_LONG
                    ).show();

                    setResult(Activity.RESULT_OK);
                    finish();
                });

            } catch (Exception e) {

                String message = e.getMessage();

                runOnUiThread(() -> {

                    btnLogin.setEnabled(true);
                    btnLogin.setText("Login with Ely.by");

                    if (txtStatus != null) {
                        txtStatus.setText("Login failed. Check your details.");
                    }

                    Toast.makeText(
                            this,
                            "Ely.by login failed: "
                                    + (message == null
                                    ? "Unknown error" : message),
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

    private void saveAccount(
            String loginName,
            String profileName,
            String profileId,
            String accessToken
    ) throws Exception {

        SecureTokenStore.save(this, profileId, accessToken);

        JSONArray oldAccounts;

        try {
            oldAccounts = new JSONArray(
                    prefs.getString(ACCOUNTS_KEY, "[]")
            );
        } catch (Exception e) {
            oldAccounts = new JSONArray();
        }

        JSONArray updatedAccounts = new JSONArray();
        boolean replaced = false;

        for (int i = 0; i < oldAccounts.length(); i++) {

            JSONObject old = oldAccounts.optJSONObject(i);
            if (old == null) continue;

            // Remove the unused legacy client token from every Ely.by record.
            if ("ely.by".equalsIgnoreCase(old.optString("type", ""))) {
                old.remove("clientToken");
            }

            boolean same = "ely.by".equalsIgnoreCase(
                    old.optString("type", "")
            ) && profileId.equalsIgnoreCase(
                    old.optString("uuid", "")
            );

            if (same) {

                if (!replaced) {
                    updatedAccounts.put(createAccount(
                            loginName,
                            profileName,
                            profileId,
                            accessToken
                    ));

                    replaced = true;
                }

            } else {
                updatedAccounts.put(old);
            }
        }

        if (!replaced) {
            updatedAccounts.put(createAccount(
                    loginName,
                    profileName,
                    profileId,
                    accessToken
            ));
        }

        boolean saved = prefs.edit()
                .putString(ACCOUNTS_KEY, updatedAccounts.toString())
                .putString(SELECTED_NAME, profileName)
                .putString(SELECTED_TYPE, "ely.by")
                .remove("offline_username")
                .commit();

        if (!saved) {
            throw new Exception("Unable to save account.");
        }
    }

    private JSONObject createAccount(
            String loginName,
            String profileName,
            String profileId,
            String accessToken
    ) throws Exception {

        JSONObject account = new JSONObject();

        account.put("type", "ely.by");
        account.put("name", profileName);
        account.put("login", loginName);
        account.put("uuid", profileId);
        account.put("authServer", "https://authserver.ely.by");

        return account;
    }

    private GradientDrawable createBackground(
            int color,
            int strokeColor,
            int radius
    ) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private int dp(int value) {
        return (int) (
                value * getResources().getDisplayMetrics().density + 0.5f
        );
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}

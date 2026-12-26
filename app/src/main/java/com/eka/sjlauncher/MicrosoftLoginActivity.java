package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.widget.Toast;

import com.microsoft.identity.client.AuthenticationCallback;
import com.microsoft.identity.client.IAuthenticationResult;
import com.microsoft.identity.client.IAccount;
import com.microsoft.identity.client.IMultipleAccountPublicClientApplication;
import com.microsoft.identity.client.IPublicClientApplication;
import com.microsoft.identity.client.PublicClientApplication;
import com.microsoft.identity.client.AcquireTokenParameters;
import com.microsoft.identity.client.exception.MsalException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;

public class MicrosoftLoginActivity extends Activity {

    private IMultipleAccountPublicClientApplication msalApp;
    private boolean signInStarted = false;

    private static final String PREFS_NAME = "SJLauncher";
    private static final String ACCOUNTS_KEY = "accounts";
    private static final String SELECTED_NAME = "selected_account_name";
    private static final String SELECTED_TYPE = "selected_account_type";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        PublicClientApplication.createMultipleAccountPublicClientApplication(
                getApplicationContext(),
                R.raw.msal_config,
                new IPublicClientApplication
                        .IMultipleAccountApplicationCreatedListener() {

                    @Override
                    public void onCreated(
                            IMultipleAccountPublicClientApplication application) {

                        msalApp = application;

                        if (!isFinishing() && !signInStarted) {
                            signInMicrosoft();
                        }
                    }

                    @Override
                    public void onError(MsalException exception) {
                        showError("Microsoft setup failed", exception);
                    }
                }
        );
    }

    private void signInMicrosoft() {

        if (msalApp == null || signInStarted || isFinishing()) {
            return;
        }

        signInStarted = true;

        AcquireTokenParameters parameters =
                new AcquireTokenParameters.Builder()
                        .startAuthorizationFromActivity(this)
                        .withScopes(Arrays.asList("XboxLive.signin"))
                        .withCallback(new AuthenticationCallback() {

                            @Override
                            public void onSuccess(
                                    IAuthenticationResult result) {

                                runOnUiThread(() ->
                                        handleMicrosoftSuccess(result));
                            }

                            @Override
                            public void onError(MsalException exception) {
                                showError("Microsoft login failed", exception);
                            }

                            @Override
                            public void onCancel() {
                                runOnUiThread(() -> {
                                    Toast.makeText(
                                            MicrosoftLoginActivity.this,
                                            "Login cancelled",
                                            Toast.LENGTH_SHORT
                                    ).show();
                                    finish();
                                });
                            }
                        })
                        .build();

        msalApp.acquireToken(parameters);
    }

    private void handleMicrosoftSuccess(
            IAuthenticationResult result) {

        if (result == null || result.getAccount() == null) {
            showMessage("Microsoft account unavailable");
            return;
        }

        String microsoftToken = result.getAccessToken();

        if (microsoftToken == null || microsoftToken.isEmpty()) {
            showMessage("Xbox access token unavailable");
            return;
        }

        IAccount account = result.getAccount();

        String microsoftUsername = account.getUsername();

        if (microsoftUsername == null
                || microsoftUsername.trim().isEmpty()) {
            microsoftUsername = account.getId();
        }

        if (microsoftUsername == null
                || microsoftUsername.trim().isEmpty()) {
            showMessage("Microsoft account name unavailable");
            return;
        }

        final String finalMicrosoftUsername =
                microsoftUsername.trim();
        final String microsoftAccountId = account.getId();

        MinecraftAuthManager.login(
                microsoftToken,
                new MinecraftAuthManager.Callback() {

                    @Override
                    public void onSuccess(
                            MinecraftLogin.MinecraftAccount minecraftAccount) {

                        saveAuthenticatedAccount(
                                finalMicrosoftUsername,
                                microsoftAccountId,
                                minecraftAccount
                        );
                    }

                    @Override
                    public void onError(Exception error) {
                        // Authentication exceptions can contain server response
                        // data. Do not write or display raw details to the user.
                        android.util.Log.w(
                                "SJMicrosoftLogin",
                                "Minecraft authentication failed: "
                                        + error.getClass().getSimpleName()
                        );
                        showMessage(
                                "Minecraft authentication failed. Check your connection and try again."
                        );
                    }
                }
        );
    }

    private void saveAuthenticatedAccount(
            String microsoftUsername,
            String microsoftAccountId,
            MinecraftLogin.MinecraftAccount minecraftAccount) {

        try {
            if (minecraftAccount == null
                    || minecraftAccount.accessToken == null
                    || minecraftAccount.uuid == null
                    || minecraftAccount.username == null) {
                showMessage("Minecraft account data unavailable");
                return;
            }

            // Store Minecraft token encrypted using Android Keystore.
            SecureTokenStore.save(
                    this,
                    minecraftAccount.uuid,
                    minecraftAccount.accessToken
            );

            SharedPreferences prefs =
                    getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

            JSONArray oldAccounts;

            try {
                oldAccounts = new JSONArray(
                        prefs.getString(ACCOUNTS_KEY, "[]"));
            } catch (Exception e) {
                oldAccounts = new JSONArray();
            }

            JSONArray updatedAccounts = new JSONArray();
            boolean accountUpdated = false;

            for (int i = 0; i < oldAccounts.length(); i++) {

                JSONObject item = oldAccounts.optJSONObject(i);

                if (item == null) {
                    continue;
                }

                String oldType = item.optString("type", "");

                String oldMicrosoftUsername =
                        item.optString(
                                "microsoft_username",
                                item.optString("name", "")
                        );
                String oldMicrosoftAccountId =
                        item.optString("msal_account_id", "");

                boolean sameMicrosoftAccount =
                        "microsoft".equalsIgnoreCase(oldType)
                        && ((microsoftAccountId != null
                                && !microsoftAccountId.trim().isEmpty()
                                && microsoftAccountId.equals(oldMicrosoftAccountId))
                            || microsoftUsername.equalsIgnoreCase(oldMicrosoftUsername));

                if (sameMicrosoftAccount && !accountUpdated) {

                    item.put("type", "microsoft");
                    item.put("name", microsoftUsername);
                    item.put("microsoft_username", microsoftUsername);
                    if (microsoftAccountId != null) {
                        item.put("msal_account_id", microsoftAccountId);
                    }
                    item.put("minecraft_username",
                            minecraftAccount.username);
                    item.put("minecraft_uuid",
                            minecraftAccount.uuid);
                    item.put("minecraft_xuid",
                            minecraftAccount.xuid == null ? "" : minecraftAccount.xuid);

                    updatedAccounts.put(item);
                    accountUpdated = true;

                } else if (!sameMicrosoftAccount) {
                    updatedAccounts.put(item);
                }
            }

            if (!accountUpdated) {

                JSONObject newAccount = new JSONObject();

                newAccount.put("type", "microsoft");
                newAccount.put("name", microsoftUsername);
                newAccount.put("microsoft_username", microsoftUsername);
                if (microsoftAccountId != null) {
                    newAccount.put("msal_account_id", microsoftAccountId);
                }
                newAccount.put("minecraft_username",
                        minecraftAccount.username);
                newAccount.put("minecraft_uuid",
                        minecraftAccount.uuid);
                newAccount.put("minecraft_xuid",
                        minecraftAccount.xuid == null ? "" : minecraftAccount.xuid);

                updatedAccounts.put(newAccount);
            }

            boolean saved = prefs.edit()
                    .putString(ACCOUNTS_KEY, updatedAccounts.toString())
                    .putString(SELECTED_NAME, microsoftUsername)
                    .putString(SELECTED_TYPE, "microsoft")
                    .remove("offline_username")
                    .commit();
            if (!saved) {
                throw new IllegalStateException("Could not persist Microsoft account selection.");
            }

            Toast.makeText(
                    this,
                    "Minecraft account authenticated: "
                            + minecraftAccount.username,
                    Toast.LENGTH_LONG
            ).show();

            setResult(Activity.RESULT_OK);
            finish();

        } catch (Exception e) {
            android.util.Log.w(
                    "SJMicrosoftLogin",
                    "Unable to save Minecraft account ("
                            + e.getClass().getSimpleName() + ")"
            );
            showMessage("Unable to save Minecraft account. Please try again.");
        }
    }

    private void showError(
            String title,
            MsalException exception) {

        // MSAL exception messages and causes may contain provider response data.
        // Keep diagnostics and the user-visible message to a stable error code only.
        String errorCode = exception.getErrorCode();
        android.util.Log.w(
                "SJMicrosoftLogin",
                title + " (error code: "
                        + (errorCode == null ? "unavailable" : errorCode)
                        + ")"
        );

        showDetailedError(
                title,
                "Microsoft sign-in could not be completed. "
                        + "Please check your connection and try again."
                        + (errorCode == null || errorCode.isEmpty()
                        ? "" : "\n\nError code: " + errorCode)
        );
    }

    private void showMessage(String message) {
        showDetailedError("Microsoft Login", message);
    }

    /** Shows a generic authentication error without exposing provider response data. */
    private void showDetailedError(String title, String details) {

        runOnUiThread(() -> {

            if (isFinishing() || isDestroyed()) {
                return;
            }

            TextView errorText = new TextView(this);
            errorText.setText(details == null ? "Unknown error" : details);
            errorText.setTextIsSelectable(true);
            errorText.setTextSize(13);
            errorText.setTextColor(Color.WHITE);
            errorText.setPadding(32, 24, 32, 24);

            ScrollView scrollView = new ScrollView(this);
            scrollView.setFillViewport(true);
            scrollView.addView(
                    errorText,
                    new ScrollView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    )
            );

            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setView(scrollView)
                    .setPositiveButton("Close", (d, which) -> finish())
                    .setNeutralButton("Copy Error", null)
                    .setCancelable(false)
                    .create();

            dialog.setOnShowListener(ignored -> {

                Button copyButton = dialog.getButton(
                        AlertDialog.BUTTON_NEUTRAL
                );

                copyButton.setOnClickListener(v -> {

                    ClipboardManager clipboard =
                            (ClipboardManager) getSystemService(
                                    Context.CLIPBOARD_SERVICE
                            );

                    if (clipboard != null) {
                        clipboard.setPrimaryClip(
                                ClipData.newPlainText(
                                        "SJ Launcher Authentication Error",
                                        details == null ? "Unknown error" : details
                                )
                        );

                        Toast.makeText(
                                this,
                                "Full error copied",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
            });

            dialog.show();
        });
    }

}
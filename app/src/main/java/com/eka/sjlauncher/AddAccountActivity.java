package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AddAccountActivity extends Activity {

    private Button btnMicrosoft, btnElyBy, btnOffline;
    private Button btnSavedAccount, btnBack, btnImportSkin;

    private TextView txtAccountTitle;
    private TextView txtAccountSection;
    private TextView txtSkinSection;
    private TextView txtSteveSkin;

    private FrameLayout skinPreviewContainer;
    private StevePreviewView stevePreview;

    private SharedPreferences prefs;
    private View rootView;
    private PopupWindow activePopup;

    private static final String PREFS_NAME = "SJLauncher";
    private static final String ACCOUNTS_KEY = "accounts";
    private static final String SELECTED_NAME = "selected_account_name";
    private static final String SELECTED_TYPE = "selected_account_type";
    private static final int REQUEST_SKIN = 501;

    private final int BG = Color.rgb(7, 26, 43);
    private final int PANEL = Color.rgb(11, 33, 52);
    private final int GREEN = Color.rgb(0, 214, 165);
    private final int TEXT = Color.rgb(217, 244, 255);
    private final int MUTED = Color.rgb(160, 184, 200);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_account);
prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        rootView = findViewById(R.id.addAccountRoot);

        txtAccountTitle = findViewById(R.id.txtAccountTitle);
        txtAccountSection = findViewById(R.id.txtAccountSection);
        txtSkinSection = findViewById(R.id.txtSkinSection);
        txtSteveSkin = findViewById(R.id.txtSteveSkin);

        btnMicrosoft = findViewById(R.id.btnMicrosoft);
        btnElyBy = findViewById(R.id.btnElyBy);
        btnOffline = findViewById(R.id.btnOffline);
        btnSavedAccount = findViewById(R.id.btnSavedAccount);
        btnBack = findViewById(R.id.btnBack);
        btnImportSkin = findViewById(R.id.btnImportSkin);

        skinPreviewContainer = findViewById(R.id.skinPreviewContainer);

        updateAccountDisplay();
        setupSkinPreview();
        applyAccountLabels();

        btnMicrosoft.setOnClickListener(v ->
                startActivity(new Intent(
                        this, MicrosoftLoginActivity.class)));

        btnElyBy.setOnClickListener(v ->
                startActivity(new Intent(
                        this, ElyByLoginActivity.class)));

        btnOffline.setOnClickListener(v ->
                startActivity(new Intent(
                        this, OfflineAccountActivity.class)));

        btnSavedAccount.setOnClickListener(v ->
                showSavedAccountsPopup());

        btnBack.setOnClickListener(v -> finish());

        btnImportSkin.setOnClickListener(v -> importSkin());
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (prefs != null && txtAccountTitle != null) {
            updateAccountDisplay();
            applyAccountLabels();
        }
    }

    private void applyAccountLabels() {

        setLabel(
                btnMicrosoft,
                "Microsoft Account"
        );

        setLabel(
                btnElyBy,
                "Ely.by Account"
        );

        setLabel(
                btnOffline,
                "Offline Account"
        );

        setLabel(
                btnSavedAccount,
                "Saved Account"
        );

        setLabel(
                txtAccountSection,
                "Account"
        );

        setLabel(
                txtSkinSection,
                "Skin"
        );

        setLabel(
                txtSteveSkin,
                "Steve Skin"
        );

        setLabel(
                btnImportSkin,
                "Import Skin"
        );
    }

    private void updateAccountDisplay() {
        AccountDisplayHelper.bind(txtAccountTitle, this);
    }

    private void setupSkinPreview() {

        stevePreview = new StevePreviewView(this);

        skinPreviewContainer.addView(
                stevePreview,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        String skinUri =
                prefs.getString("custom_skin_uri", null);

        if (skinUri != null && !skinUri.isEmpty()) {
            stevePreview.setSkinUri(Uri.parse(skinUri));
        }
    }

    private void importSkin() {

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/png");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        );

        startActivityForResult(intent, REQUEST_SKIN);
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_SKIN
                && resultCode == RESULT_OK
                && data != null
                && data.getData() != null) {

            Uri uri = data.getData();

            try {
                getContentResolver().takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                );

                prefs.edit()
                        .putString("custom_skin_uri", uri.toString())
                        .apply();

                if (stevePreview != null) {
                    stevePreview.setSkinUri(uri);
                }

                Toast.makeText(
                        this,
                        "Skin selected",
                        Toast.LENGTH_SHORT
                ).show();

            } catch (Exception e) {
                Toast.makeText(
                        this,
                        "Unable to load skin",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }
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

    private void saveAccounts(JSONArray accounts) {

        prefs.edit()
                .putString(ACCOUNTS_KEY, accounts.toString())
                .apply();
    }

    private String getAccountTypeName(String type) {

        if ("microsoft".equalsIgnoreCase(type)) {
            return "MICROSOFT ACCOUNT";
        }

        if ("ely.by".equalsIgnoreCase(type)
                || "elyby".equalsIgnoreCase(type)) {
            return "ELY.BY ACCOUNT";
        }

        if ("offline".equalsIgnoreCase(type)) {
            return "OFFLINE ACCOUNT";
        }

        return type.toUpperCase();
    }

    private void showSavedAccountsPopup() {

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));
        panel.setBackground(createBackground(PANEL, GREEN, 18));

        TextView title = new TextView(this);
        setLabel(title, "Saved Account");
        title.setTextColor(TEXT);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);

        panel.addView(
                title,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(42)));

        View divider = new View(this);
        divider.setBackgroundColor(GREEN);

        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(1));

        dividerParams.setMargins(0, dp(8), 0, dp(12));
        panel.addView(divider, dividerParams);

        ScrollView scrollView = new ScrollView(this);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(list);

        JSONArray accounts = getAccounts();

        if (accounts.length() == 0) {

            TextView empty = new TextView(this);
            setLabel(empty, "No saved accounts");
            empty.setTextColor(MUTED);
            empty.setTextSize(15);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(25), 0, dp(25));

            list.addView(empty);

        } else {

            for (int i = 0; i < accounts.length(); i++) {

                JSONObject account = accounts.optJSONObject(i);
                if (account == null) continue;

                final String name =
                        account.optString("name", "Unknown");

                final String type =
                        account.optString("type", "unknown");

                final int index = i;

                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(dp(10), dp(8), dp(8), dp(8));
                row.setBackground(createBackground(BG, GREEN, 12));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                info.setPadding(dp(5), dp(5), dp(5), dp(5));

                TextView accountName = new TextView(this);
                accountName.setText(name);
                accountName.setTextColor(TEXT);
                accountName.setTextSize(16);
                accountName.setTypeface(null, Typeface.BOLD);

                TextView accountType = new TextView(this);
                setLabel(
                        accountType,
                        getAccountTypeName(type)
                );
                accountType.setTextColor(MUTED);
                accountType.setTextSize(11);

                info.addView(accountName);
                info.addView(accountType);

                LinearLayout.LayoutParams infoParams =
                        new LinearLayout.LayoutParams(
                                0,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                1);

                row.addView(info, infoParams);

                TextView selected = new TextView(this);
                setLabel(selected, "Select");
                selected.setTextColor(GREEN);
                selected.setTextSize(12);
                selected.setGravity(Gravity.CENTER);
                selected.setPadding(dp(8), dp(8), dp(8), dp(8));

                row.addView(selected);

                TextView delete = new TextView(this);
                delete.setText("×");
                delete.setTextColor(Color.rgb(255, 110, 110));
                delete.setTextSize(24);
                delete.setGravity(Gravity.CENTER);
                delete.setPadding(dp(10), 0, dp(5), 0);

                row.addView(delete);

                LinearLayout.LayoutParams rowParams =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);

                rowParams.setMargins(0, 0, 0, dp(9));
                list.addView(row, rowParams);

                String currentName =
                        prefs.getString(SELECTED_NAME, "");

                String currentType =
                        prefs.getString(SELECTED_TYPE, "");

                boolean isSelected =
                        name.equalsIgnoreCase(currentName)
                                && type.equalsIgnoreCase(currentType);

                if (isSelected) {
                    setLabel(selected, "Selected");
                    selected.setTextColor(GREEN);
                }

                row.setOnClickListener(v -> {

                    selectAccount(name, type);

                    Toast.makeText(
                            this,
                            "Account selected: " + name,
                            Toast.LENGTH_SHORT
                    ).show();

                    showSavedAccountsPopupRefresh();
                });

                delete.setOnClickListener(v -> deleteAccount(index));
            }
        }

        panel.addView(
                scrollView,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(260)));

        Button close = new Button(this);
        setLabel(close, "CLOSE");
        close.setTextColor(TEXT);
        close.setAllCaps(false);
        close.setBackground(createBackground(BG, GREEN, 12));

        LinearLayout.LayoutParams closeParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(48));

        closeParams.setMargins(0, dp(12), 0, 0);
        panel.addView(close, closeParams);

        PopupWindow popup = new PopupWindow(
                panel,
                Math.min(
                        getResources().getDisplayMetrics().widthPixels - dp(32),
                        dp(380)),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );

        popup.setBackgroundDrawable(
                new ColorDrawable(Color.TRANSPARENT));

        popup.setOutsideTouchable(true);
        popup.setElevation(dp(16));

        popup.setOnDismissListener(() -> {
            if (rootView != null) {
                rootView.setAlpha(1f);
            }
            activePopup = null;
        });

        close.setOnClickListener(v -> popup.dismiss());

        if (rootView != null) {
            rootView.setAlpha(0.55f);
        }

        activePopup = popup;

        popup.showAtLocation(
                rootView,
                Gravity.CENTER,
                0,
                0
        );
    }

    private void selectAccount(String name, String type) {

        SharedPreferences.Editor editor = prefs.edit()
                .putString(SELECTED_NAME, name)
                .putString(SELECTED_TYPE, type);

        if ("offline".equalsIgnoreCase(type)) {
            editor.putString("offline_username", name);
        } else {
            editor.remove("offline_username");
        }

        editor.apply();

        updateAccountDisplay();
    }

    private void deleteAccount(int index) {

        JSONArray accounts = getAccounts();

        if (index < 0 || index >= accounts.length()) {
            return;
        }

        JSONObject deleted = accounts.optJSONObject(index);

        if (deleted == null) return;

        String deletedName = deleted.optString("name", "");
        String deletedType = deleted.optString("type", "");

        String tokenAccountId = "microsoft".equalsIgnoreCase(deletedType)
                ? deleted.optString("minecraft_uuid", "")
                : ("ely.by".equalsIgnoreCase(deletedType)
                ? deleted.optString("uuid", "")
                : "");

        if (!tokenAccountId.trim().isEmpty()) {
            SecureTokenStore.delete(this, tokenAccountId);
        }

        JSONArray updated = new JSONArray();

        for (int i = 0; i < accounts.length(); i++) {
            if (i != index) {
                JSONObject item = accounts.optJSONObject(i);

                if (item != null) {
                    updated.put(item);
                }
            }
        }

        saveAccounts(updated);

        String currentName = prefs.getString(SELECTED_NAME, "");
        String currentType = prefs.getString(SELECTED_TYPE, "");

        boolean deletedSelected =
                deletedName.equalsIgnoreCase(currentName)
                        && deletedType.equalsIgnoreCase(currentType);

        if (deletedSelected) {

            if (updated.length() > 0) {

                JSONObject fallback = updated.optJSONObject(0);

                if (fallback != null) {
                    selectAccount(
                            fallback.optString("name", ""),
                            fallback.optString("type", "")
                    );
                }

            } else {

                prefs.edit()
                        .remove(SELECTED_NAME)
                        .remove(SELECTED_TYPE)
                        .remove("offline_username")
                        .apply();

                updateAccountDisplay();
            }
        }

        Toast.makeText(
                this,
                "Account deleted",
                Toast.LENGTH_SHORT
        ).show();

        showSavedAccountsPopupRefresh();
    }

    private void showSavedAccountsPopupRefresh() {

        if (activePopup != null && activePopup.isShowing()) {
            activePopup.dismiss();
        }

        showSavedAccountsPopup();
    }

    private GradientDrawable createBackground(
            int color,
            int strokeColor,
            int radius) {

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

        if (activePopup != null && activePopup.isShowing()) {
            activePopup.dismiss();
        }

        super.onDestroy();
    }
    private void setLabel(android.widget.TextView view, String value) {
        if (view != null) view.setText(value);
    }
}

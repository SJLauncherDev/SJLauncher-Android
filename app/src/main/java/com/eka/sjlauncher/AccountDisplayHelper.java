package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

public final class AccountDisplayHelper {

    private static final String PREFS_NAME = "SJLauncher";

    private AccountDisplayHelper() {
    }

    public static String getDisplayName(Context context) {
        if (context == null) {
            return "Add account";
        }

        SharedPreferences prefs = context.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
        );

        String type = normalize(prefs.getString(
                "selected_account_type", ""
        ));

        String selectedName = clean(prefs.getString(
                "selected_account_name", ""
        ));

        if ("offline".equals(type)) {
            String offline = clean(prefs.getString(
                    "offline_username", selectedName
            ));
            return offline.isEmpty() ? "Add account" : offline;
        }

        try {
            JSONArray accounts = new JSONArray(
                    prefs.getString("accounts", "[]")
            );

            for (int i = 0; i < accounts.length(); i++) {
                JSONObject account = accounts.optJSONObject(i);
                if (account == null || !type.equals(normalize(
                        account.optString("type", "")
                ))) {
                    continue;
                }

                String name = clean(account.optString("name", ""));
                String login = clean(account.optString(
                        "microsoft_username",
                        account.optString("login", "")
                ));

                boolean matches = selectedName.isEmpty()
                        || selectedName.equalsIgnoreCase(name)
                        || selectedName.equalsIgnoreCase(login);

                if (!matches) {
                    continue;
                }

                if ("microsoft".equals(type)) {
                    String minecraftName = clean(account.optString(
                            "minecraft_username", ""
                    ));
                    if (!minecraftName.isEmpty()) {
                        return minecraftName;
                    }
                }

                if (!name.isEmpty()) {
                    return name;
                }
            }
        } catch (Exception ignored) {
            // Fall back to the selected account label below.
        }

        return selectedName.isEmpty()
                ? "Add account"
                : selectedName;
    }

    public static void bind(TextView view, Context context) {
        if (view == null) {
            return;
        }

        view.setText(getDisplayName(context));
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
    }

    private static String normalize(String value) {
        String normalized = clean(value).toLowerCase(
                java.util.Locale.ROOT
        ).replace(".", "").replace("_", "")
                .replace("-", "").replace(" ", "");

        if ("ely".equals(normalized) || "elyby".equals(normalized)) {
            return "elyby";
        }
        if ("msa".equals(normalized)
                || "microsoftaccount".equals(normalized)) {
            return "microsoft";
        }
        return normalized;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}

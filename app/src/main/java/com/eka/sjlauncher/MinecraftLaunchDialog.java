package com.eka.sjlauncher;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public final class MinecraftLaunchDialog {

    private final Activity activity;

    private Dialog dialog;
    private TextView titleText;
    private TextView categoryText;
    private TextView progressText;
    private TextView fileText;
    private ProgressBar spinner;

    public MinecraftLaunchDialog(Activity activity) {
        this.activity = activity;
    }

    private int dp(float value) {
        return (int) (value * activity.getResources()
                .getDisplayMetrics().density);
    }

    private GradientDrawable background(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(3));
        return drawable;
    }

    public void show() {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        if (dialog != null && dialog.isShowing()) {
            return;
        }

        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24), dp(20), dp(24), dp(22));
        card.setBackground(background(Color.WHITE));

        titleText = new TextView(activity);
        titleText.setText("Minecraft Launch");
        titleText.setTextSize(20);
        titleText.setTextColor(Color.rgb(35, 35, 35));
        titleText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);

        card.addView(titleText);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(0, dp(28), 0, 0);

        spinner = new ProgressBar(
                activity,
                null,
                android.R.attr.progressBarStyleLarge
        );

        LinearLayout.LayoutParams spinnerParams =
                new LinearLayout.LayoutParams(dp(54), dp(54));

        spinnerParams.setMargins(0, 0, dp(26), 0);
        content.addView(spinner, spinnerParams);

        LinearLayout details = new LinearLayout(activity);
        details.setOrientation(LinearLayout.VERTICAL);

        categoryText = new TextView(activity);
        categoryText.setText("Preparing");
        categoryText.setTextSize(16);
        categoryText.setTextColor(Color.GRAY);

        progressText = new TextView(activity);
        progressText.setText("Preparing Minecraft...");
        progressText.setTextSize(16);
        progressText.setTextColor(Color.GRAY);

        fileText = new TextView(activity);
        fileText.setText("");
        fileText.setTextSize(14);
        fileText.setTextColor(Color.GRAY);

        details.addView(categoryText);
        details.addView(progressText);
        details.addView(fileText);

        content.addView(
                details,
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        card.addView(content);

        dialog.setContentView(card);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);

        Window window = dialog.getWindow();

        if (window != null) {
            window.setBackgroundDrawableResource(
                    android.R.color.transparent
            );

            WindowManager.LayoutParams params =
                    window.getAttributes();

            params.width = (int) (
                    activity.getResources()
                            .getDisplayMetrics().widthPixels * 0.87f
            );

            params.height = WindowManager.LayoutParams.WRAP_CONTENT;
            params.gravity = Gravity.CENTER;
            params.dimAmount = 0.70f;

            window.setAttributes(params);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        dialog.show();

        if (window != null) {
            window.setLayout(
                    (int) (
                            activity.getResources()
                                    .getDisplayMetrics().widthPixels * 0.87f
                    ),
                    WindowManager.LayoutParams.WRAP_CONTENT
            );
        }
    }

    public void setMessage(String message) {
        activity.runOnUiThread(() -> {
            if (dialog == null || !dialog.isShowing()) {
                return;
            }

            String stage = "Minecraft";
            String details = message == null ? "" : message;

            int newline = details.indexOf('\n');

            if (newline >= 0) {
                stage = details.substring(0, newline).trim();
                details = details.substring(newline + 1).trim();
            }

            categoryText.setText(stage);
            progressText.setText(details);
            fileText.setText("");
        });
    }

    public void update(
            String category,
            int current,
            int total,
            String fileName
    ) {
        activity.runOnUiThread(() -> {
            if (dialog == null || !dialog.isShowing()) {
                return;
            }

            categoryText.setText(category);

            progressText.setText(
                    current + "/" + total
            );

            fileText.setText(
                    fileName == null ? "" : fileName
            );
        });
    }

    public void dismiss() {
        activity.runOnUiThread(() -> {
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }

            dialog = null;
        });
    }
}

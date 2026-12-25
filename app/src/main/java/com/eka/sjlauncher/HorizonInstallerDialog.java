package com.eka.sjlauncher;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.graphics.Typeface;
import android.graphics.Color;
import android.util.TypedValue;

public final class HorizonInstallerDialog {

    private final Context context;
    private AlertDialog dialog;
    private TextView statusText;
    private ProgressBar progressBar;

    public HorizonInstallerDialog(Context context) {
        this.context = context;
    }

    private int dp(float value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()
        );
    }

    public void show(String status, boolean indeterminate, float progress) {
    if (dialog != null && dialog.isShowing()) {
        update(status, indeterminate, progress);
        return;
    }

    LinearLayout layout = new LinearLayout(context);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(dp(24), dp(12), dp(24), dp(20));

    statusText = new TextView(context);
    statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
    statusText.setTextColor(Color.DKGRAY);

    layout.addView(statusText);

    progressBar = new ProgressBar(
            context,
            null,
            android.R.attr.progressBarStyleHorizontal
    );

    LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(6)
            );

    params.topMargin = dp(20);
    layout.addView(progressBar, params);

    dialog = new AlertDialog.Builder(context)
            .setTitle("Setting up Horizon Engine")
            .setView(layout)
            .create();

    dialog.setCancelable(false);
    dialog.setCanceledOnTouchOutside(false);

    dialog.show();

    update(status, indeterminate, progress);
}

    public void update(
            String status,
            boolean indeterminate,
            float progress
    ) {
        if (statusText == null || progressBar == null) return;

        statusText.setText(status);

        progressBar.setIndeterminate(indeterminate);

        if (!indeterminate) {
            progressBar.setMax(100);
            progressBar.setProgress(
                    Math.max(0, Math.min(100, (int) (progress * 100)))
            );
        }
    }

    public void dismiss() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }

        dialog = null;
        statusText = null;
        progressBar = null;
    }
}
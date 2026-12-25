package com.kdt;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewPropertyAnimator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.eka.sjlauncher.R;

/**
 * SJ-native implementation of the small KDT side-panel API used by Mojo controls.
 * It preserves the original editor's side-panel interaction without importing Mojo's
 * unrelated launcher UI or native runtime.
 */
public abstract class SideDialogView {
    protected final Context mContext;
    protected final ViewGroup mParent;
    protected final View mDialogContent;
    private final FrameLayout mOverlay;
    private final LinearLayout mPanel;
    private final DefocusableScrollView mScrollView;
    private boolean mVisible;
    private boolean mInflated;
    private boolean mFromRight = true;

    protected SideDialogView(Context context, ViewGroup parent, int contentLayout) {
        if (context == null || parent == null) throw new IllegalArgumentException("Context and parent are required");
        mContext = context;
        mParent = parent;

        mOverlay = new FrameLayout(context);
        mOverlay.setBackgroundColor(Color.TRANSPARENT);
        mOverlay.setClickable(true);
        mOverlay.setVisibility(View.GONE);

        mPanel = new LinearLayout(context);
        mPanel.setOrientation(LinearLayout.VERTICAL);
        mPanel.setBackgroundColor(Color.rgb(11, 33, 52));
        mPanel.setElevation(dp(12));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(dp(280),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END | Gravity.CENTER_VERTICAL);
        mOverlay.addView(mPanel, panelParams);

        TextView title = new TextView(context);
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setPadding(dp(16), dp(10), dp(16), dp(10));
        title.setVisibility(View.GONE);
        mPanel.addView(title, new LinearLayout.LayoutParams(-1, -2));

        mScrollView = new DefocusableScrollView(context);
        mScrollView.setId(R.id.side_dialog_scrollview);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        mPanel.addView(mScrollView, scrollParams);

        View content = android.view.LayoutInflater.from(context).inflate(contentLayout, mScrollView, false);
        mScrollView.addView(content, new DefocusableScrollView.LayoutParams(-1, -2));
        mDialogContent = mPanel;

        mOverlay.setOnClickListener(v -> disappear(false));
        mPanel.setOnClickListener(v -> { /* consume taps so they do not close the panel */ });
    }

    protected void onInflate() {}
    protected void onDestroy() {}

    protected final boolean isAtRight() { return mFromRight; }

    public void appear(boolean fromRight) {
        if (!mInflated) {
            mInflated = true;
            onInflate();
        }
        mFromRight = fromRight;
        if (mOverlay.getParent() == null) {
            if (mParent instanceof FrameLayout) {
                mParent.addView(mOverlay, new FrameLayout.LayoutParams(-1, -1));
            } else {
                mParent.addView(mOverlay, new ViewGroup.LayoutParams(-1, -1));
            }
        }
        mOverlay.setVisibility(View.VISIBLE);
        mOverlay.bringToFront();
        float start = fromRight ? dp(280) : -dp(280);
        mPanel.setTranslationX(start);
        mPanel.animate().translationX(0f).setDuration(180).start();
        mVisible = true;
    }

    public void disappear(boolean immediate) {
        if (!mVisible) return;
        mVisible = false;
        if (immediate) {
            mOverlay.setVisibility(View.GONE);
            if (mOverlay.getParent() instanceof ViewGroup) ((ViewGroup)mOverlay.getParent()).removeView(mOverlay);
            onDestroy();
            return;
        }
        ViewPropertyAnimator animator = mPanel.animate().translationX(mFromRight ? dp(280) : -dp(280)).setDuration(160);
        animator.setListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                mOverlay.setVisibility(View.GONE);
                if (mOverlay.getParent() instanceof ViewGroup) ((ViewGroup)mOverlay.getParent()).removeView(mOverlay);
                mPanel.setTranslationX(0f);
                onDestroy();
            }
        });
        animator.start();
    }

    private int dp(float value) {
        return (int)(value * mContext.getResources().getDisplayMetrics().density + 0.5f);
    }
}

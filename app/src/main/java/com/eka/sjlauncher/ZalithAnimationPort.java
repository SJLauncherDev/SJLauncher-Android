package com.eka.sjlauncher;

import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Lightweight launcher-only motion helpers.
 *
 * The staggered bottom-to-top entrance is an independent Android View
 * implementation inspired by the screen-transition style used by Zalith
 * Launcher 2. No Zalith source code, artwork, or binary assets are copied.
 * This class never touches the game Surface, EGL, renderer, or GLFW bridge.
 */
public final class ZalithAnimationPort {
    private static final long ENTER_DURATION_MS = 360L;

    private ZalithAnimationPort() {
    }

    public static void enter(View view, long delayMillis) {
        if (view == null) return;

        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(dp(view, 18f));
        view.setScaleX(0.985f);
        view.setScaleY(0.985f);

        view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(Math.max(0L, delayMillis))
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();
    }

    public static void tap(View view) {
        if (view == null || !view.isEnabled()) return;

        view.animate().cancel();
        view.setScaleX(1f);
        view.setScaleY(1f);
        view.animate()
                .scaleX(0.975f)
                .scaleY(0.975f)
                .setDuration(85L)
                .withEndAction(() -> view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(145L)
                        .setInterpolator(new DecelerateInterpolator())
                        .start())
                .start();
    }

    private static float dp(View view, float value) {
        return value * view.getResources().getDisplayMetrics().density;
    }
}

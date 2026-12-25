package com.eka.sjlauncher;

import android.os.Handler;
import android.os.Looper;

public final class MinecraftAuthManager {

    public interface Callback {
        void onSuccess(MinecraftLogin.MinecraftAccount account);
        void onError(Exception error);
    }

    public static void login(
            String microsoftXboxAccessToken,
            Callback callback) {

        if (callback == null) {
            throw new IllegalArgumentException("Callback is required");
        }

        new Thread(() -> {
            try {
                // Step 1: Xbox Live + XSTS authentication
                XboxLiveAuth.XboxTokens xboxTokens =
                        XboxLiveAuth.authenticate(
                                microsoftXboxAccessToken);

                // Step 2: Minecraft Services login + profile
                MinecraftLogin.MinecraftAccount account =
                        MinecraftLogin.login(xboxTokens);

                new Handler(Looper.getMainLooper()).post(
                        () -> callback.onSuccess(account));

            } catch (Exception error) {
                new Handler(Looper.getMainLooper()).post(
                        () -> callback.onError(error));
            }
        }, "SJ-MinecraftAuth").start();
    }

    private MinecraftAuthManager() {
    }
}
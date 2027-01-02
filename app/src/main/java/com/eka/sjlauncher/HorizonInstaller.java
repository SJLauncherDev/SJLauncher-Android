package com.eka.sjlauncher;

import android.content.Context;

import com.eka.sjlauncher.engine.sjhe.SJHEResourceInstallationManager;

import java.io.File;

/**
 * Backward-compatible application facade.
 * Resource installation is implemented by SJHEResourceInstallationManager.
 */
@Deprecated
public final class HorizonInstaller {
    private HorizonInstaller() { }

    public interface Callback {
        void onComplete(boolean success, String message);
    }

    public interface ProgressCallback {
        void onProgress(String message);
    }

    public static void installAsync(Context context, Callback callback) {
        if (context == null) {
            if (callback != null) callback.onComplete(false, "Android context is unavailable.");
            return;
        }
        installAsync(context, HorizonInstanceStorage.getEngineHome(context), callback);
    }

    public static void installAsync(Context context, File destination, Callback callback) {
        installAsync(context, destination, callback, null);
    }

    public static void installAsync(Context context, File destination,
                                    Callback callback, ProgressCallback progress) {
        SJHEResourceInstallationManager.installAsync(context, destination,
                callback == null ? null : callback::onComplete,
                progress == null ? null : progress::onProgress);
    }

    public static boolean isInstalled(Context context) {
        if (context == null) return false;
        try {
            return SJHEResourceInstallationManager.isInstalled(
                    HorizonInstanceStorage.getEngineHome(context));
        } catch (RuntimeException error) {
            return false;
        }
    }

    public static boolean isInstalled(Context context, File directory) {
        return SJHEResourceInstallationManager.isInstalled(directory);
    }

    public static void install(Context context) throws Exception {
        if (context == null) throw new java.io.IOException("Android context is unavailable.");
        HorizonInstanceStorage.prepareEngineDirectories(context);
        install(context, HorizonInstanceStorage.getEngineHome(context));
    }

    public static void install(Context context, File destination) throws Exception {
        SJHEResourceInstallationManager.install(context, destination);
    }
}

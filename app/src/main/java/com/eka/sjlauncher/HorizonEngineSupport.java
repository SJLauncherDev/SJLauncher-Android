package com.eka.sjlauncher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ConfigurationInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.File;
import java.util.Locale;

public final class HorizonEngineSupport {

    public static final String MINECRAFT_VERSION = "26.3";
    public static final String LIBRARY_NAME = "horizon_android";

    // Starling v0.9.0 Android packaging declares minSdk 26.
    private static final int MIN_ANDROID = Build.VERSION_CODES.O;

    private static final int GLES_3_0 = 0x00030000;

    private HorizonEngineSupport() {
    }

    // Horizon supports only Vanilla Minecraft 26.3
    public static boolean supportsInstance(
            String minecraftVersion,
            String loader
    ) {

        if (minecraftVersion == null ||
                !MINECRAFT_VERSION.equals(
                        minecraftVersion.trim())) {
            return false;
        }

        String cleanLoader = loader == null
                ? ""
                : loader.trim().toLowerCase(Locale.ROOT);

        return cleanLoader.isEmpty()
                || "vanilla".equals(cleanLoader);
    }

    // Check device compatibility
    public static String deviceProblem(Context context) {

        if (context == null) {
            return "Invalid Android context.";
        }

        if (Build.VERSION.SDK_INT < MIN_ANDROID) {
            return "Horizon requires Android 8.0 or newer.";
        }

        try {
            String processAbi = JavaRuntimeManager.getAndroidAbi();
            if (!"arm64-v8a".equals(processAbi)
                    && !"armeabi-v7a".equals(processAbi)
                    && !"x86".equals(processAbi)
                    && !"x86_64".equals(processAbi)) {
                return "Horizon does not support this Android ABI: " + processAbi;
            }
        } catch (IllegalStateException unsupportedAbi) {
            return "Horizon cannot detect a supported Android process ABI.";
        }

        PackageManager pm = context.getPackageManager();

        boolean vulkan =
                pm.hasSystemFeature(
                        PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL, 0)
                || pm.hasSystemFeature(
                        PackageManager.FEATURE_VULKAN_HARDWARE_VERSION);

        if (!vulkan && getGlesVersion(context) < GLES_3_0) {
            return "Horizon requires Vulkan or OpenGL ES 3.";
        }

        return null;
    }

    // Check whether this APK contains the native library
    public static boolean isNativeLibraryAvailable(
            Context context
    ) {

        if (context == null ||
                context.getApplicationInfo() == null) {
            return false;
        }

        File library = new File(
                context.getApplicationInfo().nativeLibraryDir,
                "lib" + LIBRARY_NAME + ".so"
        );

        return library.isFile() && library.canRead();
    }

    // Final availability check
    public static boolean isAvailableFor(
            Context context,
            String minecraftVersion,
            String loader
    ) {

        return supportsInstance(minecraftVersion, loader)
                && deviceProblem(context) == null
                && isNativeLibraryAvailable(context);
    }

    private static int getGlesVersion(Context context) {

        try {
            ActivityManager manager =
                    (ActivityManager) context.getSystemService(
                            Context.ACTIVITY_SERVICE);

            if (manager == null) {
                return 0;
            }

            ConfigurationInfo info =
                    manager.getDeviceConfigurationInfo();

            return info == null ? 0 : info.reqGlEsVersion;

        } catch (Exception ignored) {
            return 0;
        }
    }
}
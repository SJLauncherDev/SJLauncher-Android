package com.eka.sjlauncher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ConfigurationInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import com.eka.sjlauncher.engine.sjhe.SJHEBackendPolicy;

import java.io.File;
import java.util.Locale;

public final class HorizonEngineSupport {

    public static final String MINECRAFT_VERSION = "26.3";
    public static final String LIBRARY_NAME = "horizon_android";

    private static final int MIN_ANDROID = Build.VERSION_CODES.O;
    private static final int GLES_3_0 = 0x00030000;

    private HorizonEngineSupport() {
    }

    public static boolean supportsInstance(
            String minecraftVersion,
            String loader
    ) {
        return SJHEBackendPolicy.supportsNativeProfile(
                minecraftVersion,
                loader
        );
    }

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

    public static boolean isNativeLibraryAvailable(Context context) {
        if (context == null || context.getApplicationInfo() == null) {
            return false;
        }

        File library = new File(
                context.getApplicationInfo().nativeLibraryDir,
                "lib" + LIBRARY_NAME + ".so"
        );

        return library.isFile() && library.canRead();
    }

    /**
     * Returns the first failed native prerequisite. This keeps backend
     * selection explicit and prevents a missing payload from being treated
     * as a usable Horizon installation.
     */
    public static SJHEBackendPolicy.NativeStatus nativeStatus(
            Context context,
            String minecraftVersion,
            String loader
    ) {
        if (!supportsInstance(minecraftVersion, loader)) {
            return SJHEBackendPolicy.NativeStatus.VERSION_UNSUPPORTED;
        }

        if (context == null) {
            return SJHEBackendPolicy.NativeStatus.HOST_UNAVAILABLE;
        }

        try {
            Class.forName("com.eka.sjlauncher.engine.sjhe.host.SJHorizonNativeActivity");
        } catch (ClassNotFoundException missingHost) {
            return SJHEBackendPolicy.NativeStatus.HOST_UNAVAILABLE;
        }

        if (deviceProblem(context) != null) {
            return SJHEBackendPolicy.NativeStatus.GRAPHICS_UNSUPPORTED;
        }

        if (!isNativeLibraryAvailable(context)) {
            return SJHEBackendPolicy.NativeStatus.LIBRARY_MISSING;
        }

        if (!HorizonInstaller.isInstalled(context)) {
            return SJHEBackendPolicy.NativeStatus.RUNTIME_MISSING;
        }

        return SJHEBackendPolicy.NativeStatus.READY;
    }

    public static boolean isAvailableFor(
            Context context,
            String minecraftVersion,
            String loader
    ) {
        return SJHEBackendPolicy.select(
                nativeStatus(context, minecraftVersion, loader)
        ) == SJHEBackendPolicy.Backend.NATIVE_HORIZON;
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

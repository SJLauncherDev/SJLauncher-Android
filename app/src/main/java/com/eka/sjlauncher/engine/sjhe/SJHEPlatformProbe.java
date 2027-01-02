package com.eka.sjlauncher.engine.sjhe;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.FeatureInfo;
import android.content.pm.PackageManager;
import android.opengl.EGL14;
import android.opengl.EGLDisplay;
import android.os.Build;
import android.view.Display;
import android.view.WindowManager;

import java.util.Locale;

/**
 * Reads Android graphics capabilities without creating a rendering context or
 * taking ownership of a native window. Call only when a caller explicitly
 * prepares an SJHE startup request.
 */
public final class SJHEPlatformProbe {
    private static final String FEATURE_VULKAN_VERSION = "android.hardware.vulkan.version";
    private static final String FEATURE_VULKAN_LEVEL = "android.hardware.vulkan.level";

    private SJHEPlatformProbe() {}

    public static Capabilities probe(Context context) {
        if (context == null) throw new IllegalArgumentException("context must not be null");

        int glesVersion = 0;
        Object service = context.getSystemService(Context.ACTIVITY_SERVICE);
        if (service instanceof ActivityManager) {
            ActivityManager manager = (ActivityManager) service;
            if (manager.getDeviceConfigurationInfo() != null) {
                glesVersion = manager.getDeviceConfigurationInfo().reqGlEsVersion;
            }
        }

        int glesMajor = (glesVersion >>> 16) & 0xffff;
        int glesMinor = glesVersion & 0xffff;
        boolean eglAvailable = probeEgl();

        int vulkanVersion = 0;
        boolean vulkanVersionFeature = false;
        boolean vulkanLevelFeature = false;
        PackageManager packageManager = context.getPackageManager();
        FeatureInfo[] features = packageManager.getSystemAvailableFeatures();
        if (features != null) {
            for (FeatureInfo feature : features) {
                if (feature == null || feature.name == null) continue;
                if (FEATURE_VULKAN_VERSION.equals(feature.name)) {
                    vulkanVersionFeature = true;
                    vulkanVersion = Math.max(0, feature.version);
                } else if (FEATURE_VULKAN_LEVEL.equals(feature.name)) {
                    vulkanLevelFeature = true;
                }
            }
        }
        boolean vulkanAvailable = Build.VERSION.SDK_INT >= 24
                && vulkanVersionFeature && vulkanLevelFeature;

        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        float refreshRate = 0.0f;
        Object windowService = context.getSystemService(Context.WINDOW_SERVICE);
        if (windowService instanceof WindowManager) {
            Display display = ((WindowManager) windowService).getDefaultDisplay();
            if (display != null) {
                float candidate = display.getRefreshRate();
                if (candidate > 0.0f && !Float.isNaN(candidate)
                        && !Float.isInfinite(candidate)) {
                    refreshRate = candidate;
                }
            }
        }

        return new Capabilities(Build.VERSION.SDK_INT, vulkanAvailable, vulkanVersion,
                glesMajor > 0, glesMajor, glesMinor, eglAvailable,
                width, height, refreshRate);
    }

    private static boolean probeEgl() {
        EGLDisplay display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        if (display == null || display == EGL14.EGL_NO_DISPLAY) return false;
        int[] major = new int[1];
        int[] minor = new int[1];
        boolean initialized = false;
        try {
            initialized = EGL14.eglInitialize(display, major, 0, minor, 0);
            return initialized;
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        } finally {
            if (initialized) {
                try {
                    EGL14.eglTerminate(display);
                } catch (RuntimeException | LinkageError ignored) {
                    // A failed cleanup must not be reported as a successful probe.
                }
            }
        }
    }

    public static final class Capabilities {
        public final int androidApiLevel;
        public final boolean vulkanAvailable;
        public final int vulkanApiVersion;
        public final boolean openGlesAvailable;
        public final int openGlesMajor;
        public final int openGlesMinor;
        public final boolean eglAvailable;
        public final int displayWidth;
        public final int displayHeight;
        public final float displayRefreshRate;

        private Capabilities(int api, boolean vulkan, int vulkanVersion,
                boolean gles, int glesMajor, int glesMinor, boolean egl,
                int width, int height, float refreshRate) {
            androidApiLevel = api;
            vulkanAvailable = vulkan;
            vulkanApiVersion = vulkanVersion;
            openGlesAvailable = gles;
            openGlesMajor = glesMajor;
            openGlesMinor = glesMinor;
            eglAvailable = egl;
            displayWidth = Math.max(0, width);
            displayHeight = Math.max(0, height);
            displayRefreshRate = refreshRate;
        }

        /**
         * Builds coordinator input from probed values. Window availability is
         * supplied by the actual surface owner; this probe never guesses it.
         */
        public SJHERuntimeCoordinator.Config toConfig(String gameVersion,
                int requestedBackend, boolean compatibilityAvailable,
                boolean nativeWindowAttached, boolean forceGlesContext,
                int overrideMajorVersion) {
            return new SJHERuntimeCoordinator.Config(gameVersion, androidApiLevel,
                    vulkanAvailable, vulkanApiVersion, openGlesAvailable,
                    openGlesMajor, openGlesMinor, eglAvailable,
                    nativeWindowAttached, requestedBackend, compatibilityAvailable,
                    forceGlesContext, overrideMajorVersion, displayWidth,
                    displayHeight, displayRefreshRate);
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT,
                    "API %d, Vulkan=%s, GLES=%d.%d, EGL=%s, display=%dx%d@%.1fHz",
                    androidApiLevel, vulkanAvailable, openGlesMajor, openGlesMinor,
                    eglAvailable, displayWidth, displayHeight, displayRefreshRate);
        }
    }
}

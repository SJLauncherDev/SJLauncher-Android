package com.eka.sjlauncher.renderer;

import com.eka.sjlauncher.NativeLaunchBridge;

/** JNI diagnostics bridge. It does not activate or replace an EGL driver. */
public final class RendererBridge {
    private RendererBridge() {}

    public static boolean isAvailable() {
        return NativeLaunchBridge.isAvailable();
    }

    public static int inspect(String rendererId) {
        if (!isAvailable()) return -100;
        return nativeInspectRenderer(rendererId);
    }

    public static String nativeAbi() {
        return isAvailable() ? nativeDeviceAbi() : "unknown";
    }

    public static String nativeGpuHint() {
        return isAvailable() ? nativeGpuHintInternal() : "unknown";
    }

    private static native int nativeInspectRenderer(String rendererId);
    private static native String nativeDeviceAbi();
    private static native String nativeGpuHintInternal();
}

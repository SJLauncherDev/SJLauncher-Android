package com.eka.sjlauncher.renderer;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ConfigurationInfo;
import android.os.Build;

public final class RendererDetector {
    private RendererDetector() {}

    public static DeviceInfo detect(Context context) {
        String[] abis = Build.SUPPORTED_ABIS == null ? new String[0] : Build.SUPPORTED_ABIS.clone();
        int gles = 0;
        Object service = context.getSystemService(Context.ACTIVITY_SERVICE);
        if (service instanceof ActivityManager) {
            ActivityManager manager = (ActivityManager) service;
            ConfigurationInfo info =
                    manager.getDeviceConfigurationInfo();
            if (info != null) gles = info.reqGlEsVersion;
        }
        PackageManager packageManager = context.getPackageManager();
        // Android exposes Vulkan version and optional feature-level metadata
        // separately. A device may advertise one without the other, so do
        // not reject a Vulkan-capable device based on the level flag alone.
        boolean vulkan = packageManager.hasSystemFeature(
                PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)
                || packageManager.hasSystemFeature(
                PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL);
        return new DeviceInfo(abis, gles, vulkan, Build.HARDWARE);
    }

    public static final class DeviceInfo {
        public final String[] supportedAbis;
        public final int glesVersion;
        public final boolean vulkanFeature;
        public final String hardware;
        DeviceInfo(String[] abis, int gles, boolean vulkan, String hardware) {
            supportedAbis = abis;
            glesVersion = gles;
            vulkanFeature = vulkan;
            this.hardware = hardware == null ? "unknown" : hardware;
        }
        public int getGlesMajor() { return (glesVersion >>> 16) & 0xffff; }
        public boolean supportsAbi(String abi) {
            if (abi == null) return false;
            for (String value : supportedAbis) if (abi.equals(value)) return true;
            return false;
        }
    }
}

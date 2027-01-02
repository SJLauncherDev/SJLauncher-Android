package com.eka.sjlauncher.engine.sjhe;

/**
 * Selects the first device ABI supported by SJ Horizon Engine.
 * The input order is preserved because Android orders ABIs by device preference.
 */
public final class SJHEAbiSelector {
    private static final String[] SUPPORTED = {
            "arm64-v8a", "armeabi-v7a", "x86", "x86_64"
    };

    private SJHEAbiSelector() { }

    /** Returns the first supported ABI in the device-provided order, or null. */
    public static String selectFirstSupported(String[] deviceAbis) {
        if (deviceAbis == null || deviceAbis.length == 0) return null;
        for (String candidate : deviceAbis) {
            if (isSupported(candidate)) return candidate;
        }
        return null;
    }

    public static boolean isSupported(String abi) {
        if (abi == null) return false;
        for (String supported : SUPPORTED) {
            if (supported.equals(abi.trim())) return true;
        }
        return false;
    }

    /** Returns a defensive copy of the ABI identifiers recognized by SJHE. */
    public static String[] getSupportedAbis() {
        return SUPPORTED.clone();
    }
}

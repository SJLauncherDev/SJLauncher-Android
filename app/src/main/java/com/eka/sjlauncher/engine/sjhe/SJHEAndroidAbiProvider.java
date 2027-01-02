package com.eka.sjlauncher.engine.sjhe;

import android.os.Build;

/** Android adapter for the platform's ordered ABI list. */
public final class SJHEAndroidAbiProvider {
    private SJHEAndroidAbiProvider() { }

    /** Returns the preferred ABI supported by SJHE, or null if none is available. */
    public static String detectPreferredAbi() {
        return SJHEAbiSelector.selectFirstSupported(Build.SUPPORTED_ABIS);
    }
}

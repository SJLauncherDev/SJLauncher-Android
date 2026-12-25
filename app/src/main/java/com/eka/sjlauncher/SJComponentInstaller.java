package com.eka.sjlauncher;

import android.content.Context;
import android.util.Log;

import java.io.File;

public final class SJComponentInstaller {

    private static final String TAG =
            "SJComponentInstaller";

    private SJComponentInstaller() {
    }

    public static File install(Context context)
            throws Exception {

        if (context == null) {
            throw new IllegalArgumentException(
                    "Context cannot be null");
        }

        Context app = context.getApplicationContext();

        String abi = JavaRuntimeManager.getAndroidAbi();
        String architecture = JavaRuntimeManager.getArchitectureForAbi(abi);

        Log.i(TAG,
                "Installing components for " + abi + " (" + architecture + ")");

        File components =
                SJBundledAssetInstaller.installComponents(app);

        if (components == null
                || !components.isDirectory()) {

            throw new IllegalStateException(
                    "Components installation failed");
        }

        File jnaDirectory = new File(
                app.getFilesDir(),
                "runtimes/jna");

        String[] jnaVersions = {
                "5.13.0", "5.14.0", "5.15.0",
                "5.16.0", "5.17.0", "5.18.0", "5.19.1"
        };
        for (String version : jnaVersions) {
            File abiDirectory = new File(
                    jnaDirectory,
                    version + "/natives/" + abi);
            if (RuntimeCompat.findRuntimeLibrary(
                    abiDirectory, "libjnidispatch.so") == null) {
                throw new IllegalStateException(
                        "JNA " + version + " is missing or incompatible for " + abi);
            }
        }

        Log.i(TAG, "Verified bundled JNA libraries for " + abi);

        return components;
    }
}

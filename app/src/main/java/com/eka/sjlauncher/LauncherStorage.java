package com.eka.sjlauncher;

import android.content.Context;

import java.io.File;

public final class LauncherStorage {

    private LauncherStorage() {
        // Utility class
    }

    public static File getAppStorage(Context context) {
        return context.getFilesDir();
    }

    public static File getComponentsDir(Context context) {
        File dir = new File(getAppStorage(context), "components");
        createDirectory(dir);
        return dir;
    }

    public static File getRuntimesDir(Context context) {
        File dir = new File(getAppStorage(context), "runtimes");
        createDirectory(dir);
        return dir;
    }

    public static File getRuntimeDir(Context context, String runtimeName) {
        if (!isValidRuntimeName(runtimeName)) {
            throw new IllegalArgumentException(
                "Invalid runtime name: " + runtimeName
            );
        }

        File dir = new File(getRuntimesDir(context), runtimeName);
        createDirectory(dir);
        return dir;
    }

    public static boolean createAppStorage(Context context) {
        if (context == null) {
            return false;
        }

        boolean success = true;

        success &= createDirectory(getAppStorage(context));
        success &= createDirectory(
            new File(getAppStorage(context), "components")
        );

        File runtimes = new File(getAppStorage(context), "runtimes");
        success &= createDirectory(runtimes);

        String[] runtimeNames = {
            "jre-8",
            "jre-17",
            "jre-21",
            "jre-25"
        };

        for (String name : runtimeNames) {
            success &= createDirectory(new File(runtimes, name));
        }

        return success;
    }

    private static boolean createDirectory(File directory) {
        if (directory == null) {
            return false;
        }

        return directory.exists()
            ? directory.isDirectory()
            : directory.mkdirs();
    }

    private static boolean isValidRuntimeName(String name) {
        return "jre-8".equals(name)
            || "jre-17".equals(name)
            || "jre-21".equals(name)
            || "jre-25".equals(name);
    }
}

package com.eka.sjlauncher.engine.sjhe.host;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;

import java.io.File;

/**
 * Read-only Android platform facts and SJHE-owned storage roots.
 *
 * This class does not load a native library, mutate process environment, or
 * claim that the upstream Horizon Android runtime is launchable. It provides
 * a conservative boundary for later host and backend adapters.
 */
public final class SJHEAndroidHost {
    public static final String HORIZON_LIBRARY = "libhorizon_android.so";

    private final File privateRoot;
    private final File cacheRoot;
    private final File noBackupRoot;
    private final File nativeLibraryDirectory;
    private final int sdkInt;
    private final String primaryAbi;
    private final boolean horizonLibraryPresent;

    private SJHEAndroidHost(
            File privateRoot,
            File cacheRoot,
            File noBackupRoot,
            File nativeLibraryDirectory,
            int sdkInt,
            String primaryAbi,
            boolean horizonLibraryPresent) {
        this.privateRoot = privateRoot;
        this.cacheRoot = cacheRoot;
        this.noBackupRoot = noBackupRoot;
        this.nativeLibraryDirectory = nativeLibraryDirectory;
        this.sdkInt = sdkInt;
        this.primaryAbi = primaryAbi;
        this.horizonLibraryPresent = horizonLibraryPresent;
    }

    public static SJHEAndroidHost inspect(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Android context is required.");
        }

        Context app = context.getApplicationContext();
        if (app == null) app = context;

        File privateRoot = app.getFilesDir();
        File cacheRoot = app.getCacheDir();
        File noBackupRoot = app.getNoBackupFilesDir();
        ApplicationInfo info = app.getApplicationInfo();
        File nativeDir = info == null || info.nativeLibraryDir == null
                ? null : new File(info.nativeLibraryDir);

        ensureDirectory(new File(privateRoot, "sjhe"));
        ensureDirectory(new File(cacheRoot, "sjhe"));
        ensureDirectory(new File(noBackupRoot, "sjhe"));

        File horizonLibrary = nativeDir == null
                ? null : new File(nativeDir, HORIZON_LIBRARY);

        String[] abis = Build.SUPPORTED_ABIS;
        String abi = abis != null && abis.length > 0 ? abis[0] : "";

        return new SJHEAndroidHost(
                privateRoot,
                cacheRoot,
                noBackupRoot,
                nativeDir,
                Build.VERSION.SDK_INT,
                abi,
                horizonLibrary != null && horizonLibrary.isFile()
                        && horizonLibrary.canRead());
    }

    public File getPrivateRoot() { return new File(privateRoot, "sjhe"); }
    public File getCacheRoot() { return new File(cacheRoot, "sjhe"); }
    public File getNoBackupRoot() { return new File(noBackupRoot, "sjhe"); }
    public File getNativeLibraryDirectory() { return nativeLibraryDirectory; }
    public int getSdkInt() { return sdkInt; }
    public String getPrimaryAbi() { return primaryAbi; }

    /**
     * Reports only whether the APK's native library directory contains the
     * expected file. It does not prove ABI compatibility or successful loading.
     */
    public boolean isHorizonLibraryPresent() { return horizonLibraryPresent; }

    private static void ensureDirectory(File directory) {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IllegalStateException(
                    "Cannot create SJHE storage directory: " + directory.getAbsolutePath());
        }
        if (!directory.canRead() || !directory.canWrite()) {
            throw new IllegalStateException(
                    "SJHE storage directory is not accessible: " + directory.getAbsolutePath());
        }
    }
}

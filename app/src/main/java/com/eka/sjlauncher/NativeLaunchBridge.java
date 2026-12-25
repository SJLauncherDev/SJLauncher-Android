package com.eka.sjlauncher;

import android.util.Log;

import com.eka.sjlauncher.core.SJLaunchContractSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class NativeLaunchBridge {

    private static final String LIBRARY_NAME = "sjlaunch";
    private static final String TAG = "SJNativeBridge";
    private static final String RUST_LIBRARY_NAME = "sj_rust_engine";

    public static final long SHADOW_UNAVAILABLE = -1L;
    public static final long SHADOW_ABI_MISMATCH = -2L;

    private static final boolean libraryLoaded;
    private static final String loadError;
    private static final boolean rustLibraryLoaded;

    static {
        boolean loaded = false;
        String error = null;

        try {
            System.loadLibrary(LIBRARY_NAME);
            loaded = true;
        } catch (UnsatisfiedLinkError | SecurityException e) {
            error = e.toString();
        }

        libraryLoaded = loaded;
        loadError = error;

        boolean rustLoaded = false;
        if (loaded) {
            try {
                System.loadLibrary(RUST_LIBRARY_NAME);
                rustLoaded = true;
            } catch (UnsatisfiedLinkError | SecurityException e) {
                Log.w(TAG, "Rust shadow validator is not packaged: " + e);
            }
        }
        rustLibraryLoaded = rustLoaded;
    }

    private NativeLaunchBridge() {
    }

    public static boolean isAvailable() {
        return libraryLoaded;
    }

    public static String getLoadError() {
        return loadError == null ? "" : loadError;
    }

    /**
     * Run the optional Rust validator for diagnostics only.
     *
     * A missing Rust library returns SHADOW_UNAVAILABLE. A validation error
     * mask is never a launch failure and must not be used to block Java launch.
     */
    public static long validateContractShadow(SJLaunchContractSnapshot snapshot) {
        if (snapshot == null) return 1L << 7;
        if (!libraryLoaded || !rustLibraryLoaded) return SHADOW_UNAVAILABLE;

        String[] classpath = snapshot.getClasspathEntries().toArray(new String[0]);
        try {
            return nativeValidateContract(
                    snapshot.getContractVersion(),
                    snapshot.getRequestId(),
                    snapshot.getJavaHome(),
                    snapshot.getJavaExecutable(),
                    snapshot.getJvmLibrary(),
                    snapshot.getGameDirectory(),
                    snapshot.getNativesDirectory(),
                    snapshot.getMinecraftVersion(),
                    snapshot.getRendererId(),
                    classpath);
        } catch (LinkageError | RuntimeException e) {
            Log.w(TAG, "Rust shadow validation failed safely: " + e);
            return SHADOW_UNAVAILABLE;
        }
    }

    public static int launch(
            File jvmLibrary,
            List<String> jvmArgs,
            String mainClass,
            List<String> gameArgs) {

        return launch(
                jvmLibrary,
                jvmArgs,
                mainClass,
                gameArgs,
                SJLaunchEngine.Renderer.GL4ES
        );
    }

    public static int launch(
            File jvmLibrary,
            List<String> jvmArgs,
            String mainClass,
            List<String> gameArgs,
            String renderer) {
        return launch(jvmLibrary, jvmArgs, mainClass, gameArgs, renderer, false);
    }

    public static int launch(
            File jvmLibrary,
            List<String> jvmArgs,
            String mainClass,
            List<String> gameArgs,
            String renderer,
            boolean useLwjgl3RendererBridge) {

        if (!libraryLoaded) {
            throw new IllegalStateException(
                    "Native library unavailable: " + getLoadError());
        }

        if (jvmLibrary == null
                || !jvmLibrary.isFile()
                || !jvmLibrary.canRead()) {
            throw new IllegalArgumentException(
                    "Readable libjvm.so is required.");
        }

        if (mainClass == null || mainClass.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Minecraft main class is missing.");
        }

        String selectedRenderer = normalizeRenderer(renderer);

        String[] vmArguments = toArray(jvmArgs, "JVM");
        String[] applicationArguments = toArray(gameArgs, "Game");

        Log.i(TAG, "Calling native launcher. Main class=" + mainClass.trim()
                + ", renderer=" + selectedRenderer
                + ", JVM arguments=" + vmArguments.length
                + ", game arguments=" + applicationArguments.length);

        int result = nativeLaunch(
                jvmLibrary.getAbsolutePath(),
                vmArguments,
                mainClass.trim(),
                applicationArguments,
                selectedRenderer,
                useLwjgl3RendererBridge
        );

        Log.i(TAG, "Native launcher returned code=" + result);
        return result;
    }

    /**
     * Runs a Java installer without activating a Minecraft graphics renderer.
     * AWT installers use the runtime's Caciocavallo toolkit instead.
     */
    public static int launchInstaller(
            File jvmLibrary,
            List<String> jvmArgs,
            String mainClass,
            List<String> installerArgs) {

        if (!libraryLoaded) {
            throw new IllegalStateException(
                    "Native library unavailable: " + getLoadError());
        }
        if (jvmLibrary == null || !jvmLibrary.isFile() || !jvmLibrary.canRead()) {
            throw new IllegalArgumentException("Readable libjvm.so is required.");
        }
        if (mainClass == null || mainClass.trim().isEmpty()) {
            throw new IllegalArgumentException("Installer main class is missing.");
        }

        int result = nativeLaunch(
                jvmLibrary.getAbsolutePath(),
                toArray(jvmArgs, "JVM"),
                mainClass.trim(),
                toArray(installerArgs, "Installer"),
                null,
                false
        );
        Log.i(TAG, "Installer JVM returned code=" + result);
        return result;
    }

    private static String normalizeRenderer(String renderer) {
        String value = SJLaunchEngine.Renderer.normalize(renderer);
        if (!SJLaunchEngine.Renderer.isSupported(value)) {
            throw new IllegalArgumentException(
                    "Unsupported renderer: " + renderer);
        }
        return value;
    }

    private static String[] toArray(
            List<String> values,
            String label) {

        if (values == null) {
            return new String[0];
        }

        List<String> result = new ArrayList<>(values.size());

        for (String value : values) {
            if (value == null) {
                throw new IllegalArgumentException(
                        label + " arguments contain null.");
            }

            result.add(value);
        }

        return result.toArray(new String[0]);
    }

    private static native long nativeValidateContract(
            int contractVersion,
            String requestId,
            String javaHome,
            String javaExecutable,
            String jvmLibrary,
            String gameDirectory,
            String nativesDirectory,
            String minecraftVersion,
            String rendererId,
            String[] classpathEntries
    );

    private static native int nativeLaunch(
            String jvmPath,
            String[] jvmArgs,
            String mainClass,
            String[] gameArgs,
            String renderer,
            boolean useLwjgl3RendererBridge
    );
}

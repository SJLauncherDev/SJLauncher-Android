package com.eka.sjlauncher;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.util.LinkedHashSet;
import java.util.Set;

public final class SJRuntimeBootstrap {

    private static final String TAG = "SJRuntimeBootstrap";
    private static final String NATIVE_LIBRARY = "sjruntime";

    private static boolean nativeLoaded;

    private SJRuntimeBootstrap() {
    }

    public static final class RuntimeConfig {

        public final File javaHome;
        public final File javaExecutable;
        public final File jvmLibrary;
        public final File gameDirectory;
        public final File nativesDirectory;
        public final File cacheDirectory;

        public final int javaMajor;
        public final String libraryPath;

        RuntimeConfig(
                File javaHome,
                File javaExecutable,
                File jvmLibrary,
                File gameDirectory,
                File nativesDirectory,
                File cacheDirectory,
                int javaMajor,
                String libraryPath
        ) {
            this.javaHome = javaHome;
            this.javaExecutable = javaExecutable;
            this.jvmLibrary = jvmLibrary;
            this.gameDirectory = gameDirectory;
            this.nativesDirectory = nativesDirectory;
            this.cacheDirectory = cacheDirectory;
            this.javaMajor = javaMajor;
            this.libraryPath = libraryPath;
        }
    }

    // --------------------------------------------------
    // Load Native Runtime Library
    // --------------------------------------------------

    public static synchronized void loadNativeLibrary() {

        if (nativeLoaded) {
            return;
        }

        System.loadLibrary(NATIVE_LIBRARY);

        nativeLoaded = true;

        Log.i(TAG, "Native runtime library loaded");
    }

    // --------------------------------------------------
    // Prepare Runtime
    // --------------------------------------------------

    public static RuntimeConfig prepare(
            Context context,
            File runtimeDirectory,
            File gameDirectory,
            File nativesDirectory,
            int expectedJavaMajor
    ) throws Exception {

        if (context == null
                || runtimeDirectory == null
                || gameDirectory == null
                || nativesDirectory == null) {
            throw new IllegalArgumentException(
                    "Runtime preparation argument is null"
            );
        }

        if (!runtimeDirectory.isDirectory()) {
            throw new Exception(
                    "Runtime directory does not exist: "
                            + runtimeDirectory.getAbsolutePath()
            );
        }

        if (!gameDirectory.exists() && !gameDirectory.mkdirs()) {
            throw new Exception("Cannot create game directory");
        }

        if (!nativesDirectory.exists() && !nativesDirectory.mkdirs()) {
            throw new Exception("Cannot create natives directory");
        }

        // --------------------------------------------------
        // Resolve Java Home
        // --------------------------------------------------

        File javaHome = RuntimeCompat.normalizeRuntimeHome(
                null,
                runtimeDirectory,
                expectedJavaMajor
        );

        if (javaHome == null) {
            throw new Exception(
                    "Invalid Java Runtime: "
                            + runtimeDirectory.getAbsolutePath()
            );
        }

        File java = RuntimeCompat.findJavaBinary(javaHome);
        File jvm = RuntimeCompat.findLibJvm(javaHome);

        if (java == null || !java.isFile()) {
            throw new Exception("Java executable is missing");
        }

        if (jvm == null || !jvm.isFile()) {
            throw new Exception("libjvm.so is missing");
        }

        if (!java.canExecute()) {
            boolean executable = java.setExecutable(true, true);

            if (!executable || !java.canExecute()) {
                throw new Exception(
                        "Java executable permission failed: "
                                + java.getAbsolutePath()
                );
            }
        }

        // --------------------------------------------------
        // Detect Java Version
        // --------------------------------------------------

        int detectedMajor =
                RuntimeCompat.detectJavaMajor(javaHome);

        if (detectedMajor > 0
                && detectedMajor != expectedJavaMajor) {
            throw new Exception(
                    "Java version mismatch. Expected Java "
                            + expectedJavaMajor
                            + " but found Java "
                            + detectedMajor
            );
        }

        int javaMajor = detectedMajor > 0
                ? detectedMajor
                : expectedJavaMajor;

        Log.i(TAG, "Java major version: " + javaMajor);
        Log.i(TAG, "Runtime home: " + javaHome.getAbsolutePath());

        // --------------------------------------------------
        // Runtime Libraries
        // --------------------------------------------------

        File runtimeLib = new File(javaHome, "lib");

        // Runtime layouts differ between JRE and JDK archives. Resolve
        // required libraries recursively instead of assuming <home>/lib.
        File libNet = RuntimeCompat.findRuntimeLibrary(javaHome, "libnet.so");
        File libNio = RuntimeCompat.findRuntimeLibrary(javaHome, "libnio.so");
        File libJli = RuntimeCompat.findRuntimeLibrary(javaHome, "libjli.so");
        File libJava = RuntimeCompat.findRuntimeLibrary(javaHome, "libjava.so");
        File libAwtHeadless = RuntimeCompat.findRuntimeLibrary(
                javaHome, "libawt_headless.so");
        File libInstrument = RuntimeCompat.findRuntimeLibrary(
                javaHome, "libinstrument.so");

        requireReadableLibrary("libjava.so", libJava);
        requireReadableLibrary("libnet.so", libNet);
        requireReadableLibrary("libnio.so", libNio);

        Log.i(TAG, "libnet.so: " + libNet.getAbsolutePath());
        Log.i(TAG, "libnio.so: " + libNio.getAbsolutePath());
        Log.i(TAG, "libjli.so: "
                + (libJli == null ? "not present" : libJli.getAbsolutePath()));
        Log.i(TAG, "libjava.so: "
                + (libJava == null ? "not present" : libJava.getAbsolutePath()));
        Log.i(TAG, "libawt_headless.so: "
                + (libAwtHeadless == null ? "not present" : libAwtHeadless.getAbsolutePath()));
        Log.i(TAG, "libinstrument.so: "
                + (libInstrument == null ? "not present" : libInstrument.getAbsolutePath()));

        // --------------------------------------------------
        // Cache Directory
        // --------------------------------------------------

        File cache = new File(
                context.getCacheDir(),
                "sj-runtime"
        );

        if (!cache.exists() && !cache.mkdirs()) {
            throw new Exception(
                    "Cannot create runtime cache directory"
            );
        }

        // --------------------------------------------------
        // Load Native Runtime Bridge
        // --------------------------------------------------

        loadNativeLibrary();

        // --------------------------------------------------
        // Build Native Library Search Path
        // --------------------------------------------------

        Set<String> paths = new LinkedHashSet<>();

        // Follow Mojo Launcher's relocateLdLibPath() layout. For a JVM at
        // <java-home>/lib/<arch>/server/libjvm.so, search the architecture
        // directory first, then launcher JNI libraries, the VM directory,
        // and the sibling jli directory. This is important for libjava.so
        // and other HotSpot libraries whose DT_NEEDED entries are resolved
        // by Android's linker during JNI_CreateJavaVM().
        File jvmDirectory = jvm.getParentFile();
        File architectureDirectory = jvmDirectory == null
                ? null : jvmDirectory.getParentFile();

        addPath(paths, architectureDirectory);
        addPath(
                paths,
                new File(context.getApplicationInfo().nativeLibraryDir)
        );
        addPath(paths, jvmDirectory);
        if (architectureDirectory != null) {
            addPath(paths, new File(architectureDirectory, "jli"));
        }

        // Include alternate JRE/JDK layouts and every discovered runtime
        // library parent without assuming a single archive directory shape.
        addPath(paths, runtimeLib);
        addPath(paths, new File(runtimeLib, "server"));
        addPath(paths, new File(runtimeLib, "client"));
        // The actual architecture directory is derived from libjvm.so
        // above. Do not inject ARM-only fallback paths: the same runtime
        // bootstrap must work for x86 and x86_64 as well.
        addPath(paths, new File(javaHome, "jre/lib"));
        addPath(paths, new File(javaHome, "jre/lib/server"));
        addLibraryParent(paths, libNet);
        addLibraryParent(paths, libNio);
        addLibraryParent(paths, libJli);
        addLibraryParent(paths, libJava);
        addLibraryParent(paths, libAwtHeadless);
        addLibraryParent(paths, libInstrument);
        addLibraryParent(paths, jvm);
        addPath(paths, nativesDirectory);

        String libraryPath = joinPaths(paths);

        // --------------------------------------------------
        // Environment Variables
        // --------------------------------------------------

        String runtimeHome = javaHome.getAbsolutePath();

        setEnvironment("JAVA_HOME", runtimeHome);
        File homeDirectory = ".minecraft".equals(gameDirectory.getName())
                ? gameDirectory.getParentFile()
                : gameDirectory;
        if (homeDirectory == null) homeDirectory = gameDirectory;
        setEnvironment("HOME", homeDirectory.getAbsolutePath());
        setEnvironment("TMPDIR", cache.getAbsolutePath());

        int environmentResult = nativeSetEnvironment(
                "LD_LIBRARY_PATH",
                libraryPath
        );

        if (environmentResult != 0) {
            throw new Exception(
                    "Could not update LD_LIBRARY_PATH"
            );
        }

        // --------------------------------------------------
        // Change Working Directory
        // --------------------------------------------------

        if (nativeChangeDirectory(
                gameDirectory.getAbsolutePath()
        ) != 0) {
            throw new Exception(
                    "Native chdir failed: "
                            + gameDirectory.getAbsolutePath()
            );
        }

        // --------------------------------------------------
        // Runtime Configuration
        // --------------------------------------------------

        RuntimeConfig config = new RuntimeConfig(
                javaHome,
                java,
                jvm,
                gameDirectory,
                nativesDirectory,
                cache,
                javaMajor,
                libraryPath
        );

        Log.i(TAG, "Runtime prepared successfully");
        Log.i(TAG, "JAVA_HOME=" + runtimeHome);
        Log.i(TAG, "Java=" + java.getAbsolutePath());
        Log.i(TAG, "JVM=" + jvm.getAbsolutePath());
        Log.i(TAG, "Native path=" + libraryPath);

        return config;
    }

    // --------------------------------------------------
    // Environment Helper
    // --------------------------------------------------

    private static void setEnvironment(
            String name,
            String value
    ) throws Exception {

        int result = nativeSetEnvironment(name, value);

        if (result != 0) {
            throw new Exception(
                    "Failed to set environment variable: " + name
            );
        }

        Log.i(TAG, name + "=" + value);
    }

    // --------------------------------------------------
    // Load JVM
    // --------------------------------------------------

    public static boolean loadJvm(RuntimeConfig config) {

        if (config == null || config.jvmLibrary == null) {
            Log.e(TAG, "RuntimeConfig or JVM library is null");
            return false;
        }

        if (!config.jvmLibrary.isFile()) {
            Log.e(TAG, "JVM library missing");
            return false;
        }

        boolean loaded = nativeDlopen(
                config.jvmLibrary.getAbsolutePath()
        );

        Log.i(TAG, "libjvm preload result: " + loaded);

        return loaded;
    }

    // --------------------------------------------------
    // Preload Library
    // --------------------------------------------------

    public static boolean preloadLibrary(File library) {

        if (library == null || !library.isFile()) {
            Log.e(
                    TAG,
                    "Library missing: "
                            + (library == null
                            ? "null"
                            : library.getAbsolutePath())
            );
            return false;
        }

        boolean loaded = nativeDlopen(
                library.getAbsolutePath()
        );

        Log.i(
                TAG,
                "Library preload: "
                        + library.getName()
                        + " = " + loaded
                        + (loaded ? "" : "; linker: " + nativeGetLastDlopenError())
        );

        return loaded;
    }

    // --------------------------------------------------
    // Path Helpers
    // --------------------------------------------------

    private static void requireReadableLibrary(
            String name,
            File library
    ) throws Exception {
        if (library == null || !library.isFile() || !library.canRead()) {
            throw new Exception(
                    "Java Runtime " + name
                            + " is missing or unreadable"
                            + (library == null ? "" : ": " + library.getAbsolutePath())
            );
        }
    }

    private static void addLibraryParent(Set<String> paths, File library) {
        if (library != null) {
            addPath(paths, library.getParentFile());
        }
    }

    private static void addPath(
            Set<String> paths,
            File file
    ) {
        if (file != null && file.isDirectory()) {
            paths.add(file.getAbsolutePath());
        }
    }

    private static String joinPaths(Set<String> paths) {

        StringBuilder builder = new StringBuilder();

        for (String path : paths) {
            if (builder.length() > 0) {
                builder.append(File.pathSeparator);
            }

            builder.append(path);
        }

        return builder.toString();
    }

    // --------------------------------------------------
    // Native Methods
    // --------------------------------------------------

    public static native int nativeChangeDirectory(String path);

    public static native boolean nativeDlopen(String path);

    public static native String nativeGetLastDlopenError();

    public static native int nativeSetEnvironment(
            String name,
            String value
    );
}

package com.eka.sjlauncher;

import android.content.Context;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;


import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SJLaunchEngine {

    private static final String TAG = "SJLaunchEngine";

    private SJLaunchEngine() {
    }

    public static final class Renderer {

        public static final String KRYPTON = "krypton";
        public static final String GL4ES = "opengles2";
        public static final String MOBILEGLUES = "mobileglues";
        public static final String KOPPER_ZINK = "opengles3_desktopgl_zink_kopper";
        public static final String VIRGL = "virgl";
        public static final String FREEDRENO = "freedreno";
        public static final String PANFROST = "panfrost";

        // Legacy identifiers remain accepted for existing saved configurations.
        public static final String ANGLE = "angle";
        public static final String ZINK = "zink";
        public static final String SOFTWARE = "software";

        private Renderer() {
        }

        public static List<String> getIds() {
            return Collections.unmodifiableList(Arrays.asList(
                    KRYPTON,
                    GL4ES,
                    MOBILEGLUES,
                    KOPPER_ZINK,
                    VIRGL,
                    FREEDRENO,
                    PANFROST,
                    ANGLE,
                    ZINK,
                    SOFTWARE
            ));
        }

        public static boolean isSupported(String renderer) {
            return renderer != null
                    && getIds().contains(
                    renderer.trim().toLowerCase(Locale.ROOT)
            );
        }

        public static String normalize(String renderer) {

            if (renderer == null || renderer.trim().isEmpty()) {
                return GL4ES;
            }

            String value = renderer.trim().toLowerCase(Locale.ROOT);

            switch (value) {
                case "krypton wrapper":
                    return KRYPTON;

                case "gl4es":
                    return GL4ES;

                case "mobile glues":
                case "opengles3_mobileglues":
                    return MOBILEGLUES;

                case "opengles3":
                    return KRYPTON;

                case "kopper zink":
                case "zink":
                case "vulkan_zink":
                    return KOPPER_ZINK;

                case "virglrenderer":
                case "gallium_virgl":
                    return VIRGL;

                case "freedreno (adreno gpu)":
                case "freedreno":
                case "gallium_freedreno":
                    return FREEDRENO;

                case "panfrost (mali gpu)":
                case "panfrost":
                case "gallium_panfrost":
                    return PANFROST;

                default:
                    return value;
            }
        }
    }

    public static final class Config {

        public File runtimeHome;
        public File gameDirectory;
        public File nativesDirectory;

        public String libraryPath;

        public String mainClass;
        public String classPath;
        public String username;
        public String version;
        public String accessToken = "";
        public String renderer = Renderer.GL4ES;

        public int maxMemoryMb = 1024;
        public boolean offline = true;

        public List<String> jvmArguments = new ArrayList<>();
        public List<String> gameArguments = new ArrayList<>();
    }

    // --------------------------------------------------
    // VALIDATION
    // --------------------------------------------------

    public static void validate(Config config) {

        if (config == null) {
            throw new IllegalArgumentException(
                    "Launch configuration is missing."
            );
        }

        if (config.runtimeHome == null
                || !config.runtimeHome.isDirectory()) {
            throw new IllegalArgumentException(
                    "Java runtime directory was not found."
            );
        }

        File javaExecutable =
                com.eka.sjlauncher.core.SJHybridCore.resolveJavaExecutable(
                        config.runtimeHome
                );

        if (javaExecutable == null || !javaExecutable.isFile()) {
            throw new IllegalArgumentException(
                    "Java executable was not found."
            );
        }

        File jvmLibrary =
                com.eka.sjlauncher.core.SJHybridCore.resolveJvmLibrary(
                        config.runtimeHome
                );

        if (jvmLibrary == null || !jvmLibrary.isFile()) {
            throw new IllegalArgumentException(
                    "libjvm.so was not found."
            );
        }

        if (config.gameDirectory == null
                || !config.gameDirectory.isDirectory()) {
            throw new IllegalArgumentException(
                    "Minecraft game directory does not exist."
            );
        }

        if (config.nativesDirectory == null
                || !config.nativesDirectory.isDirectory()) {
            throw new IllegalArgumentException(
                    "Minecraft natives directory does not exist."
            );
        }

        MinecraftNativeLibraryValidator.Result nativeResult =
                MinecraftNativeLibraryValidator.validate(
                        config.nativesDirectory
                );

        if (!nativeResult.isReady()) {
            throw new IllegalArgumentException(
                    "Minecraft native validation failed:\n"
                            + nativeResult.getReport()
            );
        }

        Log.i(TAG, nativeResult.getReport());

        if (config.mainClass == null
                || config.mainClass.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Minecraft main class is missing."
            );
        }

        if (config.classPath == null
                || config.classPath.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Minecraft classpath is missing."
            );
        }

        validateClassPath(config.classPath);

        if (config.username == null
                || config.username.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Player username is missing."
            );
        }

        if (config.maxMemoryMb < 256) {
            throw new IllegalArgumentException(
                    "Maximum memory must be at least 256 MB."
            );
        }

        config.renderer = Renderer.normalize(config.renderer);

        if (!Renderer.isSupported(config.renderer)) {
            throw new IllegalArgumentException(
                    "Unknown renderer: " + config.renderer
            );
        }

        if (config.jvmArguments == null) {
            config.jvmArguments = new ArrayList<>();
        }

        if (config.gameArguments == null) {
            config.gameArguments = new ArrayList<>();
        }
    }

    private static void validateClassPath(String classPath) {

        String[] entries = classPath.split(
                Pattern.quote(File.pathSeparator)
        );

        for (String entry : entries) {

            if (entry == null
                    || entry.trim().isEmpty()
                    || !new File(entry).isFile()) {

                throw new IllegalArgumentException(
                        "Classpath contains a missing file: " + entry
                );
            }
        }
    }

    // --------------------------------------------------
    // JVM ARGUMENTS
    // --------------------------------------------------

    private static File findFileRecursively(File root, String fileName) {
        if (root == null || !root.isDirectory()) return null;
        File[] children = root.listFiles();
        if (children == null) return null;
        for (File child : children) {
            if (child.isFile() && fileName.equals(child.getName())) return child;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                File found = findFileRecursively(child, fileName);
                if (found != null) return found;
            }
        }
        return null;
    }

    public static List<String> buildJvmArguments(
            Config config,
            SJRuntimeBootstrap.RuntimeConfig runtimeConfig,
            Context context) {

        if (config == null) {
            throw new IllegalArgumentException(
                    "Launch configuration is missing."
            );
        }

        List<String> args = new ArrayList<>();

        args.add("-Xms256M");
        args.add("-Xmx" + config.maxMemoryMb + "M");

        boolean cacioEnabled = addCaciocavalloArguments(
                args, context, runtimeConfig.javaMajor);
        args.add("-Djava.awt.headless=" + (!cacioEnabled));
        args.add("-Dfile.encoding=UTF-8");
        args.add("-Djava.home=" + runtimeConfig.javaHome.getAbsolutePath());
        args.add("-Dos.name=Linux");
        args.add("-Dos.version=Android-" + android.os.Build.VERSION.RELEASE);
        args.add("-Duser.language=en");
        args.add("-Duser.country=US");
        args.add("-Duser.timezone=" + java.util.TimeZone.getDefault().getID());
        File jnaRoot = new File(context.getFilesDir(), "runtimes/jna");
        File jnaDispatch = findFileRecursively(jnaRoot, "libjnidispatch.so");
        File jnaDirectory = jnaDispatch == null
                ? jnaRoot : jnaDispatch.getParentFile();
        String jnaPath = jnaDirectory.getAbsolutePath();
        args.add("-Djna.boot.library.path=" + jnaPath);
        args.add("-Djna.library.path=" + jnaPath);
        args.add("-Dorg.lwjgl.vulkan.libname=libvulkan.so");
        args.add("-Dorg.lwjgl.spvc.libname=spirv-cross-c-shared");
        args.add("-Dorg.lwjgl.system.allocator=system");
        String rendererLibrary = getRendererLibraryName(Renderer.normalize(config.renderer));
        if (rendererLibrary != null) {
            // LWJGL 3 routes this alias through the native SJExec dlopen hook,
            // which returns the prepared EGL/renderer handle. LWJGL 2 keeps
            // loading the selected legacy renderer library directly.
            String lwjglLibrary = usesLwjgl3(config.classPath)
                    ? "libGLSJ.so" : rendererLibrary;
            args.add("-Dorg.lwjgl.opengl.libname=" + lwjglLibrary);
        }
        args.add("-Dlog4j2.formatMsgNoLookups=true");
        args.add("-Dfml.earlyprogresswindow=false");
        args.add("-Dloader.disable_forked_guis=true");
        args.add("-Djdk.lang.Process.launchMechanism=FORK");

        File userHome = ".minecraft".equals(config.gameDirectory.getName())
                ? config.gameDirectory.getParentFile()
                : config.gameDirectory;
        if (userHome == null) userHome = config.gameDirectory;
        args.add("-Duser.home=" + userHome.getAbsolutePath());

        args.add(
                "-Djava.io.tmpdir="
                        + runtimeConfig.cacheDirectory.getAbsolutePath()
        );

        // SJRuntimeBootstrap already includes the Minecraft natives directory.
        // Merge paths in insertion order and deduplicate them so rebuilding launch
        // arguments with the same Config never grows java.library.path repeatedly.
        java.util.LinkedHashSet<String> libraryPaths =
                new java.util.LinkedHashSet<>();
        if (runtimeConfig.libraryPath != null
                && !runtimeConfig.libraryPath.trim().isEmpty()) {
            for (String path : runtimeConfig.libraryPath.split(
                    Pattern.quote(File.pathSeparator))) {
                if (path != null && !path.trim().isEmpty()) {
                    libraryPaths.add(path.trim());
                }
            }
        }
        if (config.nativesDirectory != null
                && config.nativesDirectory.isDirectory()) {
            libraryPaths.add(config.nativesDirectory.getAbsolutePath());
        }
        if (jnaDirectory.isDirectory()) {
            libraryPaths.add(jnaDirectory.getAbsolutePath());
        }

        StringBuilder resolvedLibraryPath = new StringBuilder();
        for (String path : libraryPaths) {
            if (resolvedLibraryPath.length() > 0) {
                resolvedLibraryPath.append(File.pathSeparator);
            }
            resolvedLibraryPath.append(path);
        }
        String libraryPath = resolvedLibraryPath.toString();
        config.libraryPath = libraryPath;

        args.add("-Djava.library.path=" + libraryPath);
        args.add("-Djava.class.path=" + config.classPath);

        if (config.jvmArguments != null) {
            List<String> source = config.jvmArguments;

            for (int i = 0; i < source.size(); i++) {
                String argument = source.get(i);
                if (argument == null || argument.trim().isEmpty()) continue;
                String value = argument.trim();

                // HotSpot JNI options use --module-option=value. Convert
                // launcher metadata's two-token form just like Mojo does.
                if ("-p".equals(value)) value = "--module-path";
                if ("--add-reads".equals(value)
                        || "--add-exports".equals(value)
                        || "--add-opens".equals(value)
                        || "--add-modules".equals(value)
                        || "--limit-modules".equals(value)
                        || "--module-path".equals(value)
                        || "--patch-module".equals(value)
                        || "--upgrade-module-path".equals(value)) {
                    if (i + 1 < source.size()) {
                        String optionValue = source.get(++i);
                        if (optionValue != null && !optionValue.trim().isEmpty()) {
                            args.add(value + "=" + optionValue.trim());
                        }
                    }
                    continue;
                }

                // Classpath is supplied by SJLaunchEngine; do not let
                // metadata add a second, conflicting classpath.
                if ("-cp".equals(value)
                        || "-classpath".equals(value)
                        || "--class-path".equals(value)) {
                    if (i + 1 < source.size()) i++;
                    continue;
                }

                if (value.startsWith("--class-path=")) {
                    continue;
                }

                if ("-d32".equals(value)
                        || "-d64".equals(value)
                        || "-Xint".equals(value)
                        || "-XX:+UseTransparentHugePages".equals(value)
                        || "-XX:+UseLargePagesInMetaspace".equals(value)
                        || "-XX:+UseLargePages".equals(value)
                        || value.startsWith("-XX:ActiveProcessorCount")
                        || value.startsWith("-Xms")
                        || value.startsWith("-Xmx")
                        || value.startsWith("-Djava.home=")
                        || value.startsWith("-Dfile.encoding=")
                        || value.startsWith("-Djava.class.path=")
                        || value.startsWith("-Djava.library.path=")
                        || value.startsWith("-Djava.io.tmpdir=")
                        || value.startsWith("-Duser.home=")
                        || value.startsWith("-Djava.awt.headless=")
                        || value.startsWith("-Djna.boot.library.path=")
                        || value.startsWith("-Djna.library.path=")) {
                    continue;
                }

                args.add(value);
            }
        }

        args.add("-XX:ActiveProcessorCount="
                + java.lang.Runtime.getRuntime().availableProcessors());

        return args;
    }

    /**
     * Configure the bundled Caciocavallo AWT bridge using the same
     * Java-version split as Mojo: bootclasspath on Java 8 and a
     * javaagent plus module exports on Java 17+.
     */
    private static boolean addCaciocavalloArguments(
            List<String> args,
            Context context,
            int javaMajor) {

        File componentRoot = new File(context.getFilesDir(), "components");

        if (javaMajor == 8) {
            File cacioDirectory = new File(componentRoot, "caciocavallo");
            File[] jars = cacioDirectory.listFiles((dir, name) ->
                    name != null && name.endsWith(".jar"));
            if (jars == null || jars.length == 0
                    || !new File(cacioDirectory,
                            "cacio-androidnw-1.10-SNAPSHOT.jar").isFile()
                    || !new File(cacioDirectory,
                            "cacio-shared-1.10-SNAPSHOT.jar").isFile()) {
                return false;
            }

            StringBuilder bootClasspath = new StringBuilder("-Xbootclasspath/p");
            for (File jar : jars) {
                if (jar.isFile() && jar.length() > 0) {
                    bootClasspath.append(':').append(jar.getAbsolutePath());
                }
            }
            if (bootClasspath.length() == "-Xbootclasspath/p".length()) {
                return false;
            }

            android.util.DisplayMetrics metrics =
                    context.getResources().getDisplayMetrics();
            args.add("-Dcacio.managed.screensize="
                    + Math.max(1, metrics.widthPixels) + "x"
                    + Math.max(1, metrics.heightPixels));
            args.add("-Dcacio.font.fontmanager=sun.awt.X11FontManager");
            args.add("-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler");
            args.add("-Dswing.defaultlaf=javax.swing.plaf.metal.MetalLookAndFeel");
            args.add("-Dawt.toolkit=net.java.openjdk.cacio.ctc.CTCToolkit");
            args.add("-Djava.awt.graphicsenv=net.java.openjdk.cacio.ctc.CTCGraphicsEnvironment");
            args.add(bootClasspath.toString());
            return true;
        }

        if (javaMajor >= 17) {
            File cacioDirectory = new File(componentRoot, "caciocavallo17");
            File agent = new File(cacioDirectory, "cacio-agent.jar");
            File shared = new File(cacioDirectory, "cacio-shared-1.19.1-SNAPSHOT.jar");
            File toolkit = new File(cacioDirectory, "cacio-tta-1.19.1-SNAPSHOT.jar");
            if (!agent.isFile() || agent.length() == 0
                    || !shared.isFile() || shared.length() == 0
                    || !toolkit.isFile() || toolkit.length() == 0) {
                return false;
            }

            android.util.DisplayMetrics metrics =
                    context.getResources().getDisplayMetrics();
            args.add("-Dcacio.managed.screensize="
                    + Math.max(1, metrics.widthPixels) + "x"
                    + Math.max(1, metrics.heightPixels));
            args.add("-Dcacio.font.fontmanager=sun.awt.X11FontManager");
            args.add("-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler");
            args.add("-Dswing.defaultlaf=javax.swing.plaf.metal.MetalLookAndFeel");
            args.add("-javaagent:" + agent.getAbsolutePath());
            args.add("-Dawt.toolkit=com.github.caciocavallosilano.cacio.ctc.CTCToolkit");
            args.add("-Djava.awt.graphicsenv=com.github.caciocavallosilano.cacio.ctc.CTCGraphicsEnvironment");

            String[] moduleOptions = {
                    "--add-exports=java.desktop/java.awt=ALL-UNNAMED",
                    "--add-exports=java.desktop/java.awt.peer=ALL-UNNAMED",
                    "--add-exports=java.desktop/sun.awt.image=ALL-UNNAMED",
                    "--add-exports=java.desktop/sun.java2d=ALL-UNNAMED",
                    "--add-exports=java.desktop/java.awt.dnd.peer=ALL-UNNAMED",
                    "--add-exports=java.desktop/sun.awt=ALL-UNNAMED",
                    "--add-exports=java.desktop/sun.awt.event=ALL-UNNAMED",
                    "--add-exports=java.desktop/sun.awt.datatransfer=ALL-UNNAMED",
                    "--add-exports=java.desktop/sun.font=ALL-UNNAMED",
                    "--add-exports=java.base/sun.security.action=ALL-UNNAMED",
                    "--add-opens=java.base/java.util=ALL-UNNAMED",
                    "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.font=ALL-UNNAMED",
                    "--add-opens=java.desktop/sun.java2d=ALL-UNNAMED",
                    "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED"
            };
            Collections.addAll(args, moduleOptions);
            return true;
        }

        return false;
    }

    private static boolean usesLwjgl3(String classPath) {
        if (classPath == null || classPath.trim().isEmpty()) return false;
        String[] entries = classPath.split(Pattern.quote(File.pathSeparator));
        for (String entry : entries) {
            if (entry == null || entry.trim().isEmpty()) continue;
            String name = new File(entry).getName().toLowerCase(Locale.ROOT);
            if (name.startsWith("lwjgl-system-") || "lwjgl-system.jar".equals(name)) {
                return true;
            }
        }
        return false;
    }

    // Return the native GL library expected by the selected LWJGL generation.
    private static String getRendererLibraryName(String renderer) {
        switch (renderer) {
            case Renderer.KRYPTON:
                return "libng_gl4es.so";
            case Renderer.GL4ES:
                return "libgl4es_114.so";
            case Renderer.MOBILEGLUES:
                return "libmobileglues.so";
            case Renderer.KOPPER_ZINK:
                return "libglxshim.so";
            case Renderer.VIRGL:
                return "libOSMesa_2121.so";
            case Renderer.FREEDRENO:
                return "libOSMesa_8.so";
            case Renderer.PANFROST:
                return "libOSMesa_2300d.so";
            case Renderer.ANGLE:
                return "libGLESv2_angle.so";
            default:
                return null;
        }
    }

    // --------------------------------------------------
    // RENDERER
    // --------------------------------------------------

    public static String getRenderer(Config config) {

        if (config == null) {
            return Renderer.GL4ES;
        }

        String renderer = Renderer.normalize(config.renderer);

        if (!Renderer.isSupported(renderer)) {
            throw new IllegalArgumentException(
                    "Unsupported renderer: " + renderer
            );
        }

        return renderer;
    }

    // --------------------------------------------------
    // LAUNCH
    // --------------------------------------------------

    private static void prepareMobileGluesEnvironment(Context context, String renderer) {
        if (!Renderer.MOBILEGLUES.equals(renderer)) {
            return;
        }

        // Zalith stores MobileGlues data in the lowercase "mobileglues"
        // directory. Preserve the older SJ "MobileGlues" directory by
        // migrating it when possible, or continue using it if rename fails.
        File filesDirectory = context.getFilesDir();
        File mobileGluesDirectory = new File(filesDirectory, "mobileglues");
        File legacyDirectory = new File(filesDirectory, "MobileGlues");

        if (!mobileGluesDirectory.exists() && legacyDirectory.isDirectory()) {
            if (!legacyDirectory.renameTo(mobileGluesDirectory)) {
                mobileGluesDirectory = legacyDirectory;
                Log.w(TAG, "Keeping legacy MobileGlues data directory because "
                        + "it could not be migrated.");
            }
        }

        if (!mobileGluesDirectory.isDirectory()
                && !mobileGluesDirectory.mkdirs()
                && !mobileGluesDirectory.isDirectory()) {
            throw new IllegalStateException(
                    "Could not create MobileGlues data directory: "
                            + mobileGluesDirectory.getAbsolutePath());
        }
        if (!mobileGluesDirectory.canWrite()) {
            throw new IllegalStateException(
                    "MobileGlues data directory is not writable: "
                            + mobileGluesDirectory.getAbsolutePath());
        }

        try {
            Os.setenv("MG_DIR_PATH", mobileGluesDirectory.getAbsolutePath(), true);
            Os.setenv("MG_COUNT_LAUNCH", "1", true);
        } catch (ErrnoException e) {
            throw new IllegalStateException(
                    "Could not configure MobileGlues environment", e);
        }

        Log.i(TAG, "MobileGlues data directory: "
                + mobileGluesDirectory.getAbsolutePath());
    }

    private static void prepareMesaRendererEnvironment(Context context, String renderer) {
        if (!Renderer.VIRGL.equals(renderer)) {
            return;
        }

        File socketPath = new File(context.getCacheDir(), ".virgl_test");
        try {
            Os.setenv("VTEST_SOCKET_NAME", socketPath.getAbsolutePath(), true);
        } catch (ErrnoException e) {
            throw new IllegalStateException(
                    "Could not configure VirGL test socket path", e);
        }

        Log.i(TAG, "VirGL socket path: " + socketPath.getAbsolutePath());
    }

    /**
     * Prepare the EGL/GL client provider used by Mojo's Android GLFW backend.
     * The native renderer loader still validates and activates the selected
     * renderer; SJExec supplies the real EGL context/window integration.
     */
    private static void prepareEglBackend(Context context, String renderer) {
        // VirGL/Freedreno/Panfrost use GLFW's OSMesa context API, not EGL.
        // Their native OSMesa provider is activated before JVM startup by
        // RendererLoader.cpp; GLFW presents the OSMesa framebuffer to Surface.
        if (Renderer.VIRGL.equals(renderer)
                || Renderer.FREEDRENO.equals(renderer)
                || Renderer.PANFROST.equals(renderer)) {
            Log.i(TAG, "Using Android OSMesa context/presentation bridge: " + renderer);
            return;
        }
        File nativeLibraryDirectory = new File(
                context.getApplicationInfo().nativeLibraryDir
        );
        if (!nativeLibraryDirectory.isDirectory()) {
            throw new IllegalStateException(
                    "Android native library directory is unavailable: "
                            + nativeLibraryDirectory.getAbsolutePath()
            );
        }

        // GLFW's JNI module is loaded by MinecraftSurfaceView before launch.
        // Load SJExec explicitly so its native methods are registered for
        // this application class loader as well.
        System.loadLibrary("sjexec");
        SJExec.setNativeLibraryDir(nativeLibraryDirectory.getAbsolutePath());

        final String rendererLibrary;
        final boolean useNamespaceBypass;
        final boolean useGlesContext;
        final int glesMajorVersion;

        switch (renderer) {
            case Renderer.GL4ES:
                rendererLibrary = "libgl4es_114.so";
                useNamespaceBypass = false;
                useGlesContext = true;
                glesMajorVersion = 2;
                break;

            case Renderer.KRYPTON:
                rendererLibrary = "libng_gl4es.so";
                useNamespaceBypass = false;
                useGlesContext = true;
                glesMajorVersion = 3;
                break;

            case Renderer.MOBILEGLUES:
                rendererLibrary = "libmobileglues.so";
                useNamespaceBypass = false;
                useGlesContext = true;
                glesMajorVersion = 3;
                break;

            case Renderer.ANGLE:
                rendererLibrary = "libEGL_angle.so";
                useNamespaceBypass = false;
                useGlesContext = true;
                glesMajorVersion = 3;
                break;

            case Renderer.KOPPER_ZINK:
                // Mesa's EGL provider must be loaded through the primary
                // namespace; Zink exposes desktop GL over Vulkan, not GLES.
                SJExec.preloadVulkan();
                rendererLibrary = "libEGL_mesa.so";
                useNamespaceBypass = true;
                useGlesContext = false;
                glesMajorVersion = 3;
                break;

            default:
                throw new IllegalStateException(
                        "No working EGL context bridge is registered for renderer: "
                                + renderer
                );
        }

        boolean prepared = SJExec.prepareEgl(
                rendererLibrary,
                useNamespaceBypass,
                useGlesContext,
                glesMajorVersion
        );
        if (!prepared) {
            throw new IllegalStateException(
                    "Mojo EGL bootstrap rejected renderer " + renderer
                            + " (provider=" + rendererLibrary
                            + ", namespaceBypass=" + useNamespaceBypass
                            + ", GLES=" + useGlesContext
                            + ", major=" + glesMajorVersion + ")."
            );
        }

        Log.i(TAG, "Mojo EGL backend prepared: " + renderer
                + " using " + rendererLibrary);
    }

    public static synchronized int launch(Context context, Config config) {

        if (context == null) {
            throw new IllegalArgumentException(
                    "Android context is missing."
            );
        }

        validate(config);

        if (!NativeLaunchBridge.isAvailable()) {
            throw new IllegalStateException(
                    "Native bridge is unavailable: "
                            + NativeLaunchBridge.getLoadError()
            );
        }

        File jvmLibrary =
                JavaRuntimeManager.findJvmLibrary(
                        config.runtimeHome
                );

        if (jvmLibrary == null || !jvmLibrary.isFile()) {
            throw new IllegalStateException(
                    "Unable to locate libjvm.so."
            );
        }

        Log.i(TAG, "Runtime: "
                + config.runtimeHome.getAbsolutePath());

        Log.i(TAG, "JVM library: "
                + jvmLibrary.getAbsolutePath());

        Log.i(TAG, "Game directory: "
                + config.gameDirectory.getAbsolutePath());

        Log.i(TAG, "Minecraft natives: "
                + config.nativesDirectory.getAbsolutePath());

        Log.i(TAG, "Java library path: "
                + config.libraryPath);

        Log.i(TAG, "Minecraft version: " + config.version);

        Log.i(TAG, "Main class: " + config.mainClass);

        Log.i(TAG, "Classpath entries: "
                + config.classPath.split(
                Pattern.quote(File.pathSeparator)
        ).length);

        String renderer = getRenderer(config);

        Log.i(TAG, "Selected renderer: " + renderer);

        // Run the renderer capability checks before preparing or starting the JVM.
        // This rejects unsupported GLES/Vulkan backends with a useful message
        // instead of allowing a later native launch failure.
        com.eka.sjlauncher.renderer.RendererLoader.Result rendererCheck =
                com.eka.sjlauncher.core.SJHybridCore.prepareRenderer(context, renderer);
        if (!rendererCheck.ready) {
            throw new IllegalStateException(
                    "Renderer is not supported on this device: " + rendererCheck.message);
        }
        Log.i(TAG, "Renderer capability check passed: " + rendererCheck.message);

        // Prepare JAVA_HOME, TMPDIR, LD_LIBRARY_PATH and the Android
        // linker namespace before native renderer and JVM initialization.
        int javaMajor = RuntimeCompat.detectJavaMajor(config.runtimeHome);
        if (javaMajor <= 0) {
            throw new IllegalStateException(
                    "Could not detect embedded Java runtime version: "
                            + config.runtimeHome.getAbsolutePath()
            );
        }

        SJRuntimeBootstrap.RuntimeConfig runtimeConfig;
        try {
            runtimeConfig = SJRuntimeBootstrap.prepare(
                    context,
                    config.runtimeHome,
                    config.gameDirectory,
                    config.nativesDirectory,
                    javaMajor
            );
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not prepare embedded Java runtime",
                    e
            );
        }

        List<String> jvmArgs = buildJvmArguments(config, runtimeConfig, context);

        // Renderer activation and libjvm loading happen in the native launcher.
        // This preserves Mojo's order: renderer/native setup first, then JVM dlopen.
        prepareMobileGluesEnvironment(context, renderer);
        prepareMesaRendererEnvironment(context, renderer);
        prepareEglBackend(context, renderer);

        return NativeLaunchBridge.launch(
                jvmLibrary,
                jvmArgs,
                config.mainClass,
                config.gameArguments,
                renderer,
                usesLwjgl3(config.classPath)
        );
    }
}

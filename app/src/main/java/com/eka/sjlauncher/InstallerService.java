package com.eka.sjlauncher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs Forge-family installers in an isolated Android process.
 * The bundled Java executable is never exec'd; the existing JNI launcher
 * loads libjvm.so directly. System.exit() can only terminate this service process.
 */
public final class InstallerService extends Service {
    public static final String ACTION_INSTALL = "com.eka.sjlauncher.INSTALL_FORGE_LIKE";
    public static final String EXTRA_RUNTIME_HOME = "runtime_home";
    public static final String EXTRA_JAVA_MAJOR = "java_major";
    public static final String EXTRA_MAIN = "main";
    public static final String EXTRA_CLASSPATH = "classpath";
    public static final String EXTRA_GAME_DIR = "game_dir";
    public static final String EXTRA_TEMP_DIR = "temp_dir";
    public static final String EXTRA_LOADER = "loader";
    public static final String EXTRA_VERSION = "version";

    private static final String TAG = "SJInstallerService";
    private static final String CHANNEL = "sj_installer";

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || !ACTION_INSTALL.equals(intent.getAction())) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        String loader = intent.getStringExtra(EXTRA_LOADER);
        String version = intent.getStringExtra(EXTRA_VERSION);
        startForeground(7104, buildNotification(loader, version));
        try {
            File marker = new File(getCacheDir(), "sj-forge-installer.pid");
            try (java.io.FileOutputStream output = new java.io.FileOutputStream(marker)) {
                output.write(String.valueOf(android.os.Process.myPid()).getBytes("UTF-8"));
            }
        } catch (Exception markerError) {
            Log.e(TAG, "Could not write installer process marker", markerError);
        }

        new Thread(() -> runInstaller(intent, startId), "SJNativeInstaller").start();
        return START_NOT_STICKY;
    }

    private void runInstaller(Intent intent, int startId) {
        try {
            File runtimeHome = new File(intent.getStringExtra(EXTRA_RUNTIME_HOME));
            int javaMajor = intent.getIntExtra(EXTRA_JAVA_MAJOR, 17);
            String mainClass = intent.getStringExtra(EXTRA_MAIN);
            String classPath = intent.getStringExtra(EXTRA_CLASSPATH);
            File gameDir = new File(intent.getStringExtra(EXTRA_GAME_DIR));
            File tempDir = new File(intent.getStringExtra(EXTRA_TEMP_DIR));
            String loader = intent.getStringExtra(EXTRA_LOADER);

            if (!runtimeHome.isDirectory() || mainClass == null || mainClass.trim().isEmpty()
                    || classPath == null || classPath.trim().isEmpty()) {
                throw new IllegalStateException("Installer runtime or manifest entry point is missing.");
            }

            File nativesDir = new File(getCacheDir(), "sj-forge-installer-natives");
            if (!nativesDir.isDirectory() && !nativesDir.mkdirs()) {
                throw new IllegalStateException("Cannot create installer native directory.");
            }
            SJRuntimeBootstrap.RuntimeConfig runtime =
                    SJRuntimeBootstrap.prepare(
                            this, runtimeHome, gameDir, nativesDir, javaMajor);
            // NativeLaunchBridge loads libjvm after the runtime linker
            // paths and ELF dependency hints have been prepared, matching Mojo.

            List<String> vmArgs = new ArrayList<>();
            vmArgs.add("-Djava.home=" + runtime.javaHome.getAbsolutePath());
            vmArgs.add("-Djava.library.path=" + runtime.libraryPath);
            File jnaDirectory = new File(getFilesDir(), "runtimes/jna");
            vmArgs.add("-Djna.boot.library.path=" + jnaDirectory.getAbsolutePath());
            vmArgs.add("-Djna.library.path=" + jnaDirectory.getAbsolutePath());
            vmArgs.add("-Djava.class.path=" + classPath);
            vmArgs.add("-Djava.awt.headless=false");
            vmArgs.add("-Dcacio.managed.screensize=1280x720");
            vmArgs.add("-Dcacio.font.fontmanager=sun.awt.X11FontManager");
            vmArgs.add("-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler");
            vmArgs.add("-Dswing.defaultlaf=javax.swing.plaf.metal.MetalLookAndFeel");
            vmArgs.add("-Djava.net.preferIPv4Stack=true");
            vmArgs.add("-Dfile.encoding=UTF-8");
            // MojoLauncher uses the app storage root as user.home and
            // keeps the actual .minecraft directory as the game directory.
            vmArgs.add("-Duser.home=" + getFilesDir().getAbsolutePath());
            vmArgs.add("-Duser.dir=" + gameDir.getAbsolutePath());
            vmArgs.add("-Dmojo.path.game=" + gameDir.getAbsolutePath());
            vmArgs.add("-Djava.io.tmpdir=" + tempDir.getAbsolutePath());
            vmArgs.add("-Dsj.installer.successFile="
                    + new File(getCacheDir(), "sj-forge-installer-success").getAbsolutePath());
            vmArgs.add("-Dsj.installer.errorFile="
                    + new File(getCacheDir(), "sj-forge-installer-agent-error.txt").getAbsolutePath());
            vmArgs.add("-Duser.language=en");
            vmArgs.add("-Duser.country=US");
            vmArgs.add("-Dos.name=Linux");
            vmArgs.add("-Dfml.earlyprogresswindow=false");
            vmArgs.add("-Dloader.disable_forked_guis=true");
            vmArgs.add("-Djdk.lang.Process.launchMechanism=FORK");

            File installerAgent = copyInstallerAgent(loader);
            vmArgs.addAll(buildAwtArguments(runtime.javaMajor));
            if (installerAgent == null || !installerAgent.isFile()) {
                throw new IllegalStateException("SJ Forge/NeoForge installer agent is missing.");
            }
            vmArgs.add("-javaagent:" + installerAgent.getAbsolutePath()
                    + (loader != null && loader.equalsIgnoreCase("OptiFine") ? "=OF" : ""));

            // MojoLauncher starts the installer JAR's Main-Class with no CLI
            // arguments and lets the AWT agent select Install Client.
            List<String> appArgs = new ArrayList<>();

            int result = NativeLaunchBridge.launchInstaller(
                    runtime.jvmLibrary, vmArgs, mainClass, appArgs);

            if (result != 0) {
                throw new IllegalStateException(loader + " installer returned native code " + result);
            }
        } catch (Throwable error) {
            Log.e(TAG, "Installer execution failed", error);
            File errorFile = new File(getCacheDir(), "sj-forge-installer-error.txt");
            try (java.io.FileOutputStream output = new java.io.FileOutputStream(errorFile)) {
                output.write((error.toString() + "\n").getBytes("UTF-8"));
            } catch (Exception ignored) {
                Log.e(TAG, "Could not persist installer error", ignored);
            }
        } finally {
            try {
                new File(getCacheDir(), "sj-forge-installer-finished").createNewFile();
            } catch (Exception ignored) { }
            stopForeground(true);
            stopSelf(startId);
        }
    }

    private File copyInstallerAgent(String loader) throws Exception {
        String assetName = "forge-installer-agent.jar";
        if (loader != null && loader.toLowerCase(java.util.Locale.ROOT).contains("neo")) {
            assetName = "neoforge-installer-agent.jar";
        }
        File directory = new File(getCacheDir(), "sj-installer-agents");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IllegalStateException("Cannot create installer agent directory.");
        }
        File destination = new File(directory, assetName);
        try (java.io.InputStream input = getAssets().open(assetName);
             java.io.FileOutputStream output = new java.io.FileOutputStream(destination)) {
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
            output.getFD().sync();
        }
        if (!destination.isFile() || destination.length() < 128) {
            throw new IllegalStateException("Installer agent asset is empty: " + assetName);
        }
        return destination;
    }

    private List<String> buildAwtArguments(int javaMajor) throws Exception {
        File components = new File(getFilesDir(), "components");
        List<String> arguments = new ArrayList<>();

        android.util.DisplayMetrics metrics =
                getResources().getDisplayMetrics();
        String screenSize = Math.max(1, metrics.widthPixels) + "x"
                + Math.max(1, metrics.heightPixels);
        arguments.add("-Dcacio.managed.screensize=" + screenSize);
        arguments.add("-Dcacio.font.fontmanager=sun.awt.X11FontManager");
        arguments.add("-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler");
        arguments.add("-Dswing.defaultlaf=javax.swing.plaf.metal.MetalLookAndFeel");

        if (javaMajor <= 8) {
            File cacio = new File(components, "caciocavallo");
            File[] jars = cacio.listFiles((dir, name) -> name.endsWith(".jar"));
            if (jars == null || jars.length == 0) {
                throw new IllegalStateException("Java 8 Caciocavallo components are missing.");
            }
            java.util.Arrays.sort(jars, (a, b) -> a.getName().compareTo(b.getName()));
            StringBuilder bootPath = new StringBuilder();
            for (File jar : jars) {
                if (bootPath.length() > 0) bootPath.append(File.pathSeparator);
                bootPath.append(jar.getAbsolutePath());
            }
            arguments.add("-Xbootclasspath/p:" + bootPath);
            arguments.add("-Dawt.toolkit=net.java.openjdk.cacio.ctc.CTCToolkit");
            arguments.add("-Djava.awt.graphicsenv=net.java.openjdk.cacio.ctc.CTCGraphicsEnvironment");
            return arguments;
        }

        File cacio = new File(components, "caciocavallo17");
        File cacioAgent = new File(cacio, "cacio-agent.jar");
        File shared = new File(cacio, "cacio-shared-1.19.1-SNAPSHOT.jar");
        File toolkit = new File(cacio, "cacio-tta-1.19.1-SNAPSHOT.jar");
        if (!cacioAgent.isFile() || !shared.isFile() || !toolkit.isFile()) {
            throw new IllegalStateException("Java 17+ Caciocavallo components are incomplete.");
        }

        arguments.add("-javaagent:" + cacioAgent.getAbsolutePath());
        arguments.add("-Dawt.toolkit=com.github.caciocavallosilano.cacio.ctc.CTCToolkit");
        arguments.add("-Djava.awt.graphicsenv=com.github.caciocavallosilano.cacio.ctc.CTCGraphicsEnvironment");
        String[] exports = {
                "java.desktop/java.awt", "java.desktop/java.awt.peer",
                "java.desktop/sun.awt.image", "java.desktop/sun.java2d",
                "java.desktop/java.awt.dnd.peer", "java.desktop/sun.awt",
                "java.desktop/sun.awt.event", "java.desktop/sun.awt.datatransfer",
                "java.desktop/sun.font", "java.base/sun.security.action"
        };
        for (String module : exports) arguments.add("--add-exports=" + module + "=ALL-UNNAMED");
        String[] opens = {
                "java.base/java.util", "java.desktop/java.awt",
                "java.desktop/sun.font", "java.desktop/sun.java2d",
                "java.base/java.lang.reflect"
        };
        for (String module : opens) arguments.add("--add-opens=" + module + "=ALL-UNNAMED");
        return arguments;
    }

    private Notification buildNotification(String loader, String version) {
        String title = (loader == null ? "Mod loader" : loader) + " installation";
        String details = version == null ? "Preparing installer" : "Installing " + version;
        if (Build.VERSION.SDK_INT >= 26) {
            return new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle("SJ Launcher")
                    .setContentText(title + " · " + details)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .build();
        }
        return new Notification.Builder(this)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("SJ Launcher")
                .setContentText(title + " · " + details)
                .setOngoing(true)
                .build();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "Installer", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

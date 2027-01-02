package com.eka.sjlauncher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Installs Forge-like client profiles through the official AWT installer.
 *
 * The installer runs in an isolated Android process with the Mojo-style
 * Caciocavallo toolkit and Java agent. Installer System.exit() calls therefore
 * cannot terminate the main SJ Launcher process.
 */
public final class ForgeLikeInstaller {

    private static final String TAG = "SJForgeLikeInstaller";
    private static final String PREFS = "SJLauncher";
    private static final long INSTALL_TIMEOUT_MINUTES = 20L;

    public enum Loader {
        FORGE,
        NEOFORGE,
        OPTIFINE
    }

    public interface ProgressListener {
        void onProgress(String stage, String message);
    }

    public static final class InstallResult {
        public final String instanceName;
        public final String profileId;
        public final String minecraftVersion;
        public final String loaderVersion;
        public final File profileJson;
        public final File installerJar;

        InstallResult(
                String instanceName,
                String profileId,
                String minecraftVersion,
                String loaderVersion,
                File profileJson,
                File installerJar) {
            this.instanceName = instanceName;
            this.profileId = profileId;
            this.minecraftVersion = minecraftVersion;
            this.loaderVersion = loaderVersion;
            this.profileJson = profileJson;
            this.installerJar = installerJar;
        }
    }

    private ForgeLikeInstaller() {
    }

    public static InstallResult install(
            Context context,
            Loader loader,
            String minecraftVersion,
            String loaderVersion,
            ProgressListener listener) throws Exception {
        return installInternal(context, loader, minecraftVersion, loaderVersion, null, listener);
    }

    public static InstallResult installOptiFine(
            Context context,
            String minecraftVersion,
            String optiFineVersion,
            String downloadUrl,
            ProgressListener listener) throws Exception {
        if (downloadUrl == null || downloadUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("OptiFine download URL is missing.");
        }
        return installInternal(context, Loader.OPTIFINE, minecraftVersion,
                optiFineVersion, downloadUrl, listener);
    }

    private static synchronized InstallResult installInternal(
            Context context,
            Loader loader,
            String minecraftVersion,
            String loaderVersion,
            String installerUrlOverride,
            ProgressListener listener) throws Exception {

        if (context == null || loader == null) {
            throw new IllegalArgumentException("Installer arguments are missing.");
        }

        String mc = clean(minecraftVersion);
        String modLoader = clean(loaderVersion);

        if (mc.isEmpty() || modLoader.isEmpty()) {
            throw new IllegalArgumentException(
                    "Minecraft and loader versions are required.");
        }

        Context app = context.getApplicationContext();
        File gameDirectory = new File(app.getFilesDir(), ".minecraft");
        File versionsDirectory = new File(gameDirectory, "versions");
        File librariesDirectory = new File(gameDirectory, "libraries");
        File installerDirectory = new File(app.getCacheDir(), "sj-forge-installers");

        ensureDirectory(gameDirectory);
        ensureDirectory(versionsDirectory);
        ensureDirectory(librariesDirectory);
        ensureDirectory(installerDirectory);

        Set<String> previousProfiles = listVersionIds(versionsDirectory);

        String fullVersion = loader == Loader.FORGE
                ? mc + "-" + modLoader
                : modLoader;

        String installerName;
        String installerUrl;
        if (loader == Loader.OPTIFINE) {
            installerName = "OptiFine-" + mc + "-" + modLoader + ".jar";
            installerUrl = installerUrlOverride;
        } else if (loader == Loader.FORGE) {
            installerName = "forge-" + fullVersion + "-installer.jar";
            installerUrl = "https://maven.minecraftforge.net/net/minecraftforge/forge/"
                    + fullVersion + "/" + installerName;
        } else {
            installerName = "neoforge-" + fullVersion + "-installer.jar";
            installerUrl = "https://maven.neoforged.net/releases/net/neoforged/neoforge/"
                    + fullVersion + "/" + installerName;
        }

        File installerJar = new File(installerDirectory, installerName);

        // Every Forge-family installer requires the matching vanilla version
        // metadata, client JAR, libraries and assets to exist before the
        // loader profile is generated. Do this for Forge and NeoForge too,
        // not only OptiFine.
        report(listener, "Minecraft", "Preparing base Minecraft " + mc);
        ensureBaseMinecraftInstalled(app, mc, listener);

        File baseVersionJson = new File(
                new File(new File(gameDirectory, "versions"), mc),
                mc + ".json");
        JSONObject baseMetadata = MinecraftVersionManager.readVersionMetadata(
                baseVersionJson);
        JSONObject javaVersionMetadata = baseMetadata.optJSONObject("javaVersion");
        int requiredJava = JavaRuntimeManager.resolveRequiredJavaMajor(
                javaVersionMetadata == null
                        ? 0
                        : javaVersionMetadata.optInt("majorVersion", 0),
                mc);
        if (requiredJava < 0) {
            throw new IOException(
                    "Could not determine the Java requirement for Minecraft " + mc + ".");
        }
        if (requiredJava > 25) {
            throw new IOException(
                    "Minecraft " + mc + " requires Java " + requiredJava
                            + ", but this launcher only bundles runtimes through Java 25.");
        }
        String androidAbi = JavaRuntimeManager.getAndroidAbi();
        String runtimeVersion = JavaRuntimeManager.recommendedVersion(
                requiredJava, androidAbi);
        if (runtimeVersion == null) {
            throw new IOException(
                    "No bundled Java runtime satisfies Minecraft " + mc
                            + " on Android ABI " + androidAbi + ".");
        }
        report(listener, "Runtime", "Preparing Java " + runtimeVersion + " for installer");
        File runtimeHome = JavaRuntimeManager.findRuntimeHome(app, runtimeVersion);

        if (runtimeHome == null) {
            runtimeHome = JavaRuntimeManager.installRuntime(app, runtimeVersion);
        }

        if (loader == Loader.OPTIFINE) {
            installerUrl = resolveOptiFineDownloadUrl(installerUrl);
        }

        report(listener, "Download", "Downloading " + loader + " installer " + fullVersion);
        downloadInstaller(installerUrl, installerJar, listener);

        report(listener, "Installation", "Running official " + loader + " client installer");
        runInstallerProcess(
                app,
                runtimeHome,
                installerJar,
                gameDirectory,
                loader,
                fullVersion,
                requiredJava,
                listener
        );

        report(listener, "Profile", "Checking generated " + loader + " profile");
        Profile profile = findInstalledProfile(
                versionsDirectory,
                librariesDirectory,
                previousProfiles,
                loader,
                mc,
                modLoader
        );

        if (profile == null) {
            throw new IOException(
                    loader + " installer completed, but its version profile "
                            + "could not be found under " + versionsDirectory.getAbsolutePath());
        }

        String instanceName = saveInstance(
                app,
                loader,
                mc,
                modLoader,
                profile
        );

        report(listener, "Complete", loader + " installed. Instance selected: " + instanceName);

        return new InstallResult(
                instanceName,
                profile.id,
                mc,
                modLoader,
                profile.jsonFile,
                installerJar
        );
    }

    private static void runInstallerProcess(
            Context context,
            File runtimeHome,
            File installerJar,
            File gameDirectory,
            Loader loader,
            String loaderVersion,
            int requiredJava,
            ProgressListener listener) throws Exception {

        String mainClass;
        StringBuilder classPath = new StringBuilder(installerJar.getAbsolutePath());
        try (JarFile jar = new JarFile(installerJar)) {
            Manifest manifest = jar.getManifest();
            if (manifest == null) throw new IOException("Installer JAR has no manifest.");
            Attributes attributes = manifest.getMainAttributes();
            mainClass = attributes.getValue(Attributes.Name.MAIN_CLASS);
            if (mainClass == null || mainClass.trim().isEmpty()) {
                throw new IOException("Installer JAR manifest does not declare Main-Class.");
            }
            String dependencies = attributes.getValue(Attributes.Name.CLASS_PATH);
            if (dependencies != null) {
                for (String entry : dependencies.trim().split("\\s+")) {
                    if (entry.isEmpty()) continue;
                    File dependency = new File(installerJar.getParentFile(), entry);
                    if (dependency.isFile() && dependency.length() > 0L) {
                        if (classPath.length() > 0) classPath.append(File.pathSeparator);
                        classPath.append(dependency.getAbsolutePath());
                    } else {
                        Log.w(TAG, "Optional manifest classpath entry is not cached: "
                                + dependency.getAbsolutePath());
                    }
                }
            }
        }

        File tempDirectory = new File(context.getCacheDir(), "sj-forge-installer-tmp");
        ensureDirectory(tempDirectory);

        File cache = context.getCacheDir();
        File pidFile = new File(cache, "sj-forge-installer.pid");
        File finishedFile = new File(cache, "sj-forge-installer-finished");
        File successFile = new File(cache, "sj-forge-installer-success");
        File agentErrorFile = new File(cache, "sj-forge-installer-agent-error.txt");
        File errorFile = new File(cache, "sj-forge-installer-error.txt");
        pidFile.delete();
        finishedFile.delete();
        successFile.delete();
        agentErrorFile.delete();
        errorFile.delete();

        Intent intent = new Intent(context, InstallerService.class);
        intent.setAction(InstallerService.ACTION_INSTALL);
        intent.putExtra(InstallerService.EXTRA_RUNTIME_HOME, runtimeHome.getAbsolutePath());
        intent.putExtra(InstallerService.EXTRA_JAVA_MAJOR, requiredJava);
        intent.putExtra(InstallerService.EXTRA_MAIN, mainClass.trim());
        intent.putExtra(InstallerService.EXTRA_CLASSPATH, classPath.toString());
        intent.putExtra(InstallerService.EXTRA_GAME_DIR, gameDirectory.getAbsolutePath());
        intent.putExtra(InstallerService.EXTRA_TEMP_DIR, tempDirectory.getAbsolutePath());
        intent.putExtra(InstallerService.EXTRA_LOADER,
                loader == Loader.FORGE ? "Forge"
                        : loader == Loader.NEOFORGE ? "NeoForge" : "OptiFine");
        intent.putExtra(InstallerService.EXTRA_VERSION, loaderVersion);

        report(listener, "Installation",
                "Opening Mojo-compatible AWT installer controls.");
        try {
            File awtReady = new File(context.getCacheDir(), "sj-awt-ui-ready");
            awtReady.delete();
            Intent awtIntent = new Intent(context, InstallerAwtActivity.class);
            awtIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            awtIntent.putExtra(InstallerService.EXTRA_LOADER, intent.getStringExtra(InstallerService.EXTRA_LOADER));
            awtIntent.putExtra(InstallerService.EXTRA_VERSION, loaderVersion);
            context.startActivity(awtIntent);

            // The Android VM must load libsjawt first. The installer JVM's
            // second JNI_OnLoad then registers as runtimeVM, matching Mojo's
            // two-VM bridge arrangement.
            long awtDeadline = SystemClock.elapsedRealtime() + 10000L;
            while (!awtReady.isFile() && SystemClock.elapsedRealtime() < awtDeadline) {
                SystemClock.sleep(50L);
            }
            if (!awtReady.isFile()) {
                throw new IOException("AWT controls did not initialize. The installer JVM was not started.");
            }

            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Exception error) {
            throw new IOException("Could not start the isolated installer service: "
                    + error.getMessage(), error);
        }

        long deadline = SystemClock.elapsedRealtime()
                + TimeUnit.MINUTES.toMillis(INSTALL_TIMEOUT_MINUTES);
        boolean serviceStarted = false;
        long serviceStartDeadline = SystemClock.elapsedRealtime() + 15000L;

        while (SystemClock.elapsedRealtime() < deadline) {
            boolean processAlive = isInstallerProcessAlive(context);
            if (pidFile.isFile() || processAlive) serviceStarted = true;

            if (agentErrorFile.isFile()) {
                throw new IOException("Installer reported an error: "
                        + readText(agentErrorFile).trim());
            }

            if (errorFile.isFile()) {
                String details = readText(errorFile).trim();
                throw new IOException("Installer service failed: " + details);
            }

            if (successFile.isFile() || finishedFile.isFile()
                    || (serviceStarted && !processAlive)) {
                break;
            }

            if (!serviceStarted
                    && SystemClock.elapsedRealtime() >= serviceStartDeadline) {
                throw new IOException("Android did not start the isolated Forge installer service.");
            }

            report(listener, "Installation",
                    loader + " installer is running in its isolated Android process.");
            SystemClock.sleep(1000L);
        }

        if (SystemClock.elapsedRealtime() >= deadline) {
            throw new IOException(loaderTimeoutMessage());
        }

        if (agentErrorFile.isFile()) {
            throw new IOException("Installer reported an error: "
                    + readText(agentErrorFile).trim());
        }
        if (errorFile.isFile()) {
            throw new IOException("Installer service failed: " + readText(errorFile));
        }
        if (!successFile.isFile() && !finishedFile.isFile()) {
            throw new IOException("Installer process ended without a success marker.");
        }

        // The installer agent writes success only after the installer displays
        // its completion dialog. The generated profile is checked separately.
        report(listener, "Profile", "Checking generated loader profile...");
    }

    private static boolean isInstallerProcessAlive(Context context) {
        File pidFile = new File(context.getCacheDir(), "sj-forge-installer.pid");
        if (pidFile.isFile()) {
            try {
                String value = readText(pidFile).trim();
                int pid = Integer.parseInt(value);
                if (pid > 0 && new File("/proc/" + pid).exists()) return true;
            } catch (Exception ignored) {
                // Fall back to Android's process list.
            }
        }

        ActivityManager manager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return false;
        List<ActivityManager.RunningAppProcessInfo> processes =
                manager.getRunningAppProcesses();
        if (processes == null) return false;
        String expected = context.getPackageName() + ":forgeinstaller";
        for (ActivityManager.RunningAppProcessInfo process : processes) {
            if (expected.equals(process.processName)) return true;
        }
        return false;
    }

    private static String loaderTimeoutMessage() {
        return "Installer did not finish within "
                + INSTALL_TIMEOUT_MINUTES + " minutes.";
    }

    /**
     * Prepare the vanilla client, libraries and assets before a loader profile
     * is registered. Fabric-family installers use this same preparation path.
     */
    public static synchronized void prepareBaseMinecraft(
            Context context,
            String minecraftVersion,
            ProgressListener listener) throws Exception {
        if (context == null) throw new IllegalArgumentException("Context is null.");
        ensureBaseMinecraftInstalled(
                context.getApplicationContext(), minecraftVersion, listener);
    }

    private static void ensureBaseMinecraftInstalled(
            Context context,
            String minecraftVersion,
            ProgressListener listener) throws Exception {
        if (minecraftVersion == null
                || !minecraftVersion.matches("[A-Za-z0-9._-]+")
                || ".".equals(minecraftVersion)
                || "..".equals(minecraftVersion)) {
            throw new IOException("Invalid Minecraft version ID: " + minecraftVersion);
        }

        File gameDirectory = new File(context.getFilesDir(), ".minecraft");
        File versionsDirectory = new File(gameDirectory, "versions");
        File librariesDirectory = new File(gameDirectory, "libraries");
        File assetsDirectory = new File(gameDirectory, "assets");
        File versionJson = new File(new File(versionsDirectory, minecraftVersion),
                minecraftVersion + ".json");

        // Check the exact directories used by the installer before downloading
        // anything. A successful mkdir alone does not prove that files can be
        // read back or atomically written by this app process.
        verifyStorageDirectory(gameDirectory);
        verifyStorageDirectory(versionsDirectory);
        verifyStorageDirectory(librariesDirectory);
        verifyStorageDirectory(assetsDirectory);

        JSONObject metadata = null;
        if (versionJson.isFile() && versionJson.length() > 0L) {
            try {
                JSONObject cached = MinecraftVersionManager.readVersionMetadata(versionJson);
                if (minecraftVersion.equals(cached.optString("id", ""))) {
                    metadata = cached;
                } else {
                    Log.w(TAG, "Cached base version JSON ID does not match " + minecraftVersion);
                }
            } catch (Exception invalidCache) {
                Log.w(TAG, "Cached base version JSON is invalid; downloading fresh metadata",
                        invalidCache);
            }
        }

        if (metadata == null) {
            report(listener, "Minecraft", "Downloading Minecraft " + minecraftVersion + " metadata");
            JSONObject manifest = new JSONObject(downloadText(
                    "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"));
            JSONArray versions = manifest.optJSONArray("versions");
            String metadataUrl = null;
            if (versions != null) {
                for (int i = 0; i < versions.length(); i++) {
                    JSONObject item = versions.optJSONObject(i);
                    if (item != null && minecraftVersion.equals(item.optString("id", ""))) {
                        metadataUrl = item.optString("url", "");
                        break;
                    }
                }
            }
            if (metadataUrl == null || metadataUrl.trim().isEmpty()) {
                throw new IOException("Minecraft " + minecraftVersion
                        + " was not found in the official version manifest.");
            }

            metadata = new JSONObject(downloadText(metadataUrl));
            JSONObject assetIndexMetadata = metadata.optJSONObject("assetIndex");
            if (!minecraftVersion.equals(metadata.optString("id", ""))
                    || metadata.optString("mainClass", "").trim().isEmpty()
                    || assetIndexMetadata == null
                    || assetIndexMetadata.optString("id", "").trim().isEmpty()) {
                throw new IOException("Official Minecraft metadata is incomplete or invalid for "
                        + minecraftVersion + " (id, mainClass and assetIndex.id are required).");
            }

            ensureDirectory(versionJson.getParentFile());
            File temporaryJson = new File(versionJson.getAbsolutePath() + ".tmp");
            try (FileOutputStream output = new FileOutputStream(temporaryJson)) {
                output.write(metadata.toString(2).getBytes("UTF-8"));
                output.flush();
                output.getFD().sync();
            }

            try {
                Files.move(temporaryJson.toPath(), versionJson.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporaryJson.toPath(), versionJson.toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                if (temporaryJson.exists() && !temporaryJson.delete()) {
                    Log.w(TAG, "Could not remove temporary base metadata: "
                            + temporaryJson.getAbsolutePath());
                }
            }
            report(listener, "Minecraft", "Saved base version metadata " + minecraftVersion);
        }

        report(listener, "Minecraft", "Preparing base Minecraft " + minecraftVersion);
        MinecraftVersionInstaller.Result result = MinecraftVersionInstaller.install(
                context,
                metadata,
                (stage, message) -> report(listener, "Minecraft · " + stage, message));
        if (result == null || !result.success) {
            throw new IOException("Could not prepare base Minecraft " + minecraftVersion
                    + ": " + (result == null ? "no installer result" : result.message));
        }

        // Verify that all required vanilla outputs are present and readable
        // before allowing a Forge-family installer to proceed.
        File versionDirectory = new File(
                new File(gameDirectory, "versions"), minecraftVersion);
        File clientJar = new File(versionDirectory, minecraftVersion + ".jar");
        JSONObject assetIndexMetadata = metadata.optJSONObject("assetIndex");
        if (assetIndexMetadata == null
                || assetIndexMetadata.optString("id", "").trim().isEmpty()) {
            throw new IOException("Minecraft " + minecraftVersion
                    + " metadata does not declare a valid asset index.");
        }
        File assetIndex = new File(
                new File(new File(gameDirectory, "assets"), "indexes"),
                assetIndexMetadata.optString("id").trim() + ".json");

        if (!versionJson.isFile() || !versionJson.canRead()
                || !clientJar.isFile() || clientJar.length() <= 0L || !clientJar.canRead()
                || !librariesDirectory.isDirectory() || !librariesDirectory.canRead()
                || !assetIndex.isFile() || assetIndex.length() <= 0L || !assetIndex.canRead()) {
            throw new IOException("Minecraft extraction is incomplete: versions, libraries "
                    + "or assets index is missing or unreadable.");
        }

        JSONObject savedMetadata = MinecraftVersionManager.readVersionMetadata(versionJson);
        if (!minecraftVersion.equals(savedMetadata.optString("id", ""))) {
            throw new IOException("Saved Minecraft version JSON does not match " + minecraftVersion);
        }

        JSONObject savedAssetIndex = new JSONObject(readText(assetIndex));
        if (savedAssetIndex.optJSONObject("objects") == null) {
            throw new IOException("Extracted assets index JSON is incomplete: objects map is missing.");
        }

        // Confirm the directories remain writable for later profile/library updates.
        verifyStorageDirectory(versionDirectory);
        verifyStorageDirectory(librariesDirectory);
        verifyStorageDirectory(new File(gameDirectory, "assets"));
    }

    private static void verifyStorageDirectory(File directory) throws IOException {
        ensureDirectory(directory);
        if (!directory.isDirectory() || !directory.canRead() || !directory.canWrite()) {
            throw new IOException("Game directory is not readable/writable: "
                    + directory.getAbsolutePath());
        }

        File probe = null;
        try {
            probe = File.createTempFile(".sj-storage-check-", ".tmp", directory);
            try (FileOutputStream output = new FileOutputStream(probe)) {
                output.write(0x53);
                output.flush();
                output.getFD().sync();
            }
            if (!probe.isFile() || !probe.canRead() || probe.length() != 1L) {
                throw new IOException("Storage read/write verification failed: "
                        + directory.getAbsolutePath());
            }
        } finally {
            if (probe != null && probe.exists() && !probe.delete()) {
                Log.w(TAG, "Could not remove storage check file: " + probe.getAbsolutePath());
            }
        }
    }

    private static String resolveOptiFineDownloadUrl(String pageUrl) throws Exception {
        String html = downloadText(pageUrl);
        java.util.regex.Matcher spanMatcher = java.util.regex.Pattern.compile(
                "<span[^>]*id\\s*=\\s*[\"']Download[\"'][^>]*>(.*?)</span>",
                java.util.regex.Pattern.CASE_INSENSITIVE
                        | java.util.regex.Pattern.DOTALL).matcher(html);
        String href = null;
        if (spanMatcher.find()) {
            java.util.regex.Matcher anchorMatcher = java.util.regex.Pattern.compile(
                    "<a\\b([^>]*)>",
                    java.util.regex.Pattern.CASE_INSENSITIVE
            ).matcher(spanMatcher.group(1));
            while (anchorMatcher.find()) {
                String attributes = anchorMatcher.group(1);
                if (!attributes.matches("(?is).*onclick\\s*=\\s*[\"']onDownload\\(\\)[\"'].*")) {
                    continue;
                }
                java.util.regex.Matcher hrefMatcher = java.util.regex.Pattern.compile(
                        "href\\s*=\\s*[\"']([^\"']+)[\"']",
                        java.util.regex.Pattern.CASE_INSENSITIVE
                ).matcher(attributes);
                if (hrefMatcher.find()) {
                    href = hrefMatcher.group(1).trim();
                    break;
                }
            }
        }
        if (href == null || href.isEmpty()) {
            // Some mirrors already point directly to the installer JAR.
            if (pageUrl.toLowerCase(Locale.ROOT).endsWith(".jar")) return pageUrl;
            throw new IOException("Could not resolve the OptiFine installer download link.");
        }
        if (href.startsWith("https://")) return href;
        if (href.startsWith("//")) return "https:" + href;
        if (href.startsWith("/")) return "https://optifine.net" + href;
        return "https://optifine.net/" + href;
    }

    private static HttpURLConnection openHttpsConnection(
            String urlText,
            int connectTimeout,
            int readTimeout) throws Exception {
        URL current = new URL(urlText);
        if (!"https".equalsIgnoreCase(current.getProtocol())
                || current.getHost() == null
                || current.getHost().isEmpty()
                || current.getUserInfo() != null) {
            throw new IOException("Only valid HTTPS download URLs are allowed.");
        }

        for (int redirects = 0; redirects <= 5; redirects++) {
            if (!"https".equalsIgnoreCase(current.getProtocol())
                    || current.getHost() == null
                    || current.getHost().isEmpty()
                    || current.getUserInfo() != null) {
                throw new IOException("Blocked non-HTTPS or invalid redirect target.");
            }

            HttpURLConnection connection =
                    (HttpURLConnection) current.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(connectTimeout);
            connection.setReadTimeout(readTimeout);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("User-Agent", "SJLauncher/ForgeLikeInstaller");

            int status;
            try {
                status = connection.getResponseCode();
            } catch (Exception error) {
                connection.disconnect();
                throw error;
            }

            if (status == HttpURLConnection.HTTP_MOVED_PERM
                    || status == HttpURLConnection.HTTP_MOVED_TEMP
                    || status == HttpURLConnection.HTTP_SEE_OTHER
                    || status == 307 || status == 308) {
                String location = connection.getHeaderField("Location");
                connection.disconnect();
                if (location == null || location.trim().isEmpty()) {
                    throw new IOException("HTTPS redirect is missing its Location header.");
                }
                if (redirects == 5) {
                    throw new IOException("Too many HTTPS redirects.");
                }
                current = new URL(current, location.trim());
                continue;
            }

            return connection;
        }

        throw new IOException("Too many HTTPS redirects.");
    }

    private static String downloadText(String urlText) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = openHttpsConnection(urlText, 20000, 60000);
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("HTTP " + status + " while requesting " + urlText);
            }
            try (InputStream input = connection.getInputStream();
                 java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                    if (output.size() > 12 * 1024 * 1024) {
                        throw new IOException("Response is too large: " + urlText);
                    }
                }
                return output.toString("UTF-8");
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static void downloadInstaller(
            String url,
            File destination,
            ProgressListener listener) throws Exception {

        String expectedSha1 = downloadOptionalText(url + ".sha1");
        if (expectedSha1 != null) {
            expectedSha1 = expectedSha1.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
            if (!expectedSha1.matches("[0-9a-f]{40}")) {
                expectedSha1 = null;
            }
        }

        if (destination.isFile() && destination.length() > 0) {
            if (expectedSha1 == null || expectedSha1.equals(sha1(destination))) {
                report(listener, "Download", "Using cached installer " + destination.getName());
                return;
            }
            if (!destination.delete()) {
                throw new IOException("Cannot remove an invalid cached installer.");
            }
        }

        File temporary = new File(destination.getAbsolutePath() + ".part");
        HttpURLConnection connection = null;

        try {
            connection = openHttpsConnection(url, 20000, 120000);

            int response = connection.getResponseCode();
            if (response < 200 || response >= 300) {
                throw new IOException("Installer download HTTP " + response);
            }

            long total = connection.getContentLengthLong();
            long copied = 0L;

            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[32 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                    copied += count;
                    if (total > 0) {
                        report(listener, "Download",
                                "Downloaded " + copied + " / " + total + " bytes");
                    }
                }
                output.flush();
                output.getFD().sync();
            }

            if (!temporary.isFile() || temporary.length() < 1024L) {
                throw new IOException("Downloaded installer is empty or incomplete.");
            }

            if (expectedSha1 != null && !expectedSha1.equals(sha1(temporary))) {
                throw new IOException("Installer SHA-1 verification failed.");
            }

            if (destination.exists() && !destination.delete()) {
                throw new IOException("Cannot replace cached installer.");
            }
            if (!temporary.renameTo(destination)) {
                throw new IOException("Cannot finalize installer download.");
            }

        } finally {
            if (connection != null) connection.disconnect();
            if (temporary.exists()) temporary.delete();
        }
    }

    private static String downloadOptionalText(String url) {
        HttpURLConnection connection = null;
        try {
            connection = openHttpsConnection(url, 8000, 8000);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return null;
            }
            try (InputStream input = connection.getInputStream();
                 java.io.ByteArrayOutputStream output =
                         new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                return output.toString("UTF-8");
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String sha1(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) {
            result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        }
        return result.toString();
    }

    private static Profile findInstalledProfile(
            File versionsDirectory,
            File librariesDirectory,
            Set<String> previousProfiles,
            Loader loader,
            String minecraftVersion,
            String loaderVersion) throws Exception {

        File[] directories = versionsDirectory.listFiles();
        if (directories == null) return null;

        List<Profile> candidates = new ArrayList<>();
        String dependencyError = null;
        File baseClientJar = new File(
                new File(versionsDirectory, minecraftVersion),
                minecraftVersion + ".jar");

        for (File directory : directories) {
            if (!directory.isDirectory()) continue;

            File jsonFile = new File(directory, directory.getName() + ".json");
            if (!jsonFile.isFile()) continue;

            JSONObject json;
            try {
                json = new JSONObject(readText(jsonFile));
            } catch (Exception ignored) {
                continue;
            }

            // A version profile must identify itself as its directory and
            // inherit the exact vanilla version prepared for this install.
            // Do not fall back to substring matches: that can select stale or
            // unrelated profiles (for example, 1.20.1 matching 1.20.10).
            String id = json.optString("id", "").trim();
            if (id.isEmpty()
                    || id.equals(minecraftVersion)
                    || !directory.getName().equals(id)) {
                Log.w(TAG, "Skipping profile with invalid/mismatched id: "
                        + directory.getName());
                continue;
            }

            String inherited = json.optString("inheritsFrom", "").trim();
            if (!minecraftVersion.equals(inherited)) {
                Log.w(TAG, "Skipping profile " + id
                        + ": inheritsFrom does not match " + minecraftVersion);
                continue;
            }

            String mainClass = json.optString("mainClass", "").trim();
            JSONArray libraries = json.optJSONArray("libraries");
            if (mainClass.isEmpty() || libraries == null || libraries.length() == 0) {
                Log.w(TAG, "Skipping incomplete loader profile: " + id);
                continue;
            }

            String serialized = json.toString().toLowerCase(Locale.ROOT);
            String idLower = id.toLowerCase(Locale.ROOT);

            boolean loaderMatches;
            if (loader == Loader.OPTIFINE) {
                // Do not classify a profile as OptiFine merely because an
                // unrelated field or dependency happens to contain that word.
                // Require the version ID or an actual OptiFine library coordinate.
                loaderMatches = idLower.contains("optifine")
                        || hasLibraryCoordinate(libraries, "optifine", "optifine");
            } else if (loader == Loader.FORGE) {
                loaderMatches = idLower.contains("forge")
                        || serialized.contains("net.minecraftforge:forge");
            } else {
                loaderMatches = idLower.contains("neoforge")
                        || serialized.contains("net.neoforged:neoforge");
            }

            if (!loaderMatches) continue;

            // Validate every active classpath artifact before registering the
            // instance. This catches incomplete Forge/NeoForge/OptiFine installs
            // while excluding native-only classifier artifacts from the classpath.
            try {
                MinecraftClasspathBuilder.build(
                        json, librariesDirectory, baseClientJar);
            } catch (Exception missingDependency) {
                dependencyError = "Profile " + id
                        + " has missing or invalid library dependencies: "
                        + missingDependency.getMessage();
                Log.w(TAG, dependencyError);
                continue;
            }

            boolean exactLoaderVersion;
            if (loader == Loader.OPTIFINE) {
                // OptiFine's public version labels (for example HD_U_I6)
                // must match as complete tokens in the generated profile.
                // Normalizing away separators and using contains() can make
                // different OptiFine builds appear to be the same version.
                exactLoaderVersion = containsVersionToken(id, loaderVersion)
                        || containsVersionToken(serialized, loaderVersion);
            } else {
                // Match a complete version token, not a substring. For example,
                // Forge 47.2.0 must not accidentally match 47.2.01.
                exactLoaderVersion = containsVersionToken(id, loaderVersion)
                        || containsVersionToken(serialized, loaderVersion);
            }
            boolean newlyCreated = !previousProfiles.contains(directory.getName());

            candidates.add(new Profile(
                    id,
                    jsonFile,
                    newlyCreated,
                    exactLoaderVersion,
                    json
            ));
        }

        if (candidates.isEmpty()) {
            if (dependencyError != null) {
                throw new IOException(dependencyError);
            }
            return null;
        }

        java.util.Collections.sort(candidates, (a, b) -> {
            if (a.newlyCreated != b.newlyCreated) return a.newlyCreated ? -1 : 1;
            if (a.exactLoaderVersion != b.exactLoaderVersion) {
                return a.exactLoaderVersion ? -1 : 1;
            }
            return Long.compare(b.jsonFile.lastModified(), a.jsonFile.lastModified());
        });

        Profile selected = candidates.get(0);
        if (!selected.exactLoaderVersion) {
            throw new IOException(
                    "Found a " + loader + " profile for Minecraft "
                            + minecraftVersion + ", but its loader version does not "
                            + "match the requested version " + loaderVersion + ". "
                            + "The installer may have generated a stale or incompatible profile.");
        }
        return selected;
    }

    private static final class Profile {
        final String id;
        final File jsonFile;
        final boolean newlyCreated;
        final boolean exactLoaderVersion;
        final JSONObject json;

        Profile(String id, File jsonFile, boolean newlyCreated,
                boolean exactLoaderVersion, JSONObject json) {
            this.id = id;
            this.jsonFile = jsonFile;
            this.newlyCreated = newlyCreated;
            this.exactLoaderVersion = exactLoaderVersion;
            this.json = json;
        }
    }

    private static String saveInstance(
            Context context,
            Loader loader,
            String minecraftVersion,
            String loaderVersion,
            Profile profile) throws Exception {

        SharedPreferences prefs = context.getSharedPreferences(
                PREFS, Context.MODE_PRIVATE);

        String type = loader == Loader.FORGE ? "Forge"
                : loader == Loader.NEOFORGE ? "NeoForge" : "OptiFine";
        String baseName = type + " " + minecraftVersion + " - " + loaderVersion;
        String instanceName = baseName;

        String existing = prefs.getString("instance_" + instanceName, null);
        if (existing != null) {
            try {
                JSONObject old = new JSONObject(existing);
                if (!profile.id.equals(old.optString("version", ""))) {
                    int suffix = 2;
                    while (prefs.contains("instance_" + baseName + " (" + suffix + ")")) {
                        suffix++;
                    }
                    instanceName = baseName + " (" + suffix + ")";
                }
            } catch (Exception ignored) {
            }
        }

        JSONObject instance = new JSONObject();
        instance.put("name", instanceName);
        instance.put("version", profile.id);
        instance.put("instance_version", minecraftVersion);
        instance.put("base_version", minecraftVersion);
        instance.put("type", type);
        instance.put("loader_version", loaderVersion);
        instance.put("profile_json", profile.jsonFile.getCanonicalPath());

        MinecraftInstanceStore.saveJavaInstance(context, instance);

        return instanceName;
    }

    private static Set<String> listVersionIds(File versionsDirectory) {
        Set<String> ids = new HashSet<>();
        File[] directories = versionsDirectory.listFiles();
        if (directories != null) {
            for (File directory : directories) {
                if (directory.isDirectory()) ids.add(directory.getName());
            }
        }
        return ids;
    }

    private static String readText(File file) throws Exception {
        try (InputStream input = new FileInputStream(file);
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toString("UTF-8");
        }
    }

    private static void ensureDirectory(File directory) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Cannot create directory: " + directory.getAbsolutePath());
        }
    }

    private static void addLibraryPath(StringBuilder builder, File directory) {
        if (directory == null || !directory.isDirectory()) return;
        if (builder.length() > 0) builder.append(File.pathSeparator);
        builder.append(directory.getAbsolutePath());
    }

    private static boolean hasLibraryCoordinate(
            JSONArray libraries, String expectedGroup, String expectedArtifact) {
        if (libraries == null) return false;

        for (int i = 0; i < libraries.length(); i++) {
            JSONObject library = libraries.optJSONObject(i);
            if (library == null) continue;

            String name = library.optString("name", "").trim();
            String[] parts = name.split(":", -1);
            if (parts.length < 2) continue;

            if (expectedGroup.equalsIgnoreCase(parts[0])
                    && expectedArtifact.equalsIgnoreCase(parts[1])) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsVersionToken(String value, String version) {
        if (value == null || version == null || version.trim().isEmpty()) {
            return false;
        }

        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "(?<![A-Za-z0-9])" + java.util.regex.Pattern.quote(version.trim())
                        + "(?![A-Za-z0-9])",
                java.util.regex.Pattern.CASE_INSENSITIVE
        );
        return pattern.matcher(value).find();
    }

    private static String normalizeToken(String value) {
        return value == null ? ""
                : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static void report(ProgressListener listener, String stage, String message) {
        if (listener != null) listener.onProgress(stage, message);
    }
}

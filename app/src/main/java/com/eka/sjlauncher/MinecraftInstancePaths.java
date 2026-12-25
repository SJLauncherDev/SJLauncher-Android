package com.eka.sjlauncher;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class MinecraftInstancePaths {

    private MinecraftInstancePaths() {
    }

    public static final class Paths {
        public File gameDirectory;
        public File versionsDirectory;
        public File versionDirectory;
        public File versionJson;
        public File clientJar;
        public File librariesDirectory;
        public File assetsDirectory;
        public File nativesDirectory;

        public final List<String> errors = new ArrayList<>();

        public boolean isValid() {
            return errors.isEmpty();
        }

        public String getReport() {
            StringBuilder report = new StringBuilder();
            report.append("Minecraft Instance Paths\n\n");
            append(report, "Game directory", gameDirectory);
            append(report, "Version JSON", versionJson);
            append(report, "Client JAR", clientJar);
            append(report, "Libraries", librariesDirectory);
            append(report, "Assets", assetsDirectory);
            append(report, "Natives", nativesDirectory);

            if (!errors.isEmpty()) {
                report.append("\nProblems:\n");
                for (String error : errors) {
                    report.append("- ").append(error).append('\n');
                }
            }
            return report.toString();
        }

        private static void append(StringBuilder report, String label, File file) {
            report.append(label).append(": ")
                    .append(file == null ? "Not set" : file.getAbsolutePath())
                    .append('\n');
        }
    }

    /**
     * Resolves the game directory recorded by an instance.
     *
     * Older instances without game_directory_path continue to use the
     * launcher's historical .minecraft directory. A stored path is accepted
     * only when its canonical location remains inside this app's files dir.
     */
    public static File resolveGameDirectory(
            Context context,
            JSONObject instance) throws IOException {

        if (context == null) {
            throw new IOException("Application context is missing.");
        }

        File filesRoot = context.getFilesDir().getCanonicalFile();
        String storedPath = instance == null
                ? ""
                : instance.optString("game_directory_path", "").trim();

        File requested = storedPath.isEmpty()
                ? new File(filesRoot, ".minecraft")
                : new File(storedPath);

        File canonical = requested.getCanonicalFile();
        String rootPath = filesRoot.getPath();
        String candidatePath = canonical.getPath();

        if (candidatePath.equals(rootPath)
                || !candidatePath.startsWith(rootPath + File.separator)) {
            throw new IOException(
                    "Instance game directory is outside app-private storage: "
                            + candidatePath);
        }

        return canonical;
    }

    /**
     * Resolves and validates a profile JSON using the selected instance's
     * version/profile ID. The supplied profile_json must point to the exact
     * expected file under this instance's versions directory.
     */
    public static File resolveProfileJson(
            File gameDirectory,
            JSONObject instance) throws IOException {

        if (gameDirectory == null || instance == null) {
            throw new IOException("Instance or game directory is missing.");
        }

        String profileId = instance.optString("version", "").trim();
        if (profileId.isEmpty()) {
            profileId = instance.optString("instance_version", "").trim();
        }

        if (profileId.isEmpty()
                || profileId.contains("/")
                || profileId.contains("\\")
                || ".".equals(profileId)
                || "..".equals(profileId)) {
            throw new IOException("Instance profile/version ID is invalid.");
        }

        File versionsRoot = new File(gameDirectory, "versions").getCanonicalFile();
        File expected = new File(
                new File(versionsRoot, profileId),
                profileId + ".json").getCanonicalFile();

        String rootPath = versionsRoot.getPath();
        if (!expected.getPath().startsWith(rootPath + File.separator)) {
            throw new IOException("Resolved profile path escapes versions directory.");
        }

        String storedPath = instance.optString("profile_json", "").trim();
        File actual = storedPath.isEmpty()
                ? expected
                : new File(storedPath).getCanonicalFile();

        if (!expected.equals(actual)) {
            throw new IOException(
                    "Instance profile_json does not match its profile ID. Expected: "
                            + expected.getAbsolutePath()
                            + " but found: " + actual.getAbsolutePath());
        }

        if (!actual.isFile() || !actual.canRead()) {
            throw new IOException(
                    "Instance profile JSON is missing or unreadable: "
                            + actual.getAbsolutePath());
        }

        return actual;
    }

    /**
     * Resolves all standard Minecraft paths for the selected instance.
     */
    public static Paths resolve(
            Context context,
            JSONObject instance,
            String versionId) throws IOException {
        return resolve(resolveGameDirectory(context, instance), versionId);
    }

    /**
     * Resolves the standard Minecraft directory layout.
     *
     * gameDirectory must be the selected instance's actual game directory,
     * not an assumed storage location.
     */
    public static Paths resolve(File gameDirectory, String versionId) {
        Paths paths = new Paths();
        paths.gameDirectory = gameDirectory;

        if (gameDirectory == null || !gameDirectory.isDirectory()) {
            paths.errors.add("Game directory does not exist.");
            return paths;
        }

        if (versionId == null || versionId.trim().isEmpty()) {
            paths.errors.add("Minecraft version ID is missing.");
            return paths;
        }

        versionId = versionId.trim();
        if (versionId.contains("/")
                || versionId.contains("\\")
                || versionId.equals(".")
                || versionId.equals("..")) {
            paths.errors.add("Invalid Minecraft version ID.");
            return paths;
        }

        paths.versionsDirectory = new File(gameDirectory, "versions");
        paths.versionDirectory = new File(paths.versionsDirectory, versionId);
        paths.versionJson = new File(
                paths.versionDirectory, versionId + ".json");
        paths.clientJar = new File(
                paths.versionDirectory, versionId + ".jar");
        paths.librariesDirectory = new File(gameDirectory, "libraries");
        paths.assetsDirectory = new File(gameDirectory, "assets");
        paths.nativesDirectory = new File(
                new File(gameDirectory, "sj_natives"), versionId);

        checkFile(paths.versionJson, "Version JSON is missing.", paths.errors);
        checkFile(paths.clientJar, "Minecraft client JAR is missing.", paths.errors);
        checkDirectory(
                paths.librariesDirectory,
                "Libraries directory is missing.",
                paths.errors);
        checkDirectory(
                paths.assetsDirectory,
                "Assets directory is missing.",
                paths.errors);

        // Native libraries are extracted during launch preparation.
        // Their absence must not invalidate an otherwise complete profile.

        return paths;
    }

    private static void checkFile(
            File file,
            String message,
            List<String> errors) {
        if (file == null || !file.isFile() || !file.canRead()) {
            errors.add(message);
        }
    }

    private static void checkDirectory(
            File directory,
            String message,
            List<String> errors) {
        if (directory == null || !directory.isDirectory() || !directory.canRead()) {
            errors.add(message);
        }
    }
}

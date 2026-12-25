package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MinecraftLaunchConfigFactory {

    private static final String PREFS_NAME = "SJLauncher";
    private static final String LAUNCHER_VERSION = "1.0";

    private MinecraftLaunchConfigFactory() {
    }

    public static SJLaunchEngine.Config create(
            Context context,
            File runtimeHome,
            File versionJson,
            File versionsDirectory,
            File gameDirectory,
            File librariesDirectory,
            File clientJar,
            File nativesDirectory,
            File assetsDirectory,
            String assetsIndex,
            String username,
            String versionName,
            int maxMemoryMb) throws Exception {

        if (context == null) {
            throw new IllegalArgumentException(
                    "Context is required.");
        }

        requireFile(versionJson, "Version JSON");
        requireFile(clientJar, "Minecraft client JAR");

        requireDirectory(gameDirectory, "Game directory");
        requireDirectory(librariesDirectory, "Libraries directory");
        requireDirectory(nativesDirectory, "Natives directory");

        if (assetsDirectory != null
                && !assetsDirectory.isDirectory()
                && !assetsDirectory.mkdirs()) {
            throw new IllegalStateException(
                    "Could not create assets directory: "
                            + assetsDirectory.getAbsolutePath());
        }

        // Resolve inherited profiles (Forge/NeoForge/OptiFine) before reading
        // mainClass, libraries and JVM/game arguments. A raw child JSON may
        // intentionally omit all of these and inherit them from its parent.
        JSONObject metadata = MinecraftVersionMetadataResolver.resolve(
                versionJson, versionsDirectory);

        String mainClass = metadata.optString(
                "mainClass", "").trim();

        if (mainClass.isEmpty()) {
            throw new IllegalStateException(
                    "mainClass is missing from version metadata.");
        }

        SharedPreferences prefs =
                context.getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE);

        if (runtimeHome == null || !runtimeHome.isDirectory()) {
            throw new IllegalStateException(
                    "Selected Java runtime directory is missing: "
                            + runtimeHome);
        }

        File javaExecutable =
                JavaRuntimeManager.findJavaExecutable(runtimeHome);

        File jvmLibrary =
                JavaRuntimeManager.findJvmLibrary(runtimeHome);

        if (javaExecutable == null || !javaExecutable.isFile()) {
            throw new IllegalStateException(
                    "Java executable not found in "
                            + runtimeHome.getAbsolutePath());
        }

        if (jvmLibrary == null || !jvmLibrary.isFile()) {
            throw new IllegalStateException(
                    "libjvm.so not found in "
                            + runtimeHome.getAbsolutePath());
        }

        String classPath = MinecraftClasspathBuilder.build(
                metadata,
                librariesDirectory,
                clientJar);

        if (classPath == null || classPath.trim().isEmpty()) {
            throw new IllegalStateException(
                    "Minecraft classpath is empty.");
        }

        AuthData authData = resolveAuthData(
                context,
                prefs,
                username
        );

        String playerName = authData.username;

        String resolvedVersion =
                versionName == null || versionName.trim().isEmpty()
                        ? metadata.optString("id", "unknown")
                        : versionName.trim();

        int memoryMb = Math.max(512, maxMemoryMb);

        String versionType =
                metadata.optString("type", "release");

        Map<String, String> placeholders =
                buildPlaceholders(
                        playerName,
                        resolvedVersion,
                        versionType,
                        gameDirectory,
                        assetsDirectory,
                        assetsIndex,
                        nativesDirectory,
                        classPath,
                        authData);

        SJLaunchEngine.Config config =
                new SJLaunchEngine.Config();

        config.runtimeHome = runtimeHome;
        config.gameDirectory = gameDirectory;
        config.nativesDirectory = nativesDirectory;

        config.mainClass = mainClass;
        config.classPath = classPath;
        config.username = playerName;
        config.version = resolvedVersion;

        config.accessToken = authData.accessToken;
        config.maxMemoryMb = memoryMb;
        config.offline = authData.offline;

        /*
         * Read JVM arguments from Mojang version metadata.
         * SJLaunchEngine adds the core JVM arguments separately.
         */
        config.jvmArguments = buildIntegratedJvmArguments(
                metadata,
                playerName,
                resolvedVersion,
                versionType,
                gameDirectory,
                assetsDirectory,
                nativesDirectory,
                clientJar,
                assetsIndex,
                classPath,
                memoryMb,
                authData);

        /*
         * Keep the existing SJ Launcher game argument builder.
         */
        Map<String, Boolean> launcherFeatures =
                MinecraftGameArgs.defaultFeatures();
        config.gameArguments = MinecraftGameArgs.build(
                metadata,
                placeholders,
                launcherFeatures);

        if (config.gameArguments == null) {
            throw new IllegalStateException(
                    "MinecraftGameArgs returned null.");
        }

        return config;
    }

    private static List<String> buildIntegratedJvmArguments(
            JSONObject metadata,
            String username,
            String versionName,
            String versionType,
            File gameDirectory,
            File assetsDirectory,
            File nativesDirectory,
            File clientJar,
            String assetsIndex,
            String classPath,
            int memoryMb,
            AuthData authData) {

        MinecraftLaunchArgumentsBuilder.Config argsConfig =
                new MinecraftLaunchArgumentsBuilder.Config();

        argsConfig.username = authData.username;
        argsConfig.uuid = authData.uuid;
        argsConfig.accessToken = authData.accessToken;
        argsConfig.clientId = authData.clientId;
        argsConfig.xuid = authData.xuid;
        argsConfig.userType = authData.userType;

        argsConfig.versionName = versionName;
        argsConfig.versionType = versionType;

        argsConfig.gameDirectory = gameDirectory;
        argsConfig.assetsDirectory = assetsDirectory;
        argsConfig.nativesDirectory = nativesDirectory;
        argsConfig.clientJar = clientJar;

        argsConfig.assetsIndex =
                assetsIndex == null ? "" : assetsIndex;

        argsConfig.classPath = classPath;
        argsConfig.maxMemoryMb = memoryMb;

        List<String> metadataArguments =
                MinecraftLaunchArgumentsBuilder.buildJvmArguments(
                        metadata,
                        argsConfig);

        List<String> result = filterLauncherManagedArguments(
                metadataArguments);

        if (authData.javaAgentArgument != null
                && !authData.javaAgentArgument.trim().isEmpty()) {
            result.add(authData.javaAgentArgument);
        }

        return result;
    }

    /*
     * The native launcher receives the classpath separately
     * through SJLaunchEngine's -Djava.class.path argument.
     *
     * Therefore remove metadata classpath options and their
     * following values to prevent duplicate/conflicting classpaths.
     */
    private static List<String> filterLauncherManagedArguments(
            List<String> source) {

        List<String> result = new ArrayList<>();

        if (source == null || source.isEmpty()) {
            addLauncherProperties(result);
            return result;
        }

        boolean skipNext = false;

        for (String argument : source) {

            if (argument == null || argument.trim().isEmpty()) {
                continue;
            }

            String value = argument.trim();

            if (skipNext) {
                skipNext = false;
                continue;
            }

            if ("-cp".equals(value)
                    || "-classpath".equals(value)
                    || "--class-path".equals(value)) {
                skipNext = true;
                continue;
            }

            if (value.startsWith("--class-path=")
                    || value.startsWith("-Djava.class.path=")
                    || value.startsWith("-Djava.library.path=")
                    || value.startsWith("-Djava.io.tmpdir=")
                    || value.startsWith("-Duser.home=")
                    || value.startsWith("-Djava.awt.headless=")
                    || value.startsWith("-Xms")
                    || value.startsWith("-Xmx")) {
                continue;
            }

            result.add(value);
        }

        addLauncherProperties(result);

        return result;
    }

    private static void addLauncherProperties(
            List<String> arguments) {

        arguments.add("-Dfile.encoding=UTF-8");
        arguments.add("-Dminecraft.launcher.brand=SJLauncher");
        arguments.add(
                "-Dminecraft.launcher.version="
                        + LAUNCHER_VERSION);
    }


    private static AuthData resolveAuthData(
            Context context,
            SharedPreferences prefs,
            String fallbackUsername) throws Exception {

        String type = normalizeAccountType(prefs.getString(
                "selected_account_type",
                "offline"
        ));

        String selectedName = prefs.getString(
                "selected_account_name",
                ""
        );

        if (type == null || type.trim().isEmpty()
                || "offline".equalsIgnoreCase(type)) {
            String name = prefs.getString(
                    "offline_username",
                    fallbackUsername == null ? "" : fallbackUsername
            );

            if (name == null || name.trim().isEmpty()) {
                throw new IllegalStateException(
                        "Offline player name is missing."
                );
            }

            name = name.trim();
            String uuid = UUID.nameUUIDFromBytes(
                    ("OfflinePlayer:" + name)
                            .getBytes(StandardCharsets.UTF_8)
            ).toString();

            return new AuthData(
                    name,
                    uuid,
                    "",
                    "",
                    "",
                    "legacy",
                    "{}",
                    true,
                    null
            );
        }

        JSONArray accounts;
        try {
            accounts = new JSONArray(
                    prefs.getString("accounts", "[]")
            );
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Saved account list is invalid.",
                    e
            );
        }

        for (int i = 0; i < accounts.length(); i++) {
            JSONObject account = accounts.optJSONObject(i);
            if (account == null) {
                continue;
            }

            String accountType = normalizeAccountType(account.optString("type", ""));
            String accountName = account.optString(
                    "name",
                    account.optString("microsoft_username", "")
            );

            if (!type.equalsIgnoreCase(accountType)
                    || !selectedName.equalsIgnoreCase(accountName)) {
                continue;
            }

            if ("microsoft".equalsIgnoreCase(type)) {
                String minecraftName = account.optString(
                        "minecraft_username",
                        ""
                );
                String uuid = account.optString(
                        "minecraft_uuid",
                        ""
                );

                if (minecraftName.trim().isEmpty()
                        || uuid.trim().isEmpty()) {
                    throw new IllegalStateException(
                            "Microsoft account has no Minecraft Java profile."
                    );
                }

                String token = SecureTokenStore.get(context, uuid);
                if (token == null || token.trim().isEmpty()) {
                    throw new IllegalStateException(
                            "Microsoft Minecraft token is unavailable. Sign in again."
                    );
                }

                return new AuthData(
                        minecraftName,
                        uuid.replace("-", ""),
                        token,
                        "ba5dd672-17d9-4e41-992f-d0a6c8d9d869",
                        account.optString("minecraft_xuid", ""),
                        "msa",
                        "{}",
                        false,
                        null
                );
            }

            if ("elyby".equals(type)) {
                String name = account.optString("name", "");
                String uuid = account.optString("uuid", "");
                if (name.trim().isEmpty()
                        || uuid.trim().isEmpty()) {
                    throw new IllegalStateException(
                            "Ely.by account data is incomplete. Sign in again."
                    );
                }

                String token = SecureTokenStore.get(context, uuid);
                if (token == null || token.trim().isEmpty()) {
                    // Migrate tokens saved by older SJ Launcher builds.
                    token = account.optString("accessToken", "");
                    if (token != null && !token.trim().isEmpty()) {
                        SecureTokenStore.save(context, uuid, token);
                        account.remove("accessToken");
                        prefs.edit()
                                .putString("accounts", accounts.toString())
                                .apply();
                    }
                }

                if (token == null || token.trim().isEmpty()) {
                    throw new IllegalStateException(
                            "Ely.by token is unavailable. Sign in again."
                    );
                }

                File authlib = new File(
                        new File(
                                new File(context.getFilesDir(), "components"),
                                "auth_libs"
                        ),
                        "authlib-injector.jar"
                );

                if (!authlib.isFile()) {
                    authlib = new File(
                            new File(
                                    new File(context.getFilesDir(), "components"),
                                    "auth_libs"
                            ),
                            "nide8auth.jar"
                    );
                }

                if (!authlib.isFile() || !authlib.canRead()) {
                    throw new IllegalStateException(
                            "Authlib Injector is missing. Install launcher components again."
                    );
                }

                String javaAgent = "-javaagent:"
                        + authlib.getAbsolutePath()
                        + "=https://authserver.ely.by";

                return new AuthData(
                        name,
                        uuid.replace("-", ""),
                        token,
                        "",
                        "",
                        "mojang",
                        "{}",
                        false,
                        javaAgent
                );
            }
        }

        throw new IllegalStateException(
                "Selected " + type + " account was not found. Select the account again."
        );
    }

    private static String normalizeAccountType(String value) {
        if (value == null) return "offline";
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT)
                .replace(".", "").replace("_", "").replace("-", "");
        if ("elyby".equals(normalized)) return "elyby";
        if ("microsoft".equals(normalized) || "msa".equals(normalized)) return "microsoft";
        if ("offline".equals(normalized) || "local".equals(normalized)) return "offline";
        return normalized;
    }

    private static final class AuthData {
        final String username;
        final String uuid;
        final String accessToken;
        final String clientId;
        final String xuid;
        final String userType;
        final String userProperties;
        final boolean offline;
        final String javaAgentArgument;

        AuthData(
                String username,
                String uuid,
                String accessToken,
                String clientId,
                String xuid,
                String userType,
                String userProperties,
                boolean offline,
                String javaAgentArgument) {
            this.username = username;
            this.uuid = uuid;
            this.accessToken = accessToken;
            this.clientId = clientId;
            this.xuid = xuid;
            this.userType = userType;
            this.userProperties = userProperties;
            this.offline = offline;
            this.javaAgentArgument = javaAgentArgument;
        }
    }

    private static void requireFile(
            File file,
            String label) throws Exception {

        if (file == null || !file.isFile()) {
            throw new IllegalStateException(
                    label + " not found: " + file);
        }
    }

    private static void requireDirectory(
            File directory,
            String label) throws Exception {

        if (directory == null) {
            throw new IllegalStateException(
                    label + " is null.");
        }

        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IllegalStateException(
                    "Could not create " + label + ": "
                            + directory.getAbsolutePath());
        }
    }

    private static JSONObject readJson(File file)
            throws Exception {

        StringBuilder content = new StringBuilder();

        try (BufferedReader reader =
                     new BufferedReader(
                             new InputStreamReader(
                                     new FileInputStream(file),
                                     StandardCharsets.UTF_8))) {

            String line;

            while ((line = reader.readLine()) != null) {
                content.append(line).append('\n');
            }
        }

        return new JSONObject(content.toString());
    }

    private static Map<String, String> buildPlaceholders(
            String username,
            String versionName,
            String versionType,
            File gameDirectory,
            File assetsDirectory,
            String assetsIndex,
            File nativesDirectory,
            String classPath,
            AuthData authData) {

        Map<String, String> placeholders = new HashMap<>();

        placeholders.put("auth_player_name", username);
        placeholders.put("version_name", versionName);
        placeholders.put("version_type", versionType);

        placeholders.put(
                "game_directory",
                gameDirectory.getAbsolutePath());

        placeholders.put(
                "assets_root",
                assetsDirectory == null
                        ? ""
                        : assetsDirectory.getAbsolutePath());

        placeholders.put(
                "assets_index_name",
                assetsIndex == null ? "" : assetsIndex);

        placeholders.put("auth_uuid", authData.uuid);
        placeholders.put("auth_access_token", authData.accessToken);
        placeholders.put("user_type", authData.userType);
        placeholders.put("user_properties", authData.userProperties);

        placeholders.put("clientid", authData.clientId);
        placeholders.put("auth_xuid", authData.xuid);

        placeholders.put(
                "classpath",
                classPath == null ? "" : classPath);

        placeholders.put(
                "natives_directory",
                nativesDirectory.getAbsolutePath());

        placeholders.put("launcher_name", "SJLauncher");
        placeholders.put(
                "launcher_version",
                LAUNCHER_VERSION);

        return placeholders;
    }
}

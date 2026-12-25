package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Iterator;
import java.util.regex.Pattern;

public final class MinecraftLaunchArgumentsBuilder {

    private MinecraftLaunchArgumentsBuilder() {
    }

    public static final class Config {
        public String username = "Player";
        public String uuid = "00000000-0000-0000-0000-000000000000";
        public String accessToken = "";
        public String clientId = "";
        public String xuid = "";
        public String userType = "legacy";
        public String versionName = "";
        public String versionType = "release";

        public File gameDirectory;
        public File assetsDirectory;
        public File nativesDirectory;
        public File clientJar;

        public String assetsIndex = "";
        public String classPath = "";

        public int width = 854;
        public int height = 480;
        public int maxMemoryMb = 1024;

        public boolean demo;
        public boolean hasCustomResolution;
        public boolean isQuickPlaySingleplayer;
        public boolean isQuickPlayMultiplayer;
        public boolean isQuickPlayRealms;
    }

    public static List<String> buildGameArguments(
            JSONObject metadata,
            Config config) {

        validateInputs(metadata, config);

        List<String> result = new ArrayList<>();
        Map<String, String> placeholders =
                createPlaceholders(config);

        JSONObject arguments =
                metadata.optJSONObject("arguments");

        if (arguments != null) {
            appendArguments(
                    result,
                    arguments.optJSONArray("game"),
                    placeholders,
                    config
            );
        } else {
            String legacyArguments =
                    metadata.optString("minecraftArguments", "");

            if (!legacyArguments.trim().isEmpty()) {
                appendLegacyArguments(
                        result,
                        legacyArguments,
                        placeholders
                );
            }
        }

        return result;
    }

    public static List<String> buildJvmArguments(
            JSONObject metadata,
            Config config) {

        validateInputs(metadata, config);

        List<String> result = new ArrayList<>();
        Map<String, String> placeholders =
                createPlaceholders(config);

        JSONObject arguments =
                metadata.optJSONObject("arguments");

        if (arguments != null) {
            appendArguments(
                    result,
                    arguments.optJSONArray("jvm"),
                    placeholders,
                    config
            );
        }

        return result;
    }

    private static void validateInputs(
            JSONObject metadata,
            Config config) {

        if (metadata == null) {
            throw new IllegalArgumentException(
                    "Version metadata is missing.");
        }

        if (config == null) {
            throw new IllegalArgumentException(
                    "Launch configuration is missing.");
        }
    }

    private static Map<String, String> createPlaceholders(
            Config config) {

        Map<String, String> values = new HashMap<>();

        put(values, "auth_player_name", config.username);
        put(values, "auth_uuid", config.uuid);
        put(values, "auth_access_token", config.accessToken);
        put(values, "clientid", config.clientId);
        put(values, "auth_xuid", config.xuid);
        put(values, "user_type", config.userType);

        put(values, "version_name", config.versionName);
        put(values, "version_type", config.versionType);
        put(values, "version", config.versionName);

        put(values, "game_directory", path(config.gameDirectory));
        put(values, "assets_root", path(config.assetsDirectory));
        put(values, "natives_directory", path(config.nativesDirectory));
        put(values, "classpath", config.classPath);
        put(values, "assets_index_name", config.assetsIndex);

        put(values, "resolution_width",
                String.valueOf(config.width));
        put(values, "resolution_height",
                String.valueOf(config.height));

        put(values, "classpath_separator",
                File.pathSeparator);

        return values;
    }

    private static void put(
            Map<String, String> values,
            String key,
            String value) {

        values.put(key, value == null ? "" : value);
    }

    private static String path(File file) {
        return file == null
                ? ""
                : file.getAbsolutePath();
    }

    private static void appendArguments(
            List<String> output,
            JSONArray arguments,
            Map<String, String> placeholders,
            Config config) {

        if (arguments == null) {
            return;
        }

        for (int i = 0; i < arguments.length(); i++) {
            Object item = arguments.opt(i);

            if (item instanceof String) {
                output.add(replacePlaceholders(
                        (String) item,
                        placeholders
                ));
                continue;
            }

            if (!(item instanceof JSONObject)) {
                continue;
            }

            JSONObject argument = (JSONObject) item;

            if (!isAllowed(argument, config)) {
                continue;
            }

            Object value = argument.opt("value");

            if (value instanceof String) {
                output.add(replacePlaceholders(
                        (String) value,
                        placeholders
                ));
            } else if (value instanceof JSONArray) {
                JSONArray values = (JSONArray) value;

                for (int j = 0; j < values.length(); j++) {
                    Object entry = values.opt(j);

                    if (entry instanceof String) {
                        output.add(replacePlaceholders(
                                (String) entry,
                                placeholders
                        ));
                    }
                }
            }
        }
    }

    private static boolean isAllowed(
            JSONObject argument,
            Config config) {

        JSONArray rules = argument.optJSONArray("rules");

        if (rules == null || rules.length() == 0) {
            return true;
        }

        boolean allowed = false;

        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);

            if (rule == null || !matchesRule(rule, config)) {
                continue;
            }

            String action =
                    rule.optString("action", "allow");

            allowed = "allow".equals(action);
        }

        return allowed;
    }

    private static boolean matchesRule(
            JSONObject rule,
            Config config) {

        JSONObject os = rule.optJSONObject("os");

        if (os != null) {
            String osName = os.optString("name", "");

            if (!osName.isEmpty() && !isCurrentOs(osName)) {
                return false;
            }

            String arch = os.optString("arch", "");

            if (!arch.isEmpty() && !isCurrentArch(arch)) {
                return false;
            }

            String version = os.optString("version", "");

            if (!version.isEmpty()) {
                String currentVersion =
                        System.getProperty("os.version", "");

                try {
                    if (!Pattern.matches(
                            version, currentVersion)) {
                        return false;
                    }
                } catch (RuntimeException ignored) {
                    return false;
                }
            }
        }

        // Android-compatible JSONObject key iteration.
        JSONObject features = rule.optJSONObject("features");

        if (features != null) {
            Iterator<String> keys = features.keys();

            while (keys.hasNext()) {
                String key = keys.next();
                boolean expected =
                        features.optBoolean(key, false);

                if (getFeatureValue(key, config) != expected) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean isCurrentOs(String expected) {

    String osName = System.getProperty(
            "os.name",
            ""
    ).toLowerCase(Locale.ROOT);

    if ("linux".equalsIgnoreCase(expected)) {
        return osName.contains("linux")
                || osName.contains("android");
    }

    if ("windows".equalsIgnoreCase(expected)) {
        return osName.contains("windows");
    }

    if ("osx".equalsIgnoreCase(expected)) {
        return osName.contains("mac")
                || osName.contains("darwin");
    }

    return false;
}

    private static boolean isCurrentArch(String expected) {
        String arch = System.getProperty("os.arch", "")
                .toLowerCase(Locale.ROOT);

        if ("x86".equals(expected)) {
            return arch.equals("x86")
                    || arch.equals("i386")
                    || arch.equals("i686");
        }

        if ("x86_64".equals(expected)) {
            return arch.equals("x86_64")
                    || arch.equals("amd64");
        }

        if ("arm64".equals(expected)) {
            return arch.equals("aarch64")
                    || arch.equals("arm64");
        }

        if ("arm32".equals(expected)) {
            return arch.startsWith("arm")
                    && !arch.contains("64");
        }

        return arch.equals(expected);
    }

    private static boolean getFeatureValue(
            String feature,
            Config config) {

        switch (feature) {
            case "is_demo_user":
                return config.demo;

            case "has_custom_resolution":
                return config.hasCustomResolution;

            case "has_quick_plays_support":
                return config.isQuickPlaySingleplayer
                        || config.isQuickPlayMultiplayer
                        || config.isQuickPlayRealms;

            case "is_quick_play_singleplayer":
                return config.isQuickPlaySingleplayer;

            case "is_quick_play_multiplayer":
                return config.isQuickPlayMultiplayer;

            case "is_quick_play_realms":
                return config.isQuickPlayRealms;

            default:
                return false;
        }
    }

    private static String replacePlaceholders(
            String argument,
            Map<String, String> placeholders) {

        String result = argument;

        for (Map.Entry<String, String> entry
                : placeholders.entrySet()) {

            result = result.replace(
                    "${" + entry.getKey() + "}",
                    entry.getValue()
            );
        }

        return result;
    }

    /**
     * Basic legacy argument parsing.
     * This does not cover every historical quoting format.
     */
    private static void appendLegacyArguments(
            List<String> output,
            String raw,
            Map<String, String> placeholders) {

        String[] tokens = raw.trim().split("\\s+");

        for (String token : tokens) {
            if (!token.isEmpty()) {
                output.add(replacePlaceholders(
                        token,
                        placeholders
                ));
            }
        }
    }
}
package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MinecraftGameArgs {

    private static final Pattern PLACEHOLDER =
        Pattern.compile("\\$\\{([^}]+)\\}");

    private MinecraftGameArgs() {
    }

    /**
     * Builds game arguments from Mojang version metadata.
     *
     * Supports:
     * - Legacy minecraftArguments
     * - Modern arguments.game
     * - Conditional rules
     * - String and array argument values
     * - Placeholder expansion
     */
    public static List<String> build(
            JSONObject metadata,
            Map<String, String> placeholders) {

        return build(metadata, placeholders, defaultFeatures());
    }

    /**
     * Builds game arguments with explicit launcher feature values.
     */
    public static List<String> build(
            JSONObject metadata,
            Map<String, String> placeholders,
            Map<String, Boolean> features) {

        if (metadata == null) {
            throw new IllegalArgumentException(
                    "Minecraft metadata is null.");
        }

        Map<String, String> safePlaceholders =
                placeholders == null
                        ? Collections.<String, String>emptyMap()
                        : placeholders;

        Map<String, Boolean> safeFeatures =
                features == null
                        ? Collections.<String, Boolean>emptyMap()
                        : features;

        JSONObject arguments = metadata.optJSONObject("arguments");

        if (arguments != null) {
            JSONArray gameArguments = arguments.optJSONArray("game");

            if (gameArguments != null) {
                return parseModernArguments(
                        gameArguments,
                        safePlaceholders,
                        safeFeatures);
            }
        }

        String legacy = metadata.optString(
                "minecraftArguments", "");

        if (!legacy.trim().isEmpty()) {
            return parseLegacyArguments(
                    legacy,
                    safePlaceholders);
        }

        return new ArrayList<>();
    }

    /**
     * Builds JVM arguments from modern metadata arguments.jvm.
     *
     * This method returns only metadata-defined JVM arguments.
     * The launcher must add its own runtime and classpath arguments.
     */
    public static List<String> buildJvmArguments(
            JSONObject metadata,
            Map<String, String> placeholders) {

        return buildJvmArguments(
                metadata,
                placeholders,
                defaultFeatures());
    }

    public static List<String> buildJvmArguments(
            JSONObject metadata,
            Map<String, String> placeholders,
            Map<String, Boolean> features) {

        List<String> result = new ArrayList<>();

        if (metadata == null) {
            return result;
        }

        JSONObject arguments = metadata.optJSONObject("arguments");

        if (arguments == null) {
            return result;
        }

        JSONArray jvmArguments = arguments.optJSONArray("jvm");

        if (jvmArguments == null) {
            return result;
        }

        Map<String, String> safePlaceholders =
                placeholders == null
                        ? Collections.<String, String>emptyMap()
                        : placeholders;

        Map<String, Boolean> safeFeatures =
                features == null
                        ? Collections.<String, Boolean>emptyMap()
                        : features;

        result.addAll(parseModernArguments(
                jvmArguments,
                safePlaceholders,
                safeFeatures));

        return result;
    }

    private static List<String> parseModernArguments(
            JSONArray arguments,
            Map<String, String> placeholders,
            Map<String, Boolean> features) {

        List<String> result = new ArrayList<>();

        for (int i = 0; i < arguments.length(); i++) {
            Object entry = arguments.opt(i);

            if (entry instanceof String) {
                result.add(expand(
                        (String) entry,
                        placeholders));
                continue;
            }

            if (!(entry instanceof JSONObject)) {
                continue;
            }

            JSONObject conditional = (JSONObject) entry;

            JSONArray rules = conditional.optJSONArray("rules");

            if (!matchesRules(rules, features)) {
                continue;
            }

            Object value = conditional.opt("value");

            if (value instanceof String) {
                result.add(expand(
                        (String) value,
                        placeholders));
            } else if (value instanceof JSONArray) {
                JSONArray values = (JSONArray) value;

                for (int j = 0; j < values.length(); j++) {
                    Object item = values.opt(j);

                    if (item instanceof String) {
                        result.add(expand(
                                (String) item,
                                placeholders));
                    }
                }
            }
        }

        return result;
    }

    /**
     * Mojang rules are evaluated in order.
     * The last matching rule determines whether the entry is allowed.
     * An entry without rules is allowed.
     */
    private static boolean matchesRules(
            JSONArray rules,
            Map<String, Boolean> features) {

        if (rules == null || rules.length() == 0) {
            return true;
        }

        boolean allowed = false;

        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);

            if (rule == null) {
                continue;
            }

            if (!matchesRule(rule, features)) {
                continue;
            }

            String action = rule.optString(
                    "action", "disallow");

            allowed = "allow".equalsIgnoreCase(action);
        }

        return allowed;
    }

    private static boolean matchesRule(
            JSONObject rule,
            Map<String, Boolean> features) {

        JSONObject os = rule.optJSONObject("os");

        if (os != null) {
            String expectedName = os.optString("name", "");

            if (!expectedName.isEmpty()
                    && !matchesOsName(expectedName)) {
                return false;
            }

            String expectedArch = os.optString("arch", "");

            if (!expectedArch.isEmpty()
                    && !matchesArchitecture(expectedArch)) {
                return false;
            }

            String versionRegex = os.optString("version", "");

            if (!versionRegex.isEmpty()) {
                try {
                    if (!Pattern.matches(
                            versionRegex,
                            System.getProperty("os.version", ""))) {
                        return false;
                    }
                } catch (Exception ignored) {
                    return false;
                }
            }
        }

        JSONObject requiredFeatures =
                rule.optJSONObject("features");

        if (requiredFeatures != null) {
            Iterator<String> keys = requiredFeatures.keys();

            while (keys.hasNext()) {
                String key = keys.next();
                Object requiredValue = requiredFeatures.opt(key);

                if (!(requiredValue instanceof Boolean)) {
                    return false;
                }

                Boolean actual = features.get(key);

                if (actual == null
                        || actual.booleanValue()
                        != ((Boolean) requiredValue).booleanValue()) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Minecraft metadata conventionally uses "linux" for Linux.
     * Android is mapped to Linux here for metadata rule matching.
     * This does not mean Linux native binaries are Android-compatible.
     */
    private static boolean matchesOsName(String expected) {
        String actual = getMetadataOsName();

        if ("linux".equalsIgnoreCase(expected)) {
            return "linux".equals(actual);
        }

        return expected.equalsIgnoreCase(actual);
    }

    private static String getMetadataOsName() {
        String os = System.getProperty("os.name", "")
                .toLowerCase(Locale.ROOT);

        if (os.contains("android") || os.contains("linux")) {
            return "linux";
        }

        if (os.contains("windows")) {
            return "windows";
        }

        if (os.contains("mac") || os.contains("darwin")) {
            return "osx";
        }

        return os;
    }

    private static boolean matchesArchitecture(String expected) {
        String actual = System.getProperty("os.arch", "");

        if (expected == null || expected.trim().isEmpty()
                || actual == null || actual.trim().isEmpty()) {
            return false;
        }

        String rule = expected.trim();
        String rawArchitecture = actual.trim();

        /*
         * Mojang metadata treats os.arch as a regular-expression
         * match. Try the original runtime value first so patterns
         * such as (x86|i386) remain usable.
         */
        try {
            if (Pattern.matches(rule, rawArchitecture)) {
                return true;
            }
        } catch (RuntimeException ignored) {
            // Fall back to normalized architecture aliases below.
        }

        String normalizedExpected = normalizeArchitecture(rule);
        String normalizedActual = normalizeArchitecture(rawArchitecture);

        if (normalizedExpected.equals(normalizedActual)) {
            return true;
        }

        /*
         * Also support regex rules written against normalized
         * aliases, for example x86_64 matching amd64.
         */
        try {
            return Pattern.matches(
                    normalizedExpected,
                    normalizedActual);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static String normalizeArchitecture(String arch) {
        String value = arch.toLowerCase(Locale.ROOT);

        if ("aarch64".equals(value)
                || "arm64".equals(value)) {
            return "arm64";
        }

        if ("x86_64".equals(value)
                || "amd64".equals(value)
                || "x64".equals(value)) {
            return "x86_64";
        }

        if ("x86".equals(value)
                || "i386".equals(value)
                || "i486".equals(value)
                || "i586".equals(value)
                || "i686".equals(value)) {
            return "x86";
        }

        return value;
    }

    /**
     * Parses the legacy space-separated minecraftArguments field.
     * Supports quoted values and backslash escapes.
     */
    private static List<String> parseLegacyArguments(
            String input,
            Map<String, String> placeholders) {

        List<String> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();

        boolean inQuotes = false;
        boolean escaping = false;
        boolean tokenStarted = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (escaping) {
                token.append(c);
                escaping = false;
                tokenStarted = true;
                continue;
            }

            if (c == '\\') {
                escaping = true;
                tokenStarted = true;
                continue;
            }

            if (c == '"') {
                inQuotes = !inQuotes;
                tokenStarted = true;
                continue;
            }

            if (Character.isWhitespace(c) && !inQuotes) {
                if (tokenStarted) {
                    tokens.add(expand(
                            token.toString(),
                            placeholders));
                    token.setLength(0);
                    tokenStarted = false;
                }
                continue;
            }

            token.append(c);
            tokenStarted = true;
        }

        if (escaping) {
            token.append('\\');
        }

        if (tokenStarted) {
            tokens.add(expand(
                    token.toString(),
                    placeholders));
        }

        return tokens;
    }

    /**
     * Replaces known ${placeholder} values.
     * Unknown placeholders are preserved for diagnostics.
     */
    public static String expand(
            String input,
            Map<String, String> placeholders) {

        if (input == null) {
            return "";
        }

        if (placeholders == null || placeholders.isEmpty()) {
            return input;
        }

        Matcher matcher = PLACEHOLDER.matcher(input);
        StringBuffer output = new StringBuffer();

        while (matcher.find()) {
            String key = matcher.group(1);
            String replacement = placeholders.get(key);

            if (replacement == null) {
                matcher.appendReplacement(
                        output,
                        Matcher.quoteReplacement(matcher.group(0)));
            } else {
                matcher.appendReplacement(
                        output,
                        Matcher.quoteReplacement(replacement));
            }
        }

        matcher.appendTail(output);
        return output.toString();
    }

    /**
     * Default launcher features.
     *
     * Set values explicitly in the launcher when supported.
     */
    public static Map<String, Boolean> defaultFeatures() {
        Map<String, Boolean> features =
                new LinkedHashMap<>();

        features.put("has_custom_resolution", false);
        features.put("is_demo_user", false);
        features.put("has_quick_plays_support", false);
        features.put("is_quick_play_singleplayer", false);
        features.put("is_quick_play_multiplayer", false);
        features.put("is_quick_play_realms", false);

        return features;
    }
}

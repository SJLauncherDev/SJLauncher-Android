package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Map;

public final class MinecraftArgumentRules {

    private MinecraftArgumentRules() {}

    /**
     * Evaluates Mojang-style argument rules.
     * The last matching rule determines the result.
     */
    public static boolean isAllowed(
            JSONArray rules,
            String osName,
            String osArch,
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

            if (!matchesRule(rule, osName, osArch, features)) {
                continue;
            }

            String action = rule.optString("action", "disallow");
            allowed = "allow".equals(action);
        }

        return allowed;
    }

    private static boolean matchesRule(
            JSONObject rule,
            String osName,
            String osArch,
            Map<String, Boolean> features) {

        JSONObject os = rule.optJSONObject("os");

        if (os != null) {
            String expectedName = os.optString("name", "");
            if (!expectedName.isEmpty()
                    && !matchesOsName(expectedName, osName)) {
                return false;
            }

            String expectedArch = os.optString("arch", "");
            if (!expectedArch.isEmpty()
                    && !matchesArch(expectedArch, osArch)) {
                return false;
            }

            String versionRegex = os.optString("version", "");
            if (!versionRegex.isEmpty()) {
                try {
                    if (!System.getProperty("os.version", "")
                            .matches(versionRegex)) {
                        return false;
                    }
                } catch (Exception ignored) {
                    return false;
                }
            }
        }

        JSONObject requiredFeatures = rule.optJSONObject("features");

        if (requiredFeatures != null) {
            if (features == null) {
                return false;
            }

            java.util.Iterator<String> keys =
                    requiredFeatures.keys();

            while (keys.hasNext()) {
                String key = keys.next();
                boolean expected = requiredFeatures.optBoolean(key, false);
                Boolean actual = features.get(key);

                if (actual == null || actual != expected) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean matchesOsName(
            String expected,
            String actual) {

        if (actual == null) return false;

        if ("linux".equals(expected)) {
            return "linux".equalsIgnoreCase(actual)
                    || "android".equalsIgnoreCase(actual);
        }

        return expected.equalsIgnoreCase(actual);
    }

    private static boolean matchesArch(
            String expected,
            String actual) {

        if (actual == null) return false;

        String normalizedExpected = normalizeArch(expected);
        String normalizedActual = normalizeArch(actual);

        return normalizedExpected.equals(normalizedActual);
    }

    private static String normalizeArch(String arch) {
        String value = arch.toLowerCase(java.util.Locale.ROOT);

        if (value.equals("aarch64") || value.equals("arm64")) {
            return "arm64";
        }

        if (value.equals("x86_64") || value.equals("amd64")) {
            return "x86_64";
        }

        if (value.equals("x86") || value.matches("i[3-6]86")) {
            return "x86";
        }

        return value;
    }
}

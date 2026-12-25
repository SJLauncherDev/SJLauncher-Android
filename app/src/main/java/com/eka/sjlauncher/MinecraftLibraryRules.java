package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Locale;
import java.util.regex.Pattern;

public final class MinecraftLibraryRules {

    private MinecraftLibraryRules() {
    }

    public static boolean isAllowed(JSONObject library) {

        if (library == null) {
            return false;
        }

        JSONArray rules = library.optJSONArray("rules");

        if (rules == null || rules.length() == 0) {
            return true;
        }

        boolean allowed = false;

        for (int i = 0; i < rules.length(); i++) {

            JSONObject rule = rules.optJSONObject(i);

            if (rule == null || !matches(rule)) {
                continue;
            }

            String action = rule.optString(
                    "action",
                    "allow"
            );

            allowed = "allow".equalsIgnoreCase(action);
        }

        return allowed;
    }

    private static boolean matches(JSONObject rule) {

        JSONObject os = rule.optJSONObject("os");

        if (os != null) {

            String expectedName = os.optString("name", "");

            if (!expectedName.isEmpty()
                    && !matchesOs(expectedName)) {
                return false;
            }

            String expectedArch = os.optString("arch", "");

            if (!expectedArch.isEmpty()
                    && !matchesArch(expectedArch)) {
                return false;
            }

            String versionRegex = os.optString("version", "");

            if (!versionRegex.isEmpty()) {

                String actualVersion = System.getProperty(
                        "os.version",
                        ""
                );

                try {
                    if (!Pattern.compile(versionRegex)
                            .matcher(actualVersion)
                            .find()) {
                        return false;
                    }
                } catch (Exception e) {
                    return false;
                }
            }
        }

        /*
         * Offline launch feature defaults:
         * Unknown features are false.
         */
        JSONObject features = rule.optJSONObject("features");

        if (features != null) {

            Iterator<String> iterator = features.keys();

            while (iterator.hasNext()) {

                String key = iterator.next();

                Object expected = features.opt(key);

                if (!(expected instanceof Boolean)) {
                    return false;
                }

                boolean actual = false;

                if (((Boolean) expected) != actual) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean matchesOs(String expected) {

        String actual = System.getProperty(
                "os.name",
                ""
        ).toLowerCase(Locale.ROOT);

        switch (expected.toLowerCase(Locale.ROOT)) {

            case "linux":
                return actual.contains("linux")
                        || actual.contains("android");

            case "windows":
                return actual.contains("windows");

            case "osx":
                return actual.contains("mac")
                        || actual.contains("darwin");

            default:
                return actual.equalsIgnoreCase(expected);
        }
    }

    private static boolean matchesArch(String expected) {

        String actual = System.getProperty(
                "os.arch",
                ""
        ).toLowerCase(Locale.ROOT);

        String wanted = expected.toLowerCase(Locale.ROOT);

        if ("arm64".equals(wanted)
                || "aarch64".equals(wanted)) {
            return "arm64".equals(actual)
                    || "aarch64".equals(actual);
        }

        if ("x86_64".equals(wanted)
                || "amd64".equals(wanted)) {
            return "x86_64".equals(actual)
                    || "amd64".equals(actual);
        }

        if ("x86".equals(wanted)) {
            return "x86".equals(actual)
                    || "i386".equals(actual)
                    || "i686".equals(actual);
        }

        if ("arm".equals(wanted)
                || "arm32".equals(wanted)) {
            return "arm".equals(actual)
                    || "arm32".equals(actual)
                    || "armeabi-v7a".equals(actual);
        }

        return wanted.equals(actual);
    }
}
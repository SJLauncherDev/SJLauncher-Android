package com.eka.sjlauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MinecraftArgsBuilder {

    private static final Pattern PLACEHOLDER =
            Pattern.compile("\\$\\{([^}]+)}");

    private MinecraftArgsBuilder() {
        // Utility class
    }

    /**
     * Replaces supported ${placeholder} values in arguments.
     * Arguments remain separate elements; do not join them
     * into a shell command.
     */
    public static List<String> expand(
            List<String> arguments,
            Map<String, String> values) {

        if (arguments == null || arguments.isEmpty()) {
            return new ArrayList<>();
        }

        Map<String, String> safeValues =
                values == null
                        ? Collections.emptyMap()
                        : values;

        List<String> result =
                new ArrayList<>(arguments.size());

        for (String argument : arguments) {
            if (argument == null) {
                continue;
            }

            result.add(replacePlaceholders(
                    argument, safeValues));
        }

        return result;
    }

    /**
     * Replaces placeholders in one argument.
     * Unknown placeholders are preserved so that missing
     * metadata values are not silently erased.
     */
    public static String replacePlaceholders(
            String argument,
            Map<String, String> values) {

        if (argument == null || argument.isEmpty()
                || values == null || values.isEmpty()) {
            return argument;
        }

        Matcher matcher = PLACEHOLDER.matcher(argument);
        StringBuffer output = new StringBuffer();

        while (matcher.find()) {
            String key = matcher.group(1);

            if (!values.containsKey(key)
                    || values.get(key) == null) {
                matcher.appendReplacement(
                        output,
                        Matcher.quoteReplacement(
                                matcher.group()));
                continue;
            }

            String replacement = values.get(key);

            matcher.appendReplacement(
                    output,
                    Matcher.quoteReplacement(replacement));
        }

        matcher.appendTail(output);
        return output.toString();
    }

    /**
     * Creates a mutable placeholder map.
     */
    public static Map<String, String> newValues() {
        return new LinkedHashMap<>();
    }

    /**
     * Converts an argument list to a String array.
     */
    public static String[] toArray(
            List<String> arguments) {

        if (arguments == null || arguments.isEmpty()) {
            return new String[0];
        }

        return arguments.toArray(new String[0]);
    }

    /**
     * Convenience method for one argument list.
     */
    public static String[] build(
            List<String> arguments,
            Map<String, String> values) {

        return toArray(expand(arguments, values));
    }
}

package com.eka.sjlauncher;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class MinecraftJvmArgsBuilder {

    private MinecraftJvmArgsBuilder() {
    }

    public static List<String> build(
            File runtimeHome,
            File gameDirectory,
            File nativesDirectory,
            String classPath,
            int maxMemoryMb,
            List<String> metadataJvmArguments) {

        if (runtimeHome == null || !runtimeHome.isDirectory()) {
            throw new IllegalArgumentException(
                    "Java runtime directory is missing.");
        }

        if (gameDirectory == null || !gameDirectory.isDirectory()) {
            throw new IllegalArgumentException(
                    "Minecraft game directory is missing.");
        }

        if (nativesDirectory == null
                || !nativesDirectory.isDirectory()) {
            throw new IllegalArgumentException(
                    "Minecraft natives directory is missing.");
        }

        if (classPath == null || classPath.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Minecraft classpath is empty.");
        }

        if (maxMemoryMb < 512) {
            throw new IllegalArgumentException(
                    "Maximum memory must be at least 512 MB.");
        }

        List<String> result = new ArrayList<>();

        result.add("-Xms256M");
        result.add("-Xmx" + maxMemoryMb + "M");

        result.add("-Djava.awt.headless=true");
        result.add("-Dfile.encoding=UTF-8");

        result.add("-Duser.home=" + gameDirectory.getAbsolutePath());
        result.add("-Djava.io.tmpdir=" + nativesDirectory.getAbsolutePath());
        result.add("-Djava.library.path=" + nativesDirectory.getAbsolutePath());
        result.add("-Djava.class.path=" + classPath);

        // Metadata-defined arguments are appended only when they
        // do not duplicate properties already configured above.
        if (metadataJvmArguments != null) {
            Set<String> seen = new LinkedHashSet<>();

            for (String argument : result) {
                if (argument.startsWith("-D")) {
                    int equals = argument.indexOf('=');
                    if (equals > 2) {
                        seen.add(argument.substring(0, equals));
                    }
                }
            }

            for (String argument : metadataJvmArguments) {
                if (argument == null || argument.trim().isEmpty()) {
                    continue;
                }

                if (argument.startsWith("-D")) {
                    int equals = argument.indexOf('=');
                    String key = equals > 2
                            ? argument.substring(0, equals)
                            : argument;

                    if (seen.contains(key)) {
                        continue;
                    }

                    seen.add(key);
                }

                result.add(argument);
            }
        }

        return result;
    }
}

package com.eka.sjlauncher;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MinecraftLaunchPreflight {

    private MinecraftLaunchPreflight() {
    }

    public static final class Result {

        private final List<String> errors = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();

        public boolean isReady() {
            return errors.isEmpty();
        }

        public List<String> getErrors() {
            return Collections.unmodifiableList(errors);
        }

        public List<String> getWarnings() {
            return Collections.unmodifiableList(warnings);
        }

        public String getReport() {
            StringBuilder report = new StringBuilder();

            if (isReady()) {
                report.append("Preflight checks passed.\n");
                report.append(
                        "This does not guarantee Minecraft will launch.\n");
            } else {
                report.append("Launch checks failed:\n");

                for (String error : errors) {
                    report.append("- ")
                            .append(error)
                            .append('\n');
                }
            }

            for (String warning : warnings) {
                report.append("Warning: ")
                        .append(warning)
                        .append('\n');
            }

            return report.toString();
        }
    }

    public static Result check(SJLaunchEngine.Config config) {
        Result result = new Result();

        if (config == null) {
            result.errors.add("Launch configuration is missing");
            return result;
        }

        File runtimeHome = config.runtimeHome;

        if (runtimeHome == null || !runtimeHome.isDirectory()) {
            result.errors.add("Java runtime directory is missing");
        } else {
            File javaExecutable =
                    JavaRuntimeManager.findJavaExecutable(runtimeHome);

            if (javaExecutable == null) {
                result.errors.add(
                        "Java executable is missing or not executable");
            }

            File jvmLibrary =
                    JavaRuntimeManager.findJvmLibrary(runtimeHome);

            if (jvmLibrary == null) {
                result.errors.add(
                        "libjvm.so was not found in the runtime");
            }
        }

        checkDirectory(
                config.gameDirectory,
                "Minecraft game directory",
                result);

        checkDirectory(
                config.nativesDirectory,
                "Minecraft natives directory",
                result);

        if (config.mainClass == null
                || config.mainClass.trim().isEmpty()) {
            result.errors.add("Minecraft main class is missing");
        }

        if (config.classPath == null
                || config.classPath.trim().isEmpty()) {
            result.errors.add("Minecraft classpath is empty");
        } else {
            String[] entries = config.classPath.split(
                    java.util.regex.Pattern.quote(
                            File.pathSeparator));

            int missing = 0;

            for (String entry : entries) {
                if (entry.trim().isEmpty()
                        || !new File(entry).isFile()) {
                    missing++;
                }
            }

            if (missing > 0) {
                result.errors.add(
                        missing + " classpath file(s) are missing");
            }
        }

        if (config.username == null
                || config.username.trim().isEmpty()) {
            result.errors.add("Player username is missing");
        }

        if (config.version == null
                || config.version.trim().isEmpty()) {
            result.errors.add("Minecraft version is missing");
        }

        if (config.maxMemoryMb < 256) {
            result.errors.add(
                    "Maximum memory must be at least 256 MB");
        }

        if (config.offline) {
            result.warnings.add(
                    "Offline mode is enabled; this does not provide "
                            + "Microsoft authentication");
        }

        return result;
    }

    private static void checkDirectory(
            File directory,
            String label,
            Result result) {

        if (directory == null || !directory.isDirectory()) {
            result.errors.add(label + " is missing");
        }
    }
}

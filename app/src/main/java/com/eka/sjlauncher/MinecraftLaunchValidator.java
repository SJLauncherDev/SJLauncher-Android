package com.eka.sjlauncher;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class MinecraftLaunchValidator {

    private MinecraftLaunchValidator() {}

    public static final class Result {
        public final boolean valid;
        public final List<String> errors;

        private Result(List<String> errors) {
            this.errors = errors;
            this.valid = errors.isEmpty();
        }

        public String getMessage() {
            if (valid) {
                return "Launch validation successful.";
            }

            StringBuilder result = new StringBuilder();

            for (String error : errors) {
                if (result.length() > 0) {
                    result.append('\n');
                }
                result.append("• ").append(error);
            }

            return result.toString();
        }
    }

    public static Result validate(
            File runtimeHome,
            File gameDirectory,
            File clientJar,
            File librariesDirectory,
            File nativesDirectory,
            File assetsDirectory,
            File metadataFile,
            String mainClass) {

        List<String> errors = new ArrayList<>();

        checkDirectory(runtimeHome, "Java runtime", errors);
        checkDirectory(gameDirectory, "Game directory", errors);
        checkDirectory(librariesDirectory, "Libraries directory", errors);
        checkDirectory(nativesDirectory, "Native libraries directory", errors);
        checkDirectory(assetsDirectory, "Assets directory", errors);

        checkFile(clientJar, "Minecraft client JAR", errors);
        checkFile(metadataFile, "Version metadata", errors);

        if (runtimeHome != null && runtimeHome.isDirectory()) {
            File javaExecutable =
                    JavaRuntimeManager.findJavaExecutable(runtimeHome);

            File jvmLibrary =
                    JavaRuntimeManager.findJvmLibrary(runtimeHome);

            if (javaExecutable == null || !javaExecutable.isFile()) {
                errors.add("Compatible Java executable is missing from: "
                        + runtimeHome.getAbsolutePath());
            }

            if (jvmLibrary == null || !jvmLibrary.isFile()) {
                errors.add("Compatible ARM64 JVM library is missing from: "
                        + runtimeHome.getAbsolutePath());
            }
        }

        if (mainClass == null || mainClass.trim().isEmpty()) {
            errors.add("Minecraft main class is empty.");
        }

        if (metadataFile != null && metadataFile.isFile()) {
            try {
                String content = readFile(metadataFile);
                JSONObject metadata = new JSONObject(content);

                if (metadata.optString("mainClass", "").isEmpty()) {
                    errors.add(
                            "Version metadata does not contain mainClass."
                    );
                }

                if (metadata.optString("id", "").isEmpty()) {
                    errors.add(
                            "Version metadata does not contain a version id."
                    );
                }

            } catch (Exception e) {
                errors.add("Cannot read version metadata: "
                        + e.getMessage());
            }
        }

        return new Result(errors);
    }

    private static void checkFile(
            File file,
            String label,
            List<String> errors) {

        if (file == null || !file.isFile() || file.length() == 0) {
            errors.add(label + " is missing or empty.");
        }
    }

    private static void checkDirectory(
            File directory,
            String label,
            List<String> errors) {

        if (directory == null || !directory.isDirectory()) {
            errors.add(label + " is missing.");
        }
    }

    private static String readFile(File file) throws Exception {
        java.io.ByteArrayOutputStream output =
                new java.io.ByteArrayOutputStream();

        try (java.io.FileInputStream input =
                     new java.io.FileInputStream(file)) {

            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
        }

        return output.toString("UTF-8");
    }
}

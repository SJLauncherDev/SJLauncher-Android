package com.eka.sjlauncher;


import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MinecraftNativeLibraryValidator {

    private MinecraftNativeLibraryValidator() {
    }

    public static final class Result {
        public boolean directoryExists;
        public boolean hasNativeLibraries;
        public boolean hasCompatibleAbi;
        public String deviceAbi = "unknown";

        public final List<String> libraries = new ArrayList<>();
        public final List<String> errors = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();

        public boolean isReady() {
            return directoryExists
                    && hasCompatibleAbi
                    && errors.isEmpty();
        }

        public String getReport() {
            StringBuilder report = new StringBuilder();

            report.append("Native Library Validation\n");
            report.append("Device ABI: ")
                    .append(deviceAbi)
                    .append('\n');

            report.append("Native directory exists: ")
                    .append(directoryExists)
                    .append('\n');

            report.append("Native libraries found: ")
                    .append(hasNativeLibraries)
                    .append('\n');

            report.append("Compatible ABI detected: ")
                    .append(hasCompatibleAbi)
                    .append('\n');

            for (String library : libraries) {
                report.append("Library: ")
                        .append(library)
                        .append('\n');
            }

            for (String error : errors) {
                report.append("ERROR: ")
                        .append(error)
                        .append('\n');
            }

            for (String warning : warnings) {
                report.append("WARNING: ")
                        .append(warning)
                        .append('\n');
            }

            return report.toString();
        }
    }

    public static Result validate(File nativesDirectory) {
        Result result = new Result();

        result.deviceAbi = getDeviceAbi();

        if (nativesDirectory == null
                || !nativesDirectory.isDirectory()
                || !nativesDirectory.canRead()) {

            result.errors.add(
                    "Natives directory is missing or unreadable.");

            return result;
        }

        result.directoryExists = true;

        List<File> nativeFiles = new ArrayList<>();
        collectNativeFiles(nativesDirectory, nativeFiles);

        for (File file : nativeFiles) {
            result.libraries.add(file.getAbsolutePath());
        }

        result.hasNativeLibraries = !nativeFiles.isEmpty();

        if (!result.hasNativeLibraries) {
            result.warnings.add(
                    "No .so files found in Minecraft natives directory. "
                    + "Android native libraries may be provided separately.");
        }

        result.hasCompatibleAbi = hasSupportedDeviceAbi();

        if (!result.hasCompatibleAbi) {
            result.errors.add(
                    "No supported device ABI was detected.");
        }

        if (result.hasNativeLibraries && result.hasCompatibleAbi) {
            int expectedMachine = JavaRuntimeManager.getElfMachine(
                    JavaRuntimeManager.getDeviceArchitecture());
            for (File library : nativeFiles) {
                if (!hasMatchingElfAbi(library, expectedMachine)) {
                    result.errors.add(
                            "Native library ABI does not match this process: "
                                    + library.getName());
                }
            }
            result.warnings.add(
                    "Native library dependencies are not recursively verified.");
        }

        result.warnings.add(
                "This check does not verify that the JVM, graphics "
                + "renderer, or Minecraft can load their native libraries.");

        return result;
    }

    private static void collectNativeFiles(
            File directory,
            List<File> output) {

        File[] files = directory.listFiles();

        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file.isDirectory()) {
                collectNativeFiles(file, output);
            } else if (file.isFile()
                    && file.getName().toLowerCase(Locale.ROOT)
                    .endsWith(".so")) {
                output.add(file);
            }
        }
    }

    private static boolean hasMatchingElfAbi(
            File file, int expectedMachine) {
        if (file == null || !file.isFile() || expectedMachine < 0) return false;
        byte[] header = new byte[20];
        try (FileInputStream input = new FileInputStream(file)) {
            int offset = 0;
            while (offset < header.length) {
                int count = input.read(header, offset, header.length - offset);
                if (count < 0) return false;
                offset += count;
            }
            int expectedClass = (expectedMachine == 183 || expectedMachine == 62) ? 2 : 1;
            int machine = (header[18] & 0xff) | ((header[19] & 0xff) << 8);
            return (header[0] & 0xff) == 0x7f
                    && header[1] == 'E'
                    && header[2] == 'L'
                    && header[3] == 'F'
                    && (header[4] & 0xff) == expectedClass
                    && (header[5] & 0xff) == 1
                    && machine == expectedMachine;
        } catch (IOException error) {
            return false;
        }
    }

    private static String getDeviceAbi() {
        try {
            return JavaRuntimeManager.getAndroidAbi();
        } catch (IllegalStateException unsupportedAbi) {
            return "unsupported";
        }
    }

    private static boolean hasSupportedDeviceAbi() {
        try {
            String abi = JavaRuntimeManager.getAndroidAbi();
            return "arm64-v8a".equals(abi)
                    || "armeabi-v7a".equals(abi)
                    || "x86".equals(abi)
                    || "x86_64".equals(abi);
        } catch (IllegalStateException unsupportedAbi) {
            return false;
        }
    }
}

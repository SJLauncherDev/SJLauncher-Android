package com.eka.sjlauncher;


import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

public final class RuntimeCompat {

    private RuntimeCompat() {}

    public static File findJavaBinary(File home) {
        if (home == null || !home.isDirectory()) return null;

        File java = new File(home, "bin/java");
        if (isMatchingElf(java)) return java;

        File nested = findMatchingElfFile(home, "java", 4);
        return nested != null ? nested : null;
    }

    public static File findJava8Home(File home) {
        if (home == null) return null;

        if (new File(home, "lib/rt.jar").isFile()) {
            return home;
        }

        File jre = new File(home, "jre");
        if (new File(jre, "lib/rt.jar").isFile()) {
            return jre;
        }

        File rt = findFileNamed(home, "rt.jar", 10);
        if (rt == null) return null;

        File lib = rt.getParentFile();
        if (lib == null || !"lib".equals(lib.getName())) {
            return null;
        }

        File result = lib.getParentFile();
        return result != null && result.isDirectory() ? result : null;
    }

    public static File findModernJavaHome(File home) {
        if (home == null) return null;

        if (new File(home, "lib/modules").isFile()) {
            return home;
        }

        File jre = new File(home, "jre");
        if (new File(jre, "lib/modules").isFile()) {
            return jre;
        }

        File modules = findFileNamed(home, "modules", 10);
        if (modules == null) return null;

        File lib = modules.getParentFile();
        if (lib == null || !"lib".equals(lib.getName())) {
            return null;
        }

        File result = lib.getParentFile();
        return result != null && result.isDirectory() ? result : null;
    }

    public static File findLibJvm(File home) {
        if (home == null) return null;

        String[] paths = {
                "lib/server/libjvm.so",
                "lib/client/libjvm.so",
                "lib/aarch64/server/libjvm.so",
                "lib/aarch64/client/libjvm.so",
                "lib/arm64/server/libjvm.so",
                "lib/arm64/client/libjvm.so",
                "lib/arm64-v8a/server/libjvm.so",
                "lib/arm64-v8a/client/libjvm.so",
                "lib/arm/server/libjvm.so",
                "lib/arm/client/libjvm.so",
                "lib/x86_64/server/libjvm.so",
                "lib/x86_64/client/libjvm.so",
                "lib/amd64/server/libjvm.so",
                "lib/x86/server/libjvm.so",
                "lib/x86/client/libjvm.so",
                "lib/i386/server/libjvm.so",
                "jre/lib/aarch64/server/libjvm.so",
                "jre/lib/arm64/server/libjvm.so",
                "jre/lib/arm/server/libjvm.so",
                "jre/lib/x86_64/server/libjvm.so",
                "jre/lib/x86/server/libjvm.so"
        };

        for (String path : paths) {
            File file = new File(home, path);
            if (isMatchingElf(file)) return file;
        }

        return findMatchingElfFile(home, "libjvm.so", 12);
    }

    public static File normalizeRuntimeHome(
            String javaVersion,
            File runtimeDirectory,
            int expectedMajor
    ) {
        if (runtimeDirectory == null || !runtimeDirectory.isDirectory()) {
            return null;
        }

        // Runtime installers may extract an archive directly into
        // Internal-8, or into one additional wrapper directory.
        List<File> candidates = new ArrayList<>();
        candidates.add(runtimeDirectory);
        File javaDir = new File(runtimeDirectory, "java");
        candidates.add(javaDir);
        File jreDir = new File(runtimeDirectory, "jre");
        candidates.add(jreDir);

        File[] children = runtimeDirectory.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) candidates.add(child);
            }
        }

        for (File candidate : candidates) {
            if (!candidate.isDirectory()) continue;

            File executable = findJavaBinary(candidate);
            if (executable == null || !executable.isFile()) continue;

            // Derive JAVA_HOME from the actual bin/java location. This
            // handles JRE layouts and archives with a single wrapper folder.
            File bin = executable.getParentFile();
            File executableHome = bin == null ? null : bin.getParentFile();

            if (executableHome != null
                    && isRuntimeInstalledForJava(
                            javaVersion, executableHome, expectedMajor)) {
                return executableHome;
            }

            if (isRuntimeInstalledForJava(
                    javaVersion, candidate, expectedMajor)) {
                return candidate;
            }

            // Java 8 JDK: java may live in the JDK root while its JVM and
            // class libraries are below jre/. Keep the JDK root as JAVA_HOME.
            if (expectedMajor == 8) {
                File nestedJre = new File(candidate, "jre");
                if (hasJavaAndJvm(candidate)
                        && hasJvmLibrary(nestedJre)) {
                    return candidate;
                }
            }
        }

        return null;
    }

    private static boolean hasJavaAndJvm(File home) {
        return home != null
                && findJavaBinary(home) != null
                && findLibJvm(home) != null;
    }

    private static boolean hasJvmLibrary(File home) {
        return home != null && findLibJvm(home) != null;
    }

    public static boolean isRuntimeInstalledForJava(
            String javaVersion,
            File home,
            int expectedMajor
    ) {
        if (home == null || !home.isDirectory()) return false;

        File java = findJavaBinary(home);
        File jvm = findLibJvm(home);

        if (java == null || !java.isFile()) return false;
        if (jvm == null || !jvm.isFile()) return false;

        // The Mojo-style native ELF hinter resolves these dependencies
        // before HotSpot initialization. Reject incomplete archives here
        // rather than selecting a runtime that cannot complete VM startup.
        if (findRuntimeLibrary(home, "libjava.so") == null
                || findRuntimeLibrary(home, "libnet.so") == null
                || findRuntimeLibrary(home, "libnio.so") == null) {
            return false;
        }

        // Do not require rt.jar here. Some embedded Java 8 distributions
        // keep class libraries in a nested JRE layout or use a nonstandard
        // runtime image. Presence of the executable and matching JVM is
        // the installation-level check; bootstrap validates required libs.
        if (expectedMajor == 8) {
            return true;
        }

        File modernHome = findModernJavaHome(home);
        if (modernHome == null) return false;

        File modules = new File(modernHome, "lib/modules");
        return modules.isFile();
    }

    public static boolean isRuntimeUsable(File home, int major) {
        return isRuntimeInstalledForJava(null, home, major);
    }

    public static File findRuntimeLibrary(File home, String name) {
        if (home == null || name == null || name.trim().isEmpty()) {
            return null;
        }
        return findMatchingElfFile(home, name, 14);
    }

    private static int expectedElfMachine() {
        try {
            return JavaRuntimeManager.getElfMachine(
                    JavaRuntimeManager.getDeviceArchitecture());
        } catch (IllegalStateException unsupportedAbi) {
            return -1;
        }
    }

    private static boolean isMatchingElf(File file) {
        if (file == null || !file.isFile() || !file.canRead()) return false;

        int machine = expectedElfMachine();
        if (machine < 0) return false;
        int expectedClass = (machine == 183 || machine == 62) ? 2 : 1;

        try (FileInputStream input = new FileInputStream(file)) {
            byte[] header = new byte[20];
            int offset = 0;
            while (offset < header.length) {
                int count = input.read(header, offset, header.length - offset);
                if (count < 0) return false;
                offset += count;
            }

            if ((header[0] & 0xff) != 0x7f
                    || header[1] != 'E'
                    || header[2] != 'L'
                    || header[3] != 'F'
                    || (header[4] & 0xff) != expectedClass
                    || (header[5] & 0xff) != 1) {
                return false;
            }

            int actualMachine = (header[18] & 0xff)
                    | ((header[19] & 0xff) << 8);
            return actualMachine == machine;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static File findMatchingElfFile(
            File root,
            String name,
            int maxDepth
    ) {
        if (root == null || !root.isDirectory() || maxDepth < 0) return null;

        File[] files = root.listFiles();
        if (files == null) return null;

        for (File file : files) {
            if (file.isFile()
                    && name.equals(file.getName())
                    && isMatchingElf(file)) {
                return file;
            }
        }

        if (maxDepth == 0) return null;

        for (File file : files) {
            if (!file.isDirectory()) continue;
            File result = findMatchingElfFile(file, name, maxDepth - 1);
            if (result != null) return result;
        }

        return null;
    }

    private static File findFileNamed(
            File root,
            String name,
            int maxDepth
    ) {
        if (root == null || !root.isDirectory() || maxDepth < 0) {
            return null;
        }

        File[] files = root.listFiles();
        if (files == null) return null;

        for (File file : files) {
            if (file.isFile() && name.equals(file.getName())) {
                return file;
            }
        }

        if (maxDepth == 0) return null;

        for (File file : files) {
            if (!file.isDirectory()) continue;

            File result = findFileNamed(
                    file, name, maxDepth - 1);

            if (result != null) return result;
        }

        return null;
    }

    public static int detectJavaMajor(File home) {
        if (home == null || !home.isDirectory()) return -1;

        // Prefer the runtime's own release metadata. Some Java 8 packages
        // place this file below a nested JRE directory rather than at home.
        File release = findFileNamed(home, "release", 10);
        if (release != null) {
            int detected = readJavaMajor(release);
            if (detected > 0) return detected;
        }

        // Legacy Java 8 distributions may not include a release file.
        if (findJava8Home(home) != null) return 8;

        File modern = findModernJavaHome(home);
        if (modern != null) {
            int detected = readJavaMajor(new File(modern, "release"));
            if (detected > 0) return detected;
        }

        // Last-resort compatibility for the launcher's versioned runtime
        // folders, but only when both the Java executable and matching JVM
        // library are present. This avoids trusting a folder name alone.
        String folder = home.getName().toLowerCase(java.util.Locale.ROOT);
        int folderMajor = -1;
        if (folder.matches(".*(?:internal-|java-|^)(8|17|21|25)$")) {
            java.util.regex.Matcher matcher =
                    java.util.regex.Pattern.compile("(8|17|21|25)$")
                            .matcher(folder);
            if (matcher.find()) {
                try {
                    folderMajor = Integer.parseInt(matcher.group(1));
                } catch (NumberFormatException ignored) {
                    folderMajor = -1;
                }
            }
        }

        if (folderMajor > 0
                && findJavaBinary(home) != null
                && findLibJvm(home) != null) {
            return folderMajor;
        }

        return -1;
    }

    private static int readJavaMajor(File release) {
        if (release == null || !release.isFile()) return -1;

        try (java.io.BufferedReader reader =
                     new java.io.BufferedReader(
                             new java.io.FileReader(release))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("JAVA_VERSION=")) continue;

                String value = line.substring("JAVA_VERSION=".length())
                        .trim().replace("\"", "");

                if (value.startsWith("1.8")) return 8;

                String[] parts = value.split("[._+-]");
                return Integer.parseInt(parts[0]);
            }
        } catch (Exception ignored) {
            // Try the next supported runtime-layout check.
        }

        return -1;
    }
}
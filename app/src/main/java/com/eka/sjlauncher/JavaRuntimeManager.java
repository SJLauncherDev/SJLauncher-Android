package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class JavaRuntimeManager {

    private static final String PREFS_NAME = "SJLauncher";
    private static final String KEY_JAVA = "instance_java";

    private static final String[] SUPPORTED_VERSIONS = {
            "8", "17", "21", "25"
    };

    private static final String[] AUTO_ORDER = {
            "21", "17", "8", "25"
    };

    private JavaRuntimeManager() {
    }

    // DEVICE ARCHITECTURE

    /**
     * Returns the ABI of this Android process, not merely the device's
     * preferred ABI. A 32-bit launcher process on a 64-bit device must use
     * 32-bit Java/JNA/JNI payloads.
     */
    public static String getAndroidAbi() {
        String[] supported = Build.SUPPORTED_ABIS;
        if (supported == null || supported.length == 0) {
            throw new IllegalStateException("Android did not report supported ABIs.");
        }

        boolean process64Bit = Process.is64Bit();
        for (String abi : supported) {
            if (abi == null) continue;
            if (process64Bit) {
                if ("arm64-v8a".equals(abi) || "x86_64".equals(abi)) {
                    return abi;
                }
            } else if ("armeabi-v7a".equals(abi) || "x86".equals(abi)) {
                return abi;
            }
        }
        throw new IllegalStateException(
                "No supported ABI matches the current Android process bitness.");
    }

    public static String getArchitectureForAbi(String abi) {
        if (abi == null) {
            throw new IllegalArgumentException("ABI cannot be null.");
        }
        switch (abi) {
            case "arm64-v8a": return "arm64";
            case "armeabi-v7a": return "arm";
            case "x86": return "x86";
            case "x86_64": return "x86_64";
            default: throw new IllegalArgumentException("Unsupported Android ABI: " + abi);
        }
    }

    public static String getDeviceArchitecture() {
        return getArchitectureForAbi(getAndroidAbi());
    }

    public static int getElfMachine(String architecture) {

        switch (architecture) {
            case "arm64": return 183;
            case "arm": return 40;
            case "x86": return 3;
            case "x86_64": return 62;
            default: return -1;
        }
    }

    public static String getRuntimeArchiveForAbi(int javaVersion, String abi) {
        if (javaVersion != 8 && javaVersion != 17
                && javaVersion != 21 && javaVersion != 25) {
            throw new IllegalArgumentException("Unsupported Java version: " + javaVersion);
        }
        if (abi == null) {
            throw new IllegalArgumentException("Android ABI cannot be null.");
        }
        switch (abi) {
            case "arm64-v8a": return "bin-arm64.tar.xz";
            case "armeabi-v7a": return "bin-arm.tar.xz";
            case "x86":
                if (javaVersion == 25) {
                    throw new IllegalArgumentException(
                            "Java 25 for x86 is not published by the pinned Zalith source.");
                }
                return "bin-x86.tar.xz";
            case "x86_64": return "bin-x86_64.tar.xz";
            default: throw new IllegalArgumentException("Unsupported Android ABI: " + abi);
        }
    }

    // RUNTIME HOME

    public static File findRuntimeHome(Context context) {

        if (context == null) return null;

        SharedPreferences prefs =
                context.getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE
                );

        return findRuntimeHome(
                context,
                prefs.getString(KEY_JAVA, "Auto")
        );
    }

    public static int resolveRequiredJavaMajor(
            int metadataMajor, String minecraftVersion) {
        if (metadataMajor > 0) {
            return metadataMajor;
        }

        return inferRequiredJavaMajor(minecraftVersion);
    }

    private static int inferRequiredJavaMajor(String minecraftVersion) {
        if (minecraftVersion == null || minecraftVersion.trim().isEmpty()) {
            return -1;
        }

        String[] parts = minecraftVersion.trim().split("\\.");
        try {
            if (parts.length >= 2 && "1".equals(parts[0])) {
                int minor = Integer.parseInt(parts[1]);
                int patch = parts.length >= 3
                        ? Integer.parseInt(parts[2].replaceAll("[^0-9].*$", ""))
                        : 0;

                if (minor <= 16) return 8;
                if (minor == 17) return 16;
                if (minor < 20) return 17;
                if (minor == 20 && patch < 5) return 17;
                if (minor == 20 || minor == 21) return 21;
                return -1;
            }

            int major = Integer.parseInt(parts[0]);
            if (major == 21) return 21;
        } catch (NumberFormatException ignored) {
            return -1;
        }

        return -1;
    }

    /*
     * Pick a Java runtime compatible with Mojang's javaVersion.majorVersion
     * and available for the current Android ABI. Java 16 profiles can use
     * Java 17; Java 25 is not available for x86.
     */
    public static String recommendedVersion(int requiredMajor, String abi) {
        if (abi == null) {
            throw new IllegalArgumentException("Android ABI cannot be null.");
        }
        switch (abi) {
            case "arm64-v8a":
            case "armeabi-v7a":
            case "x86":
            case "x86_64":
                break;
            default:
                throw new IllegalArgumentException("Unsupported Android ABI: " + abi);
        }

        String recommended;
        if (requiredMajor <= 0) {
            return null;
        }
        if (requiredMajor <= 8) {
            recommended = "8";
        } else if (requiredMajor <= 17) {
            recommended = "17";
        } else if (requiredMajor <= 21) {
            recommended = "21";
        } else if (requiredMajor <= 25) {
            recommended = "25";
        } else {
            return null;
        }

        if ("25".equals(recommended) && "x86".equals(abi)) {
            return null;
        }
        return recommended;
    }

    public static File findRuntimeHome(
            Context context,
            String selection
    ) {

        if (context == null) return null;

        String selected = normalizeSelection(selection);

        if ("Auto".equals(selected)) {
            return findBestAvailableRuntime(context);
        }

        for (File candidate :
                getRuntimeCandidates(context, selected)) {

            File valid = findRuntimeRoot(candidate, selected);

            if (valid != null) return valid;
        }

        return null;
    }

    // JAVA EXECUTABLE

    public static File resolveJavaExecutable(Context context) {
        return findJavaExecutable(findRuntimeHome(context));
    }

    public static File resolveJavaExecutable(
            Context context,
            String selection
    ) {

        return findJavaExecutable(
                findRuntimeHome(context, selection)
        );
    }

    public static File findJavaExecutable(File runtimeHome) {
        // Keep runtime discovery and launch-time validation identical.
        // RuntimeCompat verifies ELF class, endianness and device ABI.
        File java = RuntimeCompat.findJavaBinary(runtimeHome);
        if (java == null) return null;

        if (!java.canExecute()
                && !java.setExecutable(true, true)
                && !java.canExecute()) {
            return null;
        }

        return java;
    }

    // JVM LIBRARY - ARCHITECTURE VALIDATION

    public static File findJvmLibrary(File runtimeHome) {
        // The bootstrap uses this same resolver, so validation must not
        // accept a 32-bit JVM on a 64-bit process (or the reverse).
        return RuntimeCompat.findLibJvm(runtimeHome);
    }

    // JLI LIBRARY - ARCHITECTURE VALIDATION

public static File findJliLibrary(File runtimeHome) {
        return RuntimeCompat.findRuntimeLibrary(runtimeHome, "libjli.so");
    }

private static File findJliRecursively(
        File root,
        int expectedMachine
) {

    if (root == null || !root.isDirectory()) {
        return null;
    }

    File[] children = root.listFiles();

    if (children == null) {
        return null;
    }

    for (File child : children) {

        if (child.isFile()
                && "libjli.so".equals(child.getName())
                && isMatchingJvm(child, expectedMachine)) {

            return child;
        }
    }

    for (File child : children) {

        if (child.isDirectory()) {

            File found = findJliRecursively(
                    child,
                    expectedMachine
            );

            if (found != null) {
                return found;
            }
        }
    }

    return null;
}

    private static File findJvmRecursively(
            File root,
            int expectedMachine
    ) {

        if (root == null || !root.isDirectory()) {
            return null;
        }

        File[] children = root.listFiles();

        if (children == null) return null;

        for (File child : children) {

            if (child.isFile()
                    && "libjvm.so".equals(child.getName())
                    && isMatchingJvm(child, expectedMachine)) {

                return child;
            }
        }

        for (File child : children) {

            if (child.isDirectory()) {

                File found = findJvmRecursively(
                        child,
                        expectedMachine
                );

                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    private static boolean isMatchingJvm(
            File file,
            int expectedMachine
    ) {

        if (file == null
                || !file.isFile()
                || !file.canRead()
                || expectedMachine < 0) {

            return false;
        }

        try (
                FileInputStream input =
                        new FileInputStream(file)
        ) {

            byte[] header = new byte[20];

            int offset = 0;

            while (offset < header.length) {

                int count = input.read(
                        header,
                        offset,
                        header.length - offset
                );

                if (count == -1) return false;

                offset += count;
            }

            // ELF magic
            if ((header[0] & 0xff) != 0x7f
                    || header[1] != 'E'
                    || header[2] != 'L'
                    || header[3] != 'F') {

                return false;
            }

            // Little-endian ELF
            if ((header[5] & 0xff) != 1) {
                return false;
            }

            int machine =
                    (header[18] & 0xff)
                    | ((header[19] & 0xff) << 8);

            return machine == expectedMachine;

        } catch (Exception e) {

            android.util.Log.e(
                    "JavaRuntimeManager",
                    "JVM architecture check failed: "
                            + file.getAbsolutePath(),
                    e
            );

            return false;
        }
    }

    public static boolean hasJvmLibrary(File runtimeHome) {

        return findJavaExecutable(runtimeHome) != null
                && findJvmLibrary(runtimeHome) != null;
    }

    public static boolean isUsableRuntimeHome(File runtimeHome) {
        return hasJvmLibrary(runtimeHome);
    }

    // INSTALL RUNTIME

    public static File installRuntime(
            Context context,
            String selection
    ) throws Exception {

        if (context == null) {

            throw new IllegalArgumentException(
                    "Context cannot be null"
            );
        }

        String version = normalizeSelection(selection);

        if (!isSupportedVersion(version)) {

            throw new IllegalArgumentException(
                    "Unsupported Java version: " + selection
            );
        }

        File installed = SJRuntimeInstaller.install(
                context,
                Integer.parseInt(version)
        );

        File valid = findRuntimeRoot(installed, version);

        if (valid == null || !hasJvmLibrary(valid)) {

            throw new IllegalStateException(
                    "Java " + version +
                    " runtime validation failed. " +
                    "Check Java executable and device ABI compatibility."
            );
        }

        return valid;
    }

    public static File installJava21Runtime(Context context)
            throws Exception {
        return installRuntime(context, "21");
    }

    public static File installJava8Runtime(Context context)
            throws Exception {
        return installRuntime(context, "8");
    }

    public static File installJava17Runtime(Context context)
            throws Exception {
        return installRuntime(context, "17");
    }

    public static File installJava25Runtime(Context context)
            throws Exception {
        return installRuntime(context, "25");
    }

    // INSTALLED RUNTIMES

    public static List<File> findInstalledRuntimes(
            Context context
    ) {

        List<File> installed = new ArrayList<>();

        if (context == null) return installed;

        for (String version : SUPPORTED_VERSIONS) {

            for (File candidate :
                    getRuntimeCandidates(context, version)) {

                File valid = findRuntimeRoot(candidate, version);

                if (valid != null) {

                    installed.add(valid);
                    break;
                }
            }
        }

        return installed;
    }

    private static File findBestAvailableRuntime(
            Context context
    ) {

        for (String version : AUTO_ORDER) {

            for (File candidate :
                    getRuntimeCandidates(context, version)) {

                File valid = findRuntimeRoot(candidate, version);

                if (valid != null) return valid;
            }
        }

        return null;
    }

    /*
     * Resolve the real JAVA_HOME rather than assuming that the downloaded
     * archive is extracted directly into Internal-<major>. Some upstream
     * runtime archives contain wrapper directories, while Java 8 may keep
     * its JVM under a nested jre/ directory.
     */
    private static File findRuntimeRoot(
            File candidate,
            String version
    ) {
        if (candidate == null || !candidate.isDirectory()) {
            return null;
        }

        String normalized = normalizeSelection(version);
        if (!isSupportedVersion(normalized)) {
            return null;
        }

        int expectedMajor = Integer.parseInt(normalized);
        return findRuntimeRoot(candidate, expectedMajor, 0);
    }

    private static File findRuntimeRoot(
            File directory,
            int expectedMajor,
            int depth
    ) {
        if (directory == null || !directory.isDirectory() || depth > 6) {
            return null;
        }

        File normalized = RuntimeCompat.normalizeRuntimeHome(
                String.valueOf(expectedMajor),
                directory,
                expectedMajor
        );

        if (isValidRuntimeRoot(normalized, expectedMajor)) {
            return normalized;
        }

        File[] children = directory.listFiles();
        if (children == null) {
            return null;
        }

        for (File child : children) {
            if (!child.isDirectory()) {
                continue;
            }

            File nested = findRuntimeRoot(
                    child,
                    expectedMajor,
                    depth + 1
            );

            if (nested != null) {
                return nested;
            }
        }

        return null;
    }

    private static boolean isValidRuntimeRoot(
            File runtimeHome,
            int expectedMajor
    ) {
        if (runtimeHome == null || !runtimeHome.isDirectory()) {
            return false;
        }

        // Reject runtimes that cannot satisfy the launcher's JNI preload
        // requirements. This prevents Auto from selecting an incomplete JRE.
        if (!RuntimeCompat.isRuntimeInstalledForJava(
                String.valueOf(expectedMajor),
                runtimeHome,
                expectedMajor)) {
            return false;
        }

        int detectedMajor = RuntimeCompat.detectJavaMajor(runtimeHome);
        return detectedMajor <= 0 || detectedMajor == expectedMajor;
    }

    // RUNTIME FOLDER CANDIDATES

    private static List<File> getRuntimeCandidates(
            Context context,
            String version
    ) {

        List<File> candidates = new ArrayList<>();

        File files = context.getFilesDir();
        File noBackup = context.getNoBackupFilesDir();
        File external = context.getExternalFilesDir(null);

        File privateRuntimes = context.getDir(
                "runtimes",
                Context.MODE_PRIVATE
        );

        for (String name : getFolderNames(version)) {

            candidates.add(
                    new File(files, "runtimes/" + name)
            );

            candidates.add(
                    new File(files, "java/" + name)
            );

            candidates.add(
                    new File(files, "runtime/" + name)
            );

            candidates.add(
                    new File(noBackup, "runtimes/" + name)
            );

            candidates.add(
                    new File(privateRuntimes, name)
            );

            if (external != null) {

                candidates.add(
                        new File(external, "runtimes/" + name)
                );
            }
        }

        return candidates;
    }

    private static String[] getFolderNames(String version) {

        return new String[]{
                "Internal-" + version,
                version,
                "Java-" + version,
                "java-" + version
        };
    }

    // VERSION NORMALIZATION

    public static int getJavaMajorVersion(String selection) {
        String normalized = normalizeSelection(selection);
        if (!isSupportedVersion(normalized)) {
            return -1;
        }
        return Integer.parseInt(normalized);
    }

    private static boolean isSupportedVersion(String version) {

        for (String supported : SUPPORTED_VERSIONS) {

            if (supported.equals(version)) {
                return true;
            }
        }

        return false;
    }

    private static String normalizeSelection(String selection) {

        if (selection == null || selection.trim().isEmpty()) {
            return "Auto";
        }

        String value = selection.trim();
        String lower = value.toLowerCase(Locale.ROOT);

        if ("auto".equals(lower)) return "Auto";

        if ("8".equals(value)
                || "java 8".equals(lower)
                || "internal-8".equals(lower)) return "8";

        if ("17".equals(value)
                || "java 17".equals(lower)
                || "internal-17".equals(lower)) return "17";

        if ("21".equals(value)
                || "java 21".equals(lower)
                || "internal-21".equals(lower)) return "21";

        if ("25".equals(value)
                || "java 25".equals(lower)
                || "internal-25".equals(lower)) return "25";

        return value;
    }
}

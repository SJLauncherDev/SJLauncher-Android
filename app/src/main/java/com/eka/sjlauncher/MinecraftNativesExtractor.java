package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class MinecraftNativesExtractor {

    private MinecraftNativesExtractor() {
    }

    public static final class Result {
        public final int jarsProcessed;
        public final int filesExtracted;

        public Result(int jarsProcessed, int filesExtracted) {
            this.jarsProcessed = jarsProcessed;
            this.filesExtracted = filesExtracted;
        }
    }

    public static Result extract(
            JSONObject metadata,
            File librariesDirectory,
            File nativesDirectory
    ) throws IOException {

        if (metadata == null) {
            throw new IOException("Minecraft metadata is missing.");
        }

        if (librariesDirectory == null
                || !librariesDirectory.isDirectory()) {
            throw new IOException("Libraries directory does not exist.");
        }

        if (nativesDirectory == null) {
            throw new IOException("Natives directory is missing.");
        }

        if (!nativesDirectory.exists()
                && !nativesDirectory.mkdirs()) {
            throw new IOException("Cannot create natives directory.");
        }

        JSONArray libraries = metadata.optJSONArray("libraries");

        if (libraries == null) {
            return new Result(0, 0);
        }

        /*
         * Standard Minecraft metadata does not provide a guaranteed
         * Android native classifier for any Android ABI.
         *
         * Never extract desktop Linux natives as Android natives.
         */
        if (isAndroid()) {
            return new Result(0, 0);
        }

        String osName = getOsName();
        String arch = getArch();

        Set<String> processedJars = new HashSet<>();
        Set<String> excludedPaths = new HashSet<>();

        int jarsProcessed = 0;
        int filesExtracted = 0;

        for (int i = 0; i < libraries.length(); i++) {

            JSONObject library = libraries.optJSONObject(i);

            if (library == null) {
                continue;
            }

            if (!isAllowed(library, osName, arch)) {
                continue;
            }

            JSONObject natives = library.optJSONObject("natives");

            if (natives == null) {
                continue;
            }

            String template = natives.optString(osName, "");

            if (template.isEmpty()) {
                continue;
            }

            String classifier = template.replace("${arch}", arch);

            JSONObject downloads = library.optJSONObject("downloads");

            JSONObject classifiers = downloads == null
                    ? null
                    : downloads.optJSONObject("classifiers");

            JSONObject artifact = classifiers == null
                    ? null
                    : classifiers.optJSONObject(classifier);

            if (artifact == null) {
                continue;
            }

            String relativePath = artifact.optString("path", "");

            if (relativePath.isEmpty()) {
                continue;
            }

            File jar = resolveInside(
                    librariesDirectory,
                    relativePath
            );

            if (!jar.isFile()) {
                throw new IOException(
                        "Native JAR is missing: "
                                + relativePath
                );
            }

            String canonicalPath = jar.getCanonicalPath();

            if (!processedJars.add(canonicalPath)) {
                continue;
            }

            JSONObject extractConfig =
                    library.optJSONObject("extract");

            JSONArray excludeArray = extractConfig == null
                    ? null
                    : extractConfig.optJSONArray("exclude");

            Set<String> excludes = new HashSet<>();

            if (excludeArray != null) {
                for (int j = 0; j < excludeArray.length(); j++) {

                    String excluded = excludeArray.optString(j, "");

                    if (!excluded.isEmpty()) {
                        excludes.add(excluded);
                    }
                }
            }

            filesExtracted += extractJar(
                    jar,
                    nativesDirectory,
                    excludes,
                    excludedPaths
            );

            jarsProcessed++;
        }

        return new Result(
                jarsProcessed,
                filesExtracted
        );
    }

    private static boolean isAndroid() {

        String runtime = System.getProperty(
                "java.runtime.name", ""
        ).toLowerCase(Locale.ROOT);

        String vm = System.getProperty(
                "java.vm.name", ""
        ).toLowerCase(Locale.ROOT);

        String os = System.getProperty(
                "os.name", ""
        ).toLowerCase(Locale.ROOT);

        return runtime.contains("android")
                || vm.contains("dalvik")
                || vm.contains("art")
                || os.contains("android");
    }

    private static boolean isAllowed(
            JSONObject library,
            String osName,
            String arch) {

        JSONArray rules = library.optJSONArray("rules");

        if (rules == null || rules.length() == 0) {
            return true;
        }

        boolean allowed = false;

        for (int i = 0; i < rules.length(); i++) {

            JSONObject rule = rules.optJSONObject(i);

            if (rule == null) {
                continue;
            }

            JSONObject os = rule.optJSONObject("os");

            boolean matches = true;

            if (os != null) {

                String requiredOs = os.optString("name", "");

                if (!requiredOs.isEmpty()
                        && !requiredOs.equalsIgnoreCase(osName)) {
                    matches = false;
                }

                String requiredArch = os.optString("arch", "");

                if (!requiredArch.isEmpty()
                        && !requiredArch.equalsIgnoreCase(arch)
                        && !requiredArch.equalsIgnoreCase(
                        System.getProperty("os.arch", ""))) {
                    matches = false;
                }
            }

            JSONObject features = rule.optJSONObject("features");

            // Unknown launch features are not assumed to be enabled.
            if (features != null && features.length() > 0) {
                matches = false;
            }

            if (matches) {
                allowed = "allow".equalsIgnoreCase(
                        rule.optString("action", "allow")
                );
            }
        }

        return allowed;
    }

    private static int extractJar(
            File jar,
            File destination,
            Set<String> excludes,
            Set<String> excludedPaths
    ) throws IOException {

        int extracted = 0;

        File root = destination.getCanonicalFile();

        try (InputStream input = new FileInputStream(jar);
             ZipInputStream zip = new ZipInputStream(input)) {

            ZipEntry entry;

            while ((entry = zip.getNextEntry()) != null) {

                try {

                    String name = entry.getName();

                    if (name == null
                            || name.isEmpty()
                            || entry.isDirectory()) {
                        continue;
                    }

                    if (name.startsWith("META-INF/")) {
                        continue;
                    }

                    if (isExcluded(name, excludes)) {
                        continue;
                    }

                    File output = new File(
                            root,
                            name
                    ).getCanonicalFile();

                    String rootPath =
                            root.getPath() + File.separator;

                    if (!output.getPath().startsWith(rootPath)) {
                        throw new IOException(
                                "Unsafe native ZIP path: " + name
                        );
                    }

                    if (excludedPaths.contains(output.getPath())) {
                        continue;
                    }

                    File parent = output.getParentFile();

                    if (parent != null
                            && !parent.exists()
                            && !parent.mkdirs()) {
                        throw new IOException(
                                "Cannot create directory: " + parent
                        );
                    }

                    try (FileOutputStream out =
                                 new FileOutputStream(output)) {

                        byte[] buffer = new byte[8192];

                        int count;

                        while ((count = zip.read(buffer)) != -1) {
                            out.write(buffer, 0, count);
                        }

                        out.flush();
                    }

                    output.setReadable(true, true);
                    output.setWritable(true, true);
                    output.setExecutable(true, true);

                    extracted++;

                } finally {
                    zip.closeEntry();
                }
            }
        }

        return extracted;
    }

    private static boolean isExcluded(
            String path,
            Set<String> excludes) {

        for (String excluded : excludes) {

            if (path.equals(excluded)
                    || path.startsWith(
                    excluded.endsWith("/")
                            ? excluded
                            : excluded + "/")) {
                return true;
            }
        }

        return false;
    }

    private static String getOsName() {

        String os = System.getProperty(
                "os.name", ""
        ).toLowerCase(Locale.ROOT);

        if (os.contains("win")) {
            return "windows";
        }

        if (os.contains("mac") || os.contains("darwin")) {
            return "osx";
        }

        if (os.contains("linux")) {
            return "linux";
        }

        return os;
    }

    private static String getArch() {

        String arch = System.getProperty(
                "os.arch", ""
        ).toLowerCase(Locale.ROOT);

        if (arch.contains("aarch64")
                || arch.contains("arm64")) {
            return "arm64";
        }

        if (arch.contains("64")) {
            return "64";
        }

        return "32";
    }

    private static File resolveInside(
            File base,
            String relativePath
    ) throws IOException {

        File root = base.getCanonicalFile();

        File target = new File(
                root,
                relativePath
        ).getCanonicalFile();

        String rootPath =
                root.getPath() + File.separator;

        if (!target.getPath().startsWith(rootPath)) {
            throw new IOException(
                    "Unsafe native path: " + relativePath
            );
        }

        return target;
    }
}

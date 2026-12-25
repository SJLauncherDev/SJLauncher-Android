package com.eka.sjlauncher;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class RuntimeArchiveInstaller {

    private static final long MAX_EXPANDED_BYTES =
            2L * 1024 * 1024 * 1024;

    private RuntimeArchiveInstaller() {}

    public static final class Result {
        public final boolean success;
        public final String message;
        public final File runtimeHome;

        Result(boolean success, String message, File runtimeHome) {
            this.success = success;
            this.message = message;
            this.runtimeHome = runtimeHome;
        }
    }

    public static Result install(
            Context context,
            File archive,
            int javaMajorVersion) {

        if (context == null || archive == null) {
            return fail("Missing context or archive.");
        }

        if (javaMajorVersion != 8
                && javaMajorVersion != 17
                && javaMajorVersion != 21
                && javaMajorVersion != 25) {
            return fail("Unsupported Java version.");
        }

        if (!archive.isFile() || archive.length() == 0) {
            return fail("Runtime ZIP is missing or empty.");
        }

        File runtimeRoot = new File(
                context.getFilesDir(), "runtimes");

        File staging = new File(
                runtimeRoot, ".staging-" + javaMajorVersion);

        File prepared = new File(
                runtimeRoot, ".prepared-" + javaMajorVersion);

        File destination = new File(
                runtimeRoot, "Internal-" + javaMajorVersion);

        File backup = new File(
                runtimeRoot, ".backup-" + javaMajorVersion);

        boolean oldRuntimeMoved = false;

        try {
            if (!runtimeRoot.isDirectory()
                    && !runtimeRoot.mkdirs()) {
                return fail("Cannot create runtime directory.");
            }

            deleteRecursively(staging);
            deleteRecursively(prepared);

            if (!staging.mkdirs()) {
                return fail("Cannot create staging directory.");
            }

            extractZip(archive, staging);

            File javaExecutable = findJavaExecutable(staging);

            if (javaExecutable == null) {
                return failAndClean(
                        staging, prepared,
                        "ZIP does not contain bin/java.");
            }

            File runtimeHome = javaExecutable.getParentFile();

            if (runtimeHome != null) {
                runtimeHome = runtimeHome.getParentFile();
            }

            if (runtimeHome == null || !runtimeHome.isDirectory()) {
                return failAndClean(
                        staging, prepared,
                        "Invalid runtime directory layout.");
            }

            File jvm = findJvmLibrary(runtimeHome);

            if (jvm == null) {
                return failAndClean(
                        staging, prepared,
                        "libjvm.so not found in runtime archive.");
            }

            /*
             * Prepare the complete runtime OUTSIDE staging.
             * This avoids copying a directory into itself.
             */
            copyDirectory(runtimeHome, prepared);

            File preparedJava = new File(prepared, "bin/java");
            File preparedJvm = findJvmLibrary(prepared);

            if (!preparedJava.isFile() || preparedJvm == null) {
                return failAndClean(
                        staging, prepared,
                        "Prepared runtime validation failed.");
            }

            if (!preparedJava.setExecutable(true, true)
                    && !preparedJava.canExecute()) {
                return failAndClean(
                        staging, prepared,
                        "Cannot mark Java executable.");
            }

            if (!preparedJvm.canRead()) {
                return failAndClean(
                        staging, prepared,
                        "Cannot read libjvm.so.");
            }

            /*
             * Preserve the previous runtime until the new runtime
             * has been extracted and validated.
             */
            deleteRecursively(backup);

            if (destination.exists()) {
                if (!destination.renameTo(backup)) {
                    return failAndClean(
                            staging, prepared,
                            "Cannot back up existing runtime.");
                }

                oldRuntimeMoved = true;
            }

            if (!prepared.renameTo(destination)) {
                if (oldRuntimeMoved && backup.exists()) {
                    backup.renameTo(destination);
                }

                return failAndClean(
                        staging, prepared,
                        "Cannot activate new runtime.");
            }

            File activeJava = new File(destination, "bin/java");
            File activeJvm = findJvmLibrary(destination);

            if (!activeJava.isFile()
                    || !activeJava.canExecute()
                    || activeJvm == null) {

                deleteRecursively(destination);

                if (oldRuntimeMoved && backup.exists()) {
                    backup.renameTo(destination);
                }

                return failAndClean(
                        staging, prepared,
                        "Installed runtime validation failed.");
            }

            deleteRecursively(backup);
            deleteRecursively(staging);
            deleteRecursively(prepared);

            return new Result(
                    true,
                    "Java " + javaMajorVersion
                            + " runtime installed.",
                    destination);

        } catch (Exception e) {
            deleteRecursively(staging);
            deleteRecursively(prepared);

            if (oldRuntimeMoved
                    && !destination.exists()
                    && backup.exists()) {
                backup.renameTo(destination);
            }

            String message = e.getMessage();

            return fail(message == null
                    ? "Runtime installation failed."
                    : message);
        }
    }

    private static void extractZip(
            File archive,
            File destination) throws IOException {

        String canonicalRoot = destination.getCanonicalPath();
        String rootPath = canonicalRoot + File.separator;
        final int maxEntries = 100000;
        int entryCount = 0;
        java.util.Set<String> extractedFiles = new java.util.HashSet<>();

        byte[] buffer = new byte[32768];
        long totalBytes = 0;

        try (ZipInputStream zip = new ZipInputStream(
                new FileInputStream(archive))) {

            ZipEntry entry;

            while ((entry = zip.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > maxEntries) {
                    throw new IOException("Runtime archive contains too many entries.");
                }

                String entryName = entry.getName();
                if (entryName == null || entryName.isEmpty()
                        || entryName.startsWith("/")
                        || entryName.indexOf('\\\\') >= 0
                        || entryName.matches("^[A-Za-z]:.*")) {
                    throw new IOException("Unsafe ZIP entry name.");
                }

                File output = new File(destination, entryName);
                String outputPath = output.getCanonicalPath();

                if (!outputPath.startsWith(rootPath)
                        && !outputPath.equals(canonicalRoot)) {
                    throw new IOException("Unsafe ZIP entry: " + entryName);
                }

                if (!entry.isDirectory()) {
                    if (outputPath.equals(canonicalRoot)
                            || !extractedFiles.add(outputPath)) {
                        throw new IOException(
                                "Duplicate or invalid ZIP file entry: " + entryName);
                    }
                }

                if (entry.isDirectory()) {
                    if (!output.isDirectory() && !output.mkdirs()) {
                        throw new IOException("Cannot create directory.");
                    }
                } else {
                    File parent = output.getParentFile();

                    if (parent != null
                            && !parent.isDirectory()
                            && !parent.mkdirs()) {
                        throw new IOException("Cannot create parent directory.");
                    }

                    if (output.exists() && !output.isFile()) {
                        throw new IOException(
                                "ZIP entry conflicts with an existing directory.");
                    }

                    try (FileOutputStream out = new FileOutputStream(output)) {
                        int count;
                        while ((count = zip.read(buffer)) != -1) {
                            totalBytes += count;
                            if (totalBytes > MAX_EXPANDED_BYTES) {
                                throw new IOException(
                                        "Runtime archive is too large.");
                            }
                            out.write(buffer, 0, count);
                        }
                    }
                }

                zip.closeEntry();
            }
        }
    }

    private static File findJavaExecutable(File root) {
        File direct = new File(root, "bin/java");

        if (direct.isFile()) {
            return direct;
        }

        File[] children = root.listFiles();

        if (children == null) {
            return null;
        }

        for (File child : children) {
            if (child.isDirectory()
                    && !child.getName().startsWith(".")) {

                File result = findJavaExecutable(child);

                if (result != null) {
                    return result;
                }
            }
        }

        return null;
    }

    private static File findJvmLibrary(File home) {
        String[] paths = {
                "lib/server/libjvm.so",
                "lib/client/libjvm.so",
                "lib/aarch64/server/libjvm.so",
                "lib/arm64/server/libjvm.so",
                "lib/arm64-v8a/server/libjvm.so",
                "lib/arm/server/libjvm.so",
                "lib/amd64/server/libjvm.so",
                "lib/x86_64/server/libjvm.so",
                "lib/x86/server/libjvm.so",
                "lib/i386/server/libjvm.so",
                "jre/lib/arm/server/libjvm.so",
                "jre/lib/aarch64/server/libjvm.so",
                "jre/lib/amd64/server/libjvm.so",
                "jre/lib/x86_64/server/libjvm.so",
                "jre/lib/x86/server/libjvm.so"
        };

        for (String path : paths) {
            File file = new File(home, path);

            if (file.isFile()) {
                return file;
            }
        }

        return findFile(home, "libjvm.so");
    }

    private static File findFile(File root, String name) {
        File[] children = root.listFiles();

        if (children == null) {
            return null;
        }

        for (File child : children) {
            if (child.isFile()
                    && child.getName().equals(name)) {
                return child;
            }

            if (child.isDirectory()) {
                File found = findFile(child, name);

                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    private static void copyDirectory(
            File source,
            File destination) throws IOException {

        if (source.isDirectory()) {
            if (!destination.exists()
                    && !destination.mkdirs()) {
                throw new IOException(
                        "Cannot create runtime directory.");
            }

            File[] children = source.listFiles();

            if (children == null) {
                throw new IOException(
                        "Cannot read runtime directory.");
            }

            for (File child : children) {
                copyDirectory(
                        child,
                        new File(destination, child.getName()));
            }

        } else {
            File parent = destination.getParentFile();

            if (parent != null
                    && !parent.isDirectory()
                    && !parent.mkdirs()) {
                throw new IOException(
                        "Cannot create destination directory.");
            }

            try (FileInputStream in =
                         new FileInputStream(source);
                 FileOutputStream out =
                         new FileOutputStream(destination)) {

                byte[] buffer = new byte[32768];
                int count;

                while ((count = in.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                }
            }

            if (source.canExecute()) {
                destination.setExecutable(true, true);
            }
        }
    }

    private static Result failAndClean(
            File staging,
            File prepared,
            String message) {

        deleteRecursively(staging);
        deleteRecursively(prepared);

        return fail(message);
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }

        if (file.isDirectory()) {
            File[] children = file.listFiles();

            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }

        file.delete();
    }

    private static Result fail(String message) {
        return new Result(false, message, null);
    }
}

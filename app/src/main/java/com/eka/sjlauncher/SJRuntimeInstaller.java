package com.eka.sjlauncher;

import android.content.Context;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import android.util.Log;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.tukaani.xz.XZInputStream;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Deque;

public final class SJRuntimeInstaller {

    private static final String TAG = "SJRuntimeInstaller";

    private static final int BUFFER_SIZE = 32768;

    private SJRuntimeInstaller() {
    }

    public static synchronized File install(Context context, int version)
            throws Exception {

        if (context == null) {
            throw new IllegalArgumentException(
                    "Context cannot be null");
        }

        if (version != 8 && version != 17
                && version != 21 && version != 25) {

            throw new IllegalArgumentException(
                    "Unsupported Java version: " + version);
        }

        String architecture =
                JavaRuntimeManager.getDeviceArchitecture();

        String architectureArchiveName = JavaRuntimeManager.getRuntimeArchiveForAbi(
                version, JavaRuntimeManager.getAndroidAbi());
        int expectedElfMachine = JavaRuntimeManager.getElfMachine(architecture);

        File runtimeParent = new File(
                context.getFilesDir(), "runtimes");

        if (!runtimeParent.exists()
                && !runtimeParent.mkdirs()
                && !runtimeParent.isDirectory()) {

            throw new IOException(
                    "Cannot create runtime directory: "
                            + runtimeParent.getAbsolutePath());
        }

        if (!runtimeParent.isDirectory()) {
            throw new IOException(
                    "Runtime path is not a directory: "
                            + runtimeParent.getAbsolutePath());
        }

        File destination = new File(
                runtimeParent, "Internal-" + version);

        File temporary = new File(
                runtimeParent, "Internal-" + version + ".installing");

        File backup = new File(
                runtimeParent, "Internal-" + version + ".backup");

        deleteRecursively(temporary);

        if (pathExists(temporary)) {
            throw new IOException(
                    "Cannot remove temporary runtime: " + temporary);
        }

        if (!temporary.mkdirs()
                && !temporary.isDirectory()) {

            throw new IOException(
                    "Cannot create temporary runtime: " + temporary);
        }

        boolean oldRuntimeMoved = false;
        boolean newRuntimeInstalled = false;

        try {

            Log.i(TAG,
                    "Installing Java " + version
                            + " for architecture " + architecture);

            File downloadedArchives =
                    SJBundledAssetInstaller.loadBundledRuntimeArchives(
                            context, version);

            if (downloadedArchives == null
                    || !downloadedArchives.isDirectory()) {

                throw new IOException(
                        "Runtime archive directory is invalid");
            }

            File universalArchive = new File(
                    downloadedArchives, "universal.tar.xz");

            File architectureArchive = new File(
                    downloadedArchives,
                    architectureArchiveName);

            requireArchive(universalArchive);
            requireArchive(architectureArchive);

            // Universal runtime files.
            extractArchive(universalArchive, temporary);

            // Architecture-specific native files.
            extractArchive(architectureArchive, temporary);

            makeExecutables(temporary);

            File java = findFile(temporary, "java", "bin");
            File jvm = findFile(temporary, "libjvm.so", null);
            File libNet = RuntimeCompat.findRuntimeLibrary(
                    temporary, "libnet.so");
            File libNio = RuntimeCompat.findRuntimeLibrary(
                    temporary, "libnio.so");

            // Verify the extracted payload's own release metadata when
            // available. This prevents a correctly checksummed but wrongly
            // versioned archive from being published as another Java major.
            int detectedJavaMajor = RuntimeCompat.detectJavaMajor(temporary);
            if (detectedJavaMajor > 0 && detectedJavaMajor != version) {
                throw new IOException(
                        "Bundled Java runtime version mismatch. Expected Java "
                                + version + " but archive contains Java "
                                + detectedJavaMajor);
            }

            if (java == null || jvm == null
                    || libNet == null || libNio == null) {
                throw new IOException(
                        "Runtime files missing. Java=" + java
                                + ", JVM=" + jvm
                                + ", libnet=" + libNet
                                + ", libnio=" + libNio);
            }

            if (!java.setExecutable(true, false)
                    && !java.canExecute()) {

                throw new IOException(
                        "Cannot make Java executable: " + java);
            }

            validateElfArchitecture(
                    java, expectedElfMachine);

            validateElfArchitecture(
                    jvm, expectedElfMachine);
            validateElfArchitecture(
                    libNet, expectedElfMachine);
            validateElfArchitecture(
                    libNio, expectedElfMachine);

            deleteRecursively(backup);

            if (pathExists(backup)) {
                throw new IOException(
                        "Cannot remove previous backup: " + backup);
            }

            if (pathExists(destination)) {

                if (!destination.renameTo(backup)) {
                    throw new IOException(
                            "Cannot move existing runtime to backup: "
                                    + destination);
                }

                oldRuntimeMoved = true;
            }

            if (!temporary.renameTo(destination)) {
                throw new IOException(
                        "Cannot move extracted runtime into place: "
                                + destination);
            }

            newRuntimeInstalled = true;

            File installedJava =
                    findFile(destination, "java", "bin");

            File installedJvm =
                    findFile(destination, "libjvm.so", null);

            if (installedJava == null || installedJvm == null) {
                throw new IOException(
                        "Installed runtime validation failed");
            }

            if (!installedJava.setExecutable(true, false)
                    && !installedJava.canExecute()) {

                throw new IOException(
                        "Installed Java is not executable: "
                                + installedJava);
            }

            validateElfArchitecture(
                    installedJava, expectedElfMachine);

            validateElfArchitecture(
                    installedJvm, expectedElfMachine);

            if (!RuntimeCompat.isRuntimeInstalledForJava(
                    String.valueOf(version),
                    destination,
                    version)) {
                throw new IOException(
                        "Installed Java " + version
                                + " runtime is incomplete or incompatible "
                                + "(check libnet.so, libnio.so and Java modules)");
            }

            if (oldRuntimeMoved) {

                deleteRecursively(backup);

                if (pathExists(backup)) {
                    Log.w(TAG,
                            "Old runtime backup remains: " + backup);
                }
            }

            Log.i(TAG,
                    "Java " + version
                            + " installed successfully: "
                            + destination.getAbsolutePath());

            return destination;

        } catch (Exception e) {

            Log.e(TAG,
                    "Java " + version + " installation failed", e);

            deleteRecursively(temporary);

            if (newRuntimeInstalled) {
                deleteRecursively(destination);
            }

            if (oldRuntimeMoved && pathExists(backup)) {

                if (!destination.renameTo(
                        new File(runtimeParent,
                                "Internal-" + version + ".failed"))) {

                    deleteRecursively(destination);
                }

                if (!backup.renameTo(destination)) {

                    Log.e(TAG,
                            "Could not restore previous runtime: "
                                    + backup);

                } else {

                    Log.i(TAG,
                            "Previous runtime restored: "
                                    + destination);
                }
            }

            throw e;
        }
    }

    private static void requireArchive(File archive)
            throws IOException {

        if (archive == null
                || !archive.isFile()
                || archive.length() <= 0) {

            throw new IOException(
                    "Runtime archive missing or empty: " + archive);
        }
    }

    private static void validateElfArchitecture(
            File file,
            int expectedMachine) throws IOException {

        if (file == null || !file.isFile()) {
            throw new IOException(
                    "ELF file missing: " + file);
        }

        byte[] header = new byte[20];

        try (FileInputStream input =
                     new FileInputStream(file)) {

            int offset = 0;

            while (offset < header.length) {

                int count = input.read(
                        header, offset, header.length - offset);

                if (count == -1) {
                    break;
                }

                offset += count;
            }

            if (offset < header.length) {
                throw new IOException(
                        "Incomplete ELF header: " + file);
            }
        }

        if ((header[0] & 0xFF) != 0x7F
                || header[1] != 'E'
                || header[2] != 'L'
                || header[3] != 'F') {

            throw new IOException(
                    "Invalid ELF file: " + file);
        }

        // The ELF class must match the Android process bitness.
        int expectedClass = (expectedMachine == 183
                || expectedMachine == 62) ? 2 : 1;
        if ((header[4] & 0xFF) != expectedClass) {
            throw new IOException(
                    "ELF class mismatch: " + file
                            + ", expected " + (expectedClass == 2 ? "64-bit" : "32-bit"));
        }

        // ELF data encoding: little endian.
        if ((header[5] & 0xFF) != 1) {
            throw new IOException(
                    "Unsupported ELF byte order: " + file);
        }

        int machine =
                (header[18] & 0xFF)
                        | ((header[19] & 0xFF) << 8);

        if (machine != expectedMachine) {
            throw new IOException(
                    "Architecture mismatch: " + file
                            + ", expected ELF machine "
                            + expectedMachine
                            + ", found " + machine);
        }
    }

    private static void extractArchive(
            File archiveFile,
            File destination) throws Exception {

        requireArchive(archiveFile);

        String rootPath =
                destination.getCanonicalPath();

        Log.i(TAG,
                "Extracting runtime archive: " + archiveFile);

        final int maxEntries = 100000;
        final long maxExpandedBytes = 2L * 1024 * 1024 * 1024;
        int entryCount = 0;
        long totalExpandedBytes = 0;
        java.util.Set<String> materializedPaths = new java.util.HashSet<>();

        try (
                InputStream input =
                        new FileInputStream(archiveFile);

                BufferedInputStream buffered =
                        new BufferedInputStream(input);

                XZInputStream xz =
                        new XZInputStream(buffered);

                TarArchiveInputStream tar =
                        new TarArchiveInputStream(xz)
        ) {

            TarArchiveEntry entry;

            byte[] buffer = new byte[BUFFER_SIZE];

            while ((entry = tar.getNextTarEntry()) != null) {
                entryCount++;
                if (entryCount > maxEntries) {
                    throw new IOException("Runtime TAR contains too many entries.");
                }

                String entryName =
                        normalizeArchivePath(entry.getName());

                if (entryName == null) {
                    continue;
                }

                File output =
                        new File(destination, entryName);

                String outputPath =
                        output.getCanonicalPath();

                if (!outputPath.startsWith(
                        rootPath + File.separator)) {

                    throw new IOException(
                            "Invalid archive entry: "
                                    + entry.getName());
                }

                if (entry.isDirectory()) {

                    if (materializedPaths.contains(outputPath)
                            && !output.isDirectory()) {
                        throw new IOException(
                                "TAR path conflicts with an existing file: " + entryName);
                    }

                    if (!output.exists()
                            && !output.mkdirs()
                            && !output.isDirectory()) {

                        throw new IOException(
                                "Cannot create directory: " + output);
                    }

                    continue;
                }

                if (!materializedPaths.add(outputPath)) {
                    throw new IOException(
                            "Duplicate TAR entry: " + entryName);
                }

                if (entry.isSymbolicLink()) {

                    createSafeSymlink(
                            destination,
                            output,
                            entryName,
                            entry.getLinkName());

                    continue;
                }

                if (!entry.isFile()) {
                    throw new IOException(
                            "Unsupported TAR entry type: " + entryName);
                }

                long declaredSize = entry.getSize();
                if (declaredSize < 0
                        || declaredSize > maxExpandedBytes
                        || totalExpandedBytes > maxExpandedBytes - declaredSize) {
                    throw new IOException("Runtime TAR exceeds extraction size limit.");
                }
                totalExpandedBytes += declaredSize;

                File parent = output.getParentFile();

                if (parent != null
                        && !parent.exists()
                        && !parent.mkdirs()
                        && !parent.isDirectory()) {

                    throw new IOException(
                            "Cannot create parent directory: "
                                    + parent);
                }

                long remaining = entry.getSize();

                if (remaining < 0) {
                    throw new IOException(
                            "Invalid TAR entry size: " + entryName);
                }

                try (
                        BufferedOutputStream out =
                                new BufferedOutputStream(
                                        new FileOutputStream(output))
                ) {

                    while (remaining > 0) {

                        int count = tar.read(
                                buffer,
                                0,
                                (int) Math.min(
                                        buffer.length, remaining));

                        if (count == -1) {
                            throw new IOException(
                                    "Unexpected end of TAR entry: "
                                            + entryName);
                        }

                        out.write(buffer, 0, count);
                        remaining -= count;
                    }
                }

                if ((entry.getMode() & 0111) != 0) {
                    output.setExecutable(true, false);
                }

                if ((entry.getMode() & 0444) == 0) {
                    output.setReadable(true, false);
                }
            }
        }
    }

    private static String normalizeArchivePath(
            String path) throws IOException {

        if (path == null || path.isEmpty()) {
            return null;
        }

        if (path.startsWith("/")
                || path.indexOf('\\') >= 0) {

            throw new IOException(
                    "Invalid archive entry: " + path);
        }

        String[] parts = path.split("/");
        Deque<String> clean = new ArrayDeque<>();

        for (String part : parts) {

            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }

            if ("..".equals(part)) {
                throw new IOException(
                        "Invalid archive entry: " + path);
            }

            clean.addLast(part);
        }

        if (clean.isEmpty()) {
            return null;
        }

        StringBuilder result = new StringBuilder();

        for (String part : clean) {

            if (result.length() > 0) {
                result.append('/');
            }

            result.append(part);
        }

        return result.toString();
    }

    private static void createSafeSymlink(
            File root,
            File link,
            String linkRelativePath,
            String target) throws Exception {

        if (target == null || target.isEmpty()) {
            throw new IOException(
                    "Empty symbolic link target");
        }

        if (target.startsWith("/")
                || target.indexOf('\\') >= 0) {

            throw new IOException(
                    "Invalid symbolic link target: " + target);
        }

        File parent = link.getParentFile();

        if (parent == null) {
            throw new IOException(
                    "Invalid symbolic link");
        }

        if (!parent.exists()
                && !parent.mkdirs()
                && !parent.isDirectory()) {

            throw new IOException(
                    "Cannot create symbolic link parent: "
                            + parent);
        }

        String parentRelative = "";

        int slash =
                linkRelativePath.lastIndexOf('/');

        if (slash >= 0) {
            parentRelative =
                    linkRelativePath.substring(0, slash);
        }

        String combined = parentRelative.isEmpty()
                ? target
                : parentRelative + "/" + target;

        Deque<String> parts = new ArrayDeque<>();

        for (String part : combined.split("/")) {

            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }

            if ("..".equals(part)) {

                if (parts.isEmpty()) {
                    throw new IOException(
                            "Symbolic link escapes runtime: "
                                    + target);
                }

                parts.removeLast();

            } else {
                parts.addLast(part);
            }
        }

        StringBuilder resolved = new StringBuilder();

        for (String part : parts) {

            if (resolved.length() > 0) {
                resolved.append('/');
            }

            resolved.append(part);
        }

        File resolvedTarget =
                new File(root, resolved.toString());

        String rootPath = root.getCanonicalPath();

        String targetPath =
                resolvedTarget.getCanonicalPath();

        if (!targetPath.equals(rootPath)
                && !targetPath.startsWith(
                        rootPath + File.separator)) {

            throw new IOException(
                    "Symbolic link escapes runtime: " + target);
        }

        if (pathExists(link)) {
            throw new IOException(
                    "Symbolic link destination already exists: "
                            + link);
        }

        try {

            Os.symlink(
                    target,
                    link.getAbsolutePath());

            Log.d(TAG,
                    "Created symlink: "
                            + linkRelativePath + " -> " + target);

        } catch (ErrnoException e) {

            throw new IOException(
                    "Cannot create symbolic link: "
                            + linkRelativePath + " -> " + target,
                    e);
        }
    }

    private static File findFile(
            File root,
            String fileName,
            String requiredParent) {

        if (root == null || !root.isDirectory()) {
            return null;
        }

        File[] children = root.listFiles();

        if (children == null) {
            return null;
        }

        for (File child : children) {

            if (child.isFile()
                    && fileName.equals(child.getName())) {

                if (requiredParent == null
                        || (child.getParentFile() != null
                        && requiredParent.equals(
                                child.getParentFile().getName()))) {

                    return child;
                }
            }
        }

        for (File child : children) {

            if (child.isDirectory()) {

                File found = findFile(
                        child,
                        fileName,
                        requiredParent);

                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    private static void makeExecutables(File root) {

        if (root == null || !root.exists()) {
            return;
        }

        File[] files = root.listFiles();

        if (files == null) {
            return;
        }

        for (File file : files) {

            if (file.isDirectory()) {

                makeExecutables(file);

            } else if ("java".equals(file.getName())) {

                file.setExecutable(true, false);
            }
        }
    }

    private static boolean pathExists(File file) {

        if (file == null) {
            return false;
        }

        try {

            Os.lstat(file.getAbsolutePath());
            return true;

        } catch (ErrnoException e) {

            if (e.errno == OsConstants.ENOENT) {
                return false;
            }

            Log.e(TAG,
                    "Cannot inspect path: "
                            + file.getAbsolutePath(),
                    e);

            return true;
        }
    }

    private static void deleteRecursively(File file) {

        if (file == null) {
            return;
        }

        final StructStat stat;

        try {

            stat = Os.lstat(file.getAbsolutePath());

        } catch (ErrnoException e) {

            if (e.errno != OsConstants.ENOENT) {

                Log.e(TAG,
                        "Cannot inspect for deletion: "
                                + file.getAbsolutePath(),
                        e);
            }

            return;
        }

        if (OsConstants.S_ISDIR(stat.st_mode)) {

            File[] children = file.listFiles();

            if (children != null) {

                for (File child : children) {
                    deleteRecursively(child);
                }
            }

            File[] remaining = file.listFiles();

            if (remaining != null && remaining.length > 0) {

                Log.e(TAG,
                        "Directory still contains files: " + file);

                return;
            }
        }

        if (!file.delete() && pathExists(file)) {

            Log.e(TAG,
                    "Cannot delete: "
                            + file.getAbsolutePath());

        } else {

            Log.d(TAG,
                    "Deleted: "
                            + file.getAbsolutePath());
        }
    }
}

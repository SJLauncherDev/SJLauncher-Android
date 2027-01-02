package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.*;

public class SJHEResourceInstallationManagerTest {

    @Test
    public void extractsRequiredHorizonResources() throws Exception {
        File destination = tempDirectory();
        try {
            byte[] archive = zip(
                    "attributes.json", "{}",
                    "registries.json", "{}",
                    "data/example.txt", "resource");
            SJHEResourceInstallationManager.extractArchive(
                    new ByteArrayInputStream(archive), destination);
            SJHEResourceInstallationManager.verifyRequired(destination);
            assertTrue(new File(destination, "attributes.json").isFile());
            assertTrue(new File(destination, "registries.json").isFile());
            assertEquals("resource", read(new File(destination, "data/example.txt")));
        } finally {
            deleteRecursively(destination);
        }
    }

    @Test
    public void rejectsArchiveMissingRequiredResource() throws Exception {
        File destination = tempDirectory();
        try {
            byte[] archive = zip("attributes.json", "{}");
            SJHEResourceInstallationManager.extractArchive(
                    new ByteArrayInputStream(archive), destination);
            try {
                SJHEResourceInstallationManager.verifyRequired(destination);
                fail("Archive without registries.json must be rejected.");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("registries.json"));
            }
        } finally {
            deleteRecursively(destination);
        }
    }

    @Test
    public void rejectsParentTraversalEntry() throws Exception {
        File destination = tempDirectory();
        File escaped = new File(destination.getParentFile(), "sjhe-test-escape.txt");
        try {
            byte[] archive = zip("../sjhe-test-escape.txt", "blocked");
            try {
                SJHEResourceInstallationManager.extractArchive(
                        new ByteArrayInputStream(archive), destination);
                fail("Traversal entry must be rejected.");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("Unsafe")
                        || expected.getMessage().contains("escapes"));
            }
            assertFalse(escaped.exists());
        } finally {
            deleteRecursively(destination);
            if (escaped.exists()) escaped.delete();
        }
    }

    @Test
    public void rejectsAbsoluteArchiveEntry() throws Exception {
        File destination = tempDirectory();
        try {
            byte[] archive = zip("/tmp/sjhe-test-absolute.txt", "blocked");
            try {
                SJHEResourceInstallationManager.extractArchive(
                        new ByteArrayInputStream(archive), destination);
                fail("Absolute entry must be rejected.");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("Invalid"));
            }
        } finally {
            deleteRecursively(destination);
        }
    }

    @Test
    public void rejectsDuplicateArchiveEntry() throws Exception {
        File destination = tempDirectory();
        try {
            byte[] archive = duplicateEntryZip();
            try {
                SJHEResourceInstallationManager.extractArchive(
                        new ByteArrayInputStream(archive), destination);
                fail("Duplicate archive entries must be rejected.");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("Duplicate"));
            }
        } finally {
            deleteRecursively(destination);
        }
    }

    @Test
    public void rejectsBackslashArchivePath() throws Exception {
        File destination = tempDirectory();
        try {
            byte[] archive = zip("folder\\\\resource.txt", "blocked");
            try {
                SJHEResourceInstallationManager.extractArchive(
                        new ByteArrayInputStream(archive), destination);
                fail("Backslash archive paths must be rejected.");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("Invalid"));
            }
        } finally {
            deleteRecursively(destination);
        }
    }

    @Test
    public void rollbackRemovesOnlyNewlyCreatedResources() throws Exception {
        File root = tempDirectory();
        File nested = new File(root, "new-directory");
        File created = new File(nested, "new-resource.txt");
        try {
            assertTrue(nested.mkdir());
            assertTrue(created.createNewFile());
            java.util.Set<File> createdPaths = new java.util.HashSet<>();
            createdPaths.add(nested);
            createdPaths.add(created);

            SJHEResourceInstallationManager.rollbackCreated(createdPaths);

            assertFalse(created.exists());
            assertFalse(nested.exists());
        } finally {
            deleteRecursively(root);
        }
    }

    @Test
    public void rejectsSymbolicLinkInExistingDestination() throws Exception {
        File source = tempDirectory();
        File destination = tempDirectory();
        File outside = new File(destination.getParentFile(),
                "sjhe-resource-outside-" + System.nanoTime() + ".txt");
        File link = new File(destination, "linked-resource.txt");
        try {
            write(new File(source, "linked-resource.txt"), "new");
            write(outside, "keep");
            java.nio.file.Files.createSymbolicLink(link.toPath(), outside.toPath());

            try {
                SJHEResourceInstallationManager.mergeWithoutOverwrite(
                        source, destination, new java.util.HashSet<File>());
                fail("A symbolic-link destination must be rejected.");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("symbolic link"));
            }
            assertEquals("keep", read(outside));
        } finally {
            deleteRecursively(source);
            deleteRecursively(destination);
            if (outside.exists()) outside.delete();
        }
    }

    private static void write(File file, String value) throws IOException {
        try (java.io.FileOutputStream output = new java.io.FileOutputStream(file)) {
            output.write(value.getBytes("UTF-8"));
        }
    }

    @Test
    public void rejectsSymbolicLinkDestinationRoot() throws Exception {
        File source = tempDirectory();
        File outside = tempDirectory();
        File link = new File(outside.getParentFile(),
                "sjhe-resource-root-link-" + System.nanoTime());
        try {
            write(new File(source, "resource.txt"), "data");
            java.nio.file.Files.createSymbolicLink(link.toPath(), outside.toPath());
            try {
                SJHEResourceInstallationManager.mergeWithoutOverwrite(
                        source, link, new java.util.HashSet<File>());
                fail("A symbolic-link destination root must be rejected.");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("symbolic link"));
            }
            assertFalse(new File(outside, "resource.txt").exists());
        } finally {
            deleteRecursively(source);
            deleteRecursively(outside);
            if (link.exists()) link.delete();
        }
    }

    private static byte[] duplicateEntryZip() throws IOException {
        byte[] archive = zip("first.txt", "one", "other.txt", "two");
        byte[] from = "other.txt".getBytes("UTF-8");
        byte[] to = "first.txt".getBytes("UTF-8");
        for (int i = 0; i <= archive.length - from.length; i++) {
            boolean match = true;
            for (int j = 0; j < from.length; j++) {
                if (archive[i + j] != from[j]) { match = false; break; }
            }
            if (match) System.arraycopy(to, 0, archive, i, to.length);
        }
        return archive;
    }

    private static byte[] zip(String... pairs) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (int i = 0; i < pairs.length; i += 2) {
                zip.putNextEntry(new ZipEntry(pairs[i]));
                zip.write(pairs[i + 1].getBytes("UTF-8"));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static File tempDirectory() {
        File directory = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-resource-test-" + System.nanoTime());
        assertTrue(directory.mkdirs());
        return directory;
    }

    private static String read(File file) throws IOException {
        byte[] bytes = new byte[(int) file.length()];
        try (java.io.FileInputStream input = new java.io.FileInputStream(file)) {
            int offset = 0;
            while (offset < bytes.length) {
                int count = input.read(bytes, offset, bytes.length - offset);
                if (count < 0) break;
                offset += count;
            }
            return new String(bytes, 0, offset, "UTF-8");
        }
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) deleteRecursively(child);
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}

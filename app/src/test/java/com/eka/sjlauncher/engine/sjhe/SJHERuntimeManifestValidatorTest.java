package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.security.MessageDigest;

import static org.junit.Assert.*;

public class SJHERuntimeManifestValidatorTest {

    @Test public void validatesMatchingManifestWithoutApprovingLaunch() throws Exception {
        File root = createTempDirectory();
        try {
            byte[] payload = "sjhe-runtime-payload".getBytes("UTF-8");
            writeBytes(new File(root, "lib/runtime.so"), payload);
            writeManifest(root, "26.3", "arm64-v8a", "lib/runtime.so", sha256(payload));

            SJHERuntimeManifestValidator.Result result =
                    SJHERuntimeManifestValidator.validate(root, "26.3", "arm64-v8a");

            assertEquals(SJHERuntimeManifestValidator.Status.CHECKSUMS_MATCHED_UNTRUSTED,
                    result.getStatus());
            assertEquals(1, result.getCheckedFiles());
            assertTrue(result.areChecksumsMatched());
            assertFalse(result.isLaunchApproved());
        } finally {
            deleteRecursively(root);
        }
    }

    @Test public void rejectsVersionAndAbiMismatch() throws Exception {
        File root = createTempDirectory();
        try {
            byte[] payload = "runtime".getBytes("UTF-8");
            writeBytes(new File(root, "lib/runtime.so"), payload);
            writeManifest(root, "26.3", "arm64-v8a", "lib/runtime.so", sha256(payload));

            assertEquals(SJHERuntimeManifestValidator.Status.VERSION_MISMATCH,
                    SJHERuntimeManifestValidator.validate(root, "26.4", "arm64-v8a").getStatus());
            assertEquals(SJHERuntimeManifestValidator.Status.ABI_MISMATCH,
                    SJHERuntimeManifestValidator.validate(root, "26.3", "x86_64").getStatus());
        } finally {
            deleteRecursively(root);
        }
    }

    @Test public void detectsChecksumMismatchAndMissingFile() throws Exception {
        File root = createTempDirectory();
        try {
            byte[] payload = "runtime".getBytes("UTF-8");
            writeBytes(new File(root, "lib/runtime.so"), payload);
            writeManifest(root, "26.3", "arm64-v8a", "lib/runtime.so", repeat('0', 64));
            assertEquals(SJHERuntimeManifestValidator.Status.CHECKSUM_MISMATCH,
                    SJHERuntimeManifestValidator.validate(root, "26.3", "arm64-v8a").getStatus());

            writeManifest(root, "26.3", "arm64-v8a", "lib/missing.so", repeat('0', 64));
            assertEquals(SJHERuntimeManifestValidator.Status.FILE_MISSING,
                    SJHERuntimeManifestValidator.validate(root, "26.3", "arm64-v8a").getStatus());
        } finally {
            deleteRecursively(root);
        }
    }

    @Test public void acceptsMetadataOnlyProfileWithoutApprovingLaunch() throws Exception {
        File root = createTempDirectory();
        try {
            FileWriter writer = new FileWriter(new File(root, "profile.properties"));
            try {
                writer.write("schema=1\nversion=26.4\nabi=x86\nfiles.count=0\n");
            } finally { writer.close(); }
            SJHERuntimeManifestValidator.Result result =
                    SJHERuntimeManifestValidator.validate(root, "26.4", "x86");
            assertEquals(SJHERuntimeManifestValidator.Status.PROFILE_METADATA_ONLY,
                    result.getStatus());
            assertEquals(0, result.getCheckedFiles());
            assertFalse(result.areChecksumsMatched());
            assertFalse(result.isLaunchApproved());
        } finally { deleteRecursively(root); }
    }

    @Test public void rejectsPathTraversal() throws Exception {
        File root = createTempDirectory();
        try {
            writeManifest(root, "26.3", "arm64-v8a", "../outside.so", repeat('0', 64));
            assertEquals(SJHERuntimeManifestValidator.Status.INVALID_FILE_ENTRY,
                    SJHERuntimeManifestValidator.validate(root, "26.3", "arm64-v8a").getStatus());
        } finally {
            deleteRecursively(root);
        }
    }

    private static void writeManifest(File root, String version, String abi,
                                      String path, String digest) throws IOException {
        File manifest = new File(root, "profile.properties");
        FileWriter writer = new FileWriter(manifest);
        try {
            writer.write("schema=1\n");
            writer.write("version=" + version + "\n");
            writer.write("abi=" + abi + "\n");
            writer.write("files.count=1\n");
            writer.write("files.0.path=" + path + "\n");
            writer.write("files.0.sha256=" + digest + "\n");
        } finally {
            writer.close();
        }
    }

    private static String sha256(byte[] payload) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(payload);
        StringBuilder value = new StringBuilder();
        for (byte item : digest) value.append(String.format("%02x", item & 0xff));
        return value.toString();
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }

    private static File createTempDirectory() throws IOException {
        File root = File.createTempFile("sjhe-manifest-", "-test");
        if (!root.delete() || !root.mkdirs()) throw new IOException("Cannot create test directory");
        return root;
    }

    private static void writeBytes(File file, byte[] bytes) throws IOException {
        File parent = file.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create parent");
        FileOutputStream output = new FileOutputStream(file);
        try { output.write(bytes); } finally { output.close(); }
    }

    private static void deleteRecursively(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) deleteRecursively(child);
        }
        file.delete();
    }
}

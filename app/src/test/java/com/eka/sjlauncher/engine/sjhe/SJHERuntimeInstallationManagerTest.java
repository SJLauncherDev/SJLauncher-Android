package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.security.MessageDigest;
import static org.junit.Assert.*;

public class SJHERuntimeInstallationManagerTest {
    @Test public void installsManifestVerifiedPayloadWithoutApprovingLaunch()
            throws Exception {
        File root = temp("root");
        File staged = temp("staged");
        try {
            byte[] payload = "SJHE test payload".getBytes("UTF-8");
            writeBytes(new File(staged, "lib/runtime.so"), payload);
            writeManifest(staged, "26.3", "arm64-v8a", sha256(payload));
            SJHERuntimeInstallationManager.Result result =
                    SJHERuntimeInstallationManager.install(
                            staged, root, "26.3", "arm64-v8a");
            assertEquals(
                    SJHERuntimeInstallationManager.Status.INSTALLED_CHECKSUMS_MATCHED_UNTRUSTED,
                    result.getStatus());
            assertTrue(result.isInstalled());
            assertFalse(result.isNativeLaunchAllowed());
            assertTrue(new File(root,
                    "horizon/26.3/arm64-v8a/lib/runtime.so").isFile());
        } finally {
            deleteRecursively(root);
            deleteRecursively(staged);
        }
    }

    @Test public void rejectsMetadataOnlyProfile() throws Exception {
        File root = temp("root");
        File staged = temp("staged");
        try {
            writeManifest(staged, "26.3", "arm64-v8a", null);
            SJHERuntimeInstallationManager.Result result =
                    SJHERuntimeInstallationManager.install(
                            staged, root, "26.3", "arm64-v8a");
            assertEquals(SJHERuntimeInstallationManager.Status.SOURCE_INVALID,
                    result.getStatus());
        } finally {
            deleteRecursively(root);
            deleteRecursively(staged);
        }
    }

    @Test public void refusesToOverwriteExistingRuntime() throws Exception {
        File root = temp("root");
        File staged = temp("staged");
        try {
            File existing = new File(root, "horizon/26.3/arm64-v8a");
            assertTrue(existing.mkdirs());
            byte[] payload = "replacement must not happen".getBytes("UTF-8");
            writeBytes(new File(staged, "lib/runtime.so"), payload);
            writeManifest(staged, "26.3", "arm64-v8a", sha256(payload));
            SJHERuntimeInstallationManager.Result result =
                    SJHERuntimeInstallationManager.install(
                            staged, root, "26.3", "arm64-v8a");
            assertEquals(
                    SJHERuntimeInstallationManager.Status.DESTINATION_ALREADY_EXISTS,
                    result.getStatus());
        } finally {
            deleteRecursively(root);
            deleteRecursively(staged);
        }
    }

    private static File temp(String name) {
        File file = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-install-" + name + "-" + System.nanoTime());
        assertTrue(file.mkdirs());
        return file;
    }

    private static void writeManifest(File dir, String version, String abi,
                                      String digest) throws Exception {
        File manifest = new File(dir, "profile.properties");
        FileWriter writer = new FileWriter(manifest);
        try {
            if (digest == null) {
                writer.write("schema=1\nversion=" + version + "\nabi=" + abi
                        + "\nfiles.count=0\nprofile.state=metadata-only\n");
            } else {
                writer.write("schema=1\nversion=" + version + "\nabi=" + abi
                        + "\nfiles.count=1\nfiles.0.path=lib/runtime.so"
                        + "\nfiles.0.sha256=" + digest + "\n");
            }
        } finally {
            writer.close();
        }
    }

    private static void writeBytes(File file, byte[] bytes) throws Exception {
        assertTrue(file.getParentFile().mkdirs());
        FileOutputStream output = new FileOutputStream(file);
        try { output.write(bytes); } finally { output.close(); }
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder value = new StringBuilder();
        for (byte b : digest) value.append(String.format("%02x", b & 0xff));
        return value.toString();
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        file.delete();
    }
}

package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import static org.junit.Assert.*;

public class SJHERuntimeCompatibilityResolverTest {

    @Test public void rejectsUnknownVersionAndAbi() {
        File root = new File("build/test-runtime-root");
        assertEquals(SJHERuntimeCompatibilityResolver.Status.UNSUPPORTED_VERSION,
                SJHERuntimeCompatibilityResolver.resolve(root, "26.5", "arm64-v8a").getStatus());
        assertEquals(SJHERuntimeCompatibilityResolver.Status.UNSUPPORTED_ABI,
                SJHERuntimeCompatibilityResolver.resolve(root, "26.3", "riscv64").getStatus());
    }

    @Test public void requiresReadableRuntimeRoot() {
        assertEquals(SJHERuntimeCompatibilityResolver.Status.INVALID_RUNTIME_ROOT,
                SJHERuntimeCompatibilityResolver.resolve(null, "26.3", "arm64-v8a").getStatus());
    }

    @Test public void allFourAbiProfilesRemainMetadataOnlyUntilPayloadIsVerified()
            throws IOException {
        String[] abis = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"};
        File root = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-runtime-abi-profile-test-" + System.nanoTime());
        assertTrue(root.mkdirs());
        try {
            for (String abi : abis) {
                File directory = new File(new File(new File(root, "horizon"), "26.3"), abi);
                assertTrue(directory.mkdirs());
                FileWriter writer = new FileWriter(new File(directory, "profile.properties"));
                try {
                    writer.write("schema=1\\nversion=26.3\\nabi=" + abi
                            + "\\nfiles.count=0\\nprofile.state=metadata-only\\n");
                } finally {
                    writer.close();
                }
                SJHERuntimeCompatibilityResolver.Resolution resolution =
                        SJHERuntimeCompatibilityResolver.resolve(root, "26.3", abi);
                assertEquals(SJHERuntimeCompatibilityResolver.Status.PROFILE_METADATA_ONLY,
                        resolution.getStatus());
                assertFalse(resolution.isRuntimePresent());
            }
        } finally {
            deleteRecursively(root);
        }
    }

    @Test public void missingPayloadDoesNotBecomeReady() {
        File root = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-runtime-resolver-test-root");
        if (!root.isDirectory()) assertTrue(root.mkdirs());
        assertEquals(SJHERuntimeCompatibilityResolver.Status.RUNTIME_NOT_INSTALLED,
                SJHERuntimeCompatibilityResolver.resolve(root, "26.4.1", "arm64-v8a").getStatus());
    }
    private static void deleteRecursively(File file) throws IOException {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) {
                throw new IOException("Unable to list directory: " + file);
            }
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        if (!file.delete()) {
            throw new IOException("Unable to delete: " + file);
        }
    }

}

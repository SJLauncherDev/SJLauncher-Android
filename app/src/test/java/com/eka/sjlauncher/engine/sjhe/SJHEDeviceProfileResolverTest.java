package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import static org.junit.Assert.*;

public class SJHEDeviceProfileResolverTest {
    @Test public void choosesFirstSupportedDeviceAbiAndResolvesExactProfile()
            throws IOException {
        File root = createMetadataProfile("26.3", "arm64-v8a");
        try {
            SJHEDeviceProfileResolver.Result result =
                    SJHEDeviceProfileResolver.resolve(root, "26.3",
                            new String[]{"unknown", "arm64-v8a", "x86_64"});
            assertEquals(SJHEDeviceProfileResolver.Status.PROFILE_RESOLVED,
                    result.getStatus());
            assertEquals("arm64-v8a", result.getAbi());
            assertEquals(SJHERuntimeCompatibilityResolver.Status.PROFILE_METADATA_ONLY,
                    result.getRuntimeResolution().getStatus());
            assertFalse(result.isNativeLaunchAllowed());
        } finally {
            deleteRecursively(root);
        }
    }

    @Test public void reportsNoCompatibleAbiWithoutCallingRuntimeResolver() {
        SJHEDeviceProfileResolver.Result result =
                SJHEDeviceProfileResolver.resolve(null, "26.3",
                        new String[]{"mips", "riscv64"});
        assertEquals(SJHEDeviceProfileResolver.Status.NO_COMPATIBLE_DEVICE_ABI,
                result.getStatus());
        assertNull(result.getAbi());
        assertNull(result.getRuntimeResolution());
        assertFalse(result.isNativeLaunchAllowed());
    }

    @Test public void preservesUnsupportedVersionStatusAfterAbiSelection() {
        File root = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-device-profile-empty-" + System.nanoTime());
        assertTrue(root.mkdirs());
        try {
            SJHEDeviceProfileResolver.Result result =
                    SJHEDeviceProfileResolver.resolve(root, "26.5",
                            new String[]{"arm64-v8a"});
            assertEquals(SJHERuntimeCompatibilityResolver.Status.UNSUPPORTED_VERSION,
                    result.getRuntimeResolution().getStatus());
            assertFalse(result.isNativeLaunchAllowed());
        } finally {
            deleteRecursively(root);
        }
    }

    private static File createMetadataProfile(String version, String abi)
            throws IOException {
        File root = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-device-profile-test-" + System.nanoTime());
        File directory = new File(new File(new File(root, "horizon"), version), abi);
        assertTrue(directory.mkdirs());
        FileWriter writer = new FileWriter(new File(directory, "profile.properties"));
        try {
            writer.write("schema=1\nversion=" + version + "\nabi=" + abi
                    + "\nfiles.count=0\nprofile.state=metadata-only\nruntime.payload=not-installed\n");
        } finally {
            writer.close();
        }
        return root;
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) deleteRecursively(child);
        }
        file.delete();
    }
}

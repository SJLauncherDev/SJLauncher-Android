package com.eka.sjlauncher.engine.sjhe.host;

import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import static org.junit.Assert.*;

public class SJHENativeLibraryProbeTest {
    private static File writeElf(File dir, String name, int elfClass, int machine)
            throws Exception {
        byte[] header = new byte[20];
        header[0] = 0x7f; header[1] = 'E'; header[2] = 'L'; header[3] = 'F';
        header[4] = (byte) elfClass; header[5] = 1; header[6] = 1;
        header[16] = 3; header[17] = 0;
        header[18] = (byte) machine;
        header[19] = (byte) (machine >>> 8);
        File file = new File(dir, name);
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(header);
        }
        return file;
    }

    @Test public void acceptsMatchingArm64ElfHeader() throws Exception {
        File dir = Files.createTempDirectory("sjhe-probe").toFile();
        writeElf(dir, "libhorizon_android.so", 2, 183);
        SJHENativeLibraryProbe.Result result = new SJHENativeLibraryProbe().inspect(
                dir, "libhorizon_android.so", new String[]{"arm64-v8a"});
        assertEquals(SJHENativeLibraryProbe.Status.READY, result.getStatus());
        assertEquals("arm64-v8a", result.getAbi());
    }

    @Test public void rejectsWrongElfMachineForSelectedAbi() throws Exception {
        File dir = Files.createTempDirectory("sjhe-probe").toFile();
        writeElf(dir, "libhorizon_android.so", 2, 62);
        SJHENativeLibraryProbe.Result result = new SJHENativeLibraryProbe().inspect(
                dir, "libhorizon_android.so", new String[]{"arm64-v8a"});
        assertEquals(SJHENativeLibraryProbe.Status.ABI_MISMATCH, result.getStatus());
    }

    @Test public void reportsMissingLibraryWithoutLoadingIt() throws Exception {
        File dir = Files.createTempDirectory("sjhe-probe").toFile();
        SJHENativeLibraryProbe.Result result = new SJHENativeLibraryProbe().inspect(
                dir, "libhorizon_android.so", new String[]{"arm64-v8a"});
        assertEquals(SJHENativeLibraryProbe.Status.LIBRARY_MISSING, result.getStatus());
    }

    @Test public void rejectsUnknownAbi() throws Exception {
        File dir = Files.createTempDirectory("sjhe-probe").toFile();
        writeElf(dir, "libhorizon_android.so", 2, 183);
        SJHENativeLibraryProbe.Result result = new SJHENativeLibraryProbe().inspect(
                dir, "libhorizon_android.so", new String[]{"riscv64"});
        assertEquals(SJHENativeLibraryProbe.Status.ABI_UNSUPPORTED, result.getStatus());
    }

    @Test public void rejectsPathLikeLibraryNames() throws Exception {
        File dir = Files.createTempDirectory("sjhe-probe").toFile();
        try {
            new SJHENativeLibraryProbe().inspect(dir, "../libhorizon_android.so",
                    new String[]{"arm64-v8a"});
            fail("Expected invalid filename");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("filename"));
        }
    }
}

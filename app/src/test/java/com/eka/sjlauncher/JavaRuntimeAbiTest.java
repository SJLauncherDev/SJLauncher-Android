package com.eka.sjlauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class JavaRuntimeAbiTest {

    @Test
    public void mapsAllSupportedAndroidAbisToRuntimeArchitectures() {
        assertEquals("arm64", JavaRuntimeManager.getArchitectureForAbi("arm64-v8a"));
        assertEquals("arm", JavaRuntimeManager.getArchitectureForAbi("armeabi-v7a"));
        assertEquals("x86", JavaRuntimeManager.getArchitectureForAbi("x86"));
        assertEquals("x86_64", JavaRuntimeManager.getArchitectureForAbi("x86_64"));
    }

    @Test
    public void mapsAllSupportedArchitecturesToElfMachines() {
        assertEquals(183, JavaRuntimeManager.getElfMachine("arm64"));
        assertEquals(40, JavaRuntimeManager.getElfMachine("arm"));
        assertEquals(3, JavaRuntimeManager.getElfMachine("x86"));
        assertEquals(62, JavaRuntimeManager.getElfMachine("x86_64"));
    }

    @Test
    public void selectsCorrectRuntimeArchiveForEveryPublishedAbi() {
        for (int version : new int[]{8, 17, 21}) {
            assertEquals("bin-arm64.tar.xz",
                    JavaRuntimeManager.getRuntimeArchiveForAbi(version, "arm64-v8a"));
            assertEquals("bin-arm.tar.xz",
                    JavaRuntimeManager.getRuntimeArchiveForAbi(version, "armeabi-v7a"));
            assertEquals("bin-x86.tar.xz",
                    JavaRuntimeManager.getRuntimeArchiveForAbi(version, "x86"));
            assertEquals("bin-x86_64.tar.xz",
                    JavaRuntimeManager.getRuntimeArchiveForAbi(version, "x86_64"));
        }
    }

    @Test
    public void reportsJava25X86AsUnavailableInsteadOfSelectingAnotherAbi() {
        assertThrows(IllegalArgumentException.class,
                () -> JavaRuntimeManager.getRuntimeArchiveForAbi(25, "x86"));
        assertEquals("bin-arm64.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(25, "arm64-v8a"));
        assertEquals("bin-arm.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(25, "armeabi-v7a"));
        assertEquals("bin-x86_64.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(25, "x86_64"));
    }

    @Test
    public void rejectsUnknownAbiAndRuntimeArchitecture() {
        assertThrows(IllegalArgumentException.class,
                () -> JavaRuntimeManager.getArchitectureForAbi("mips"));
        assertEquals(-1, JavaRuntimeManager.getElfMachine("mips"));
        assertThrows(IllegalArgumentException.class,
                () -> JavaRuntimeManager.getRuntimeArchiveForAbi(17, "mips"));
    }
}

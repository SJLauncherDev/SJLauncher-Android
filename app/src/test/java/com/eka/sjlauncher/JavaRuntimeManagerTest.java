package com.eka.sjlauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class JavaRuntimeManagerTest {

    @Test
    public void mapsEveryAndroidAbiToItsRuntimeArchitecture() {
        assertEquals("arm64", JavaRuntimeManager.getArchitectureForAbi("arm64-v8a"));
        assertEquals("arm", JavaRuntimeManager.getArchitectureForAbi("armeabi-v7a"));
        assertEquals("x86", JavaRuntimeManager.getArchitectureForAbi("x86"));
        assertEquals("x86_64", JavaRuntimeManager.getArchitectureForAbi("x86_64"));
    }

    @Test
    public void selectsTheCorrectJreArchiveForEveryAndroidAbi() {
        assertEquals("bin-arm64.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(21, "arm64-v8a"));
        assertEquals("bin-arm.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(21, "armeabi-v7a"));
        assertEquals("bin-x86.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(21, "x86"));
        assertEquals("bin-x86_64.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(21, "x86_64"));
        assertEquals("bin-x86_64.tar.xz",
                JavaRuntimeManager.getRuntimeArchiveForAbi(25, "x86_64"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void reportsMissingJava25X86Archive() {
        JavaRuntimeManager.getRuntimeArchiveForAbi(25, "x86");
    }

    @Test
    public void mapsEveryRuntimeArchitectureToItsElfMachine() {
        assertEquals(183, JavaRuntimeManager.getElfMachine("arm64"));
        assertEquals(40, JavaRuntimeManager.getElfMachine("arm"));
        assertEquals(3, JavaRuntimeManager.getElfMachine("x86"));
        assertEquals(62, JavaRuntimeManager.getElfMachine("x86_64"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnknownAndroidAbi() {
        JavaRuntimeManager.getArchitectureForAbi("mips");
    }

    @Test
    public void parsesAllSupportedJavaRuntimeLabels() {
        assertEquals(8, JavaRuntimeManager.getJavaMajorVersion("Java 8"));
        assertEquals(17, JavaRuntimeManager.getJavaMajorVersion("Java 17"));
        assertEquals(21, JavaRuntimeManager.getJavaMajorVersion("Java 21"));
        assertEquals(25, JavaRuntimeManager.getJavaMajorVersion("Java 25"));
    }

    @Test
    public void parsesInternalRuntimeFolderNames() {
        assertEquals(8, JavaRuntimeManager.getJavaMajorVersion("Internal-8"));
        assertEquals(17, JavaRuntimeManager.getJavaMajorVersion("Internal-17"));
        assertEquals(21, JavaRuntimeManager.getJavaMajorVersion("Internal-21"));
        assertEquals(25, JavaRuntimeManager.getJavaMajorVersion("Internal-25"));
    }

    @Test
    public void rejectsAutoAndUnsupportedRuntimeLabels() {
        assertEquals(-1, JavaRuntimeManager.getJavaMajorVersion("Auto"));
        assertEquals(-1, JavaRuntimeManager.getJavaMajorVersion("Java 11"));
        assertEquals(-1, JavaRuntimeManager.getJavaMajorVersion(null));
    }

    @Test
    public void recommendsCompatibleBundledRuntime() {
        assertEquals("8", JavaRuntimeManager.recommendedVersion(8));
        assertEquals("17", JavaRuntimeManager.recommendedVersion(16));
        assertEquals("17", JavaRuntimeManager.recommendedVersion(17));
        assertEquals("21", JavaRuntimeManager.recommendedVersion(18));
        assertEquals("21", JavaRuntimeManager.recommendedVersion(21));
        assertEquals("25", JavaRuntimeManager.recommendedVersion(22));
        assertEquals("25", JavaRuntimeManager.recommendedVersion(25));
    }
}

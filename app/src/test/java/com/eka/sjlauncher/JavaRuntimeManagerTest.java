package com.eka.sjlauncher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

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
        assertEquals("8", JavaRuntimeManager.recommendedVersion(8, "arm64-v8a"));
        assertEquals("17", JavaRuntimeManager.recommendedVersion(16, "arm64-v8a"));
        assertEquals("17", JavaRuntimeManager.recommendedVersion(17, "x86"));
        assertEquals("21", JavaRuntimeManager.recommendedVersion(18, "armeabi-v7a"));
        assertEquals("21", JavaRuntimeManager.recommendedVersion(21, "x86"));
        assertEquals("25", JavaRuntimeManager.recommendedVersion(22, "arm64-v8a"));
        assertEquals("25", JavaRuntimeManager.recommendedVersion(25, "x86_64"));
        assertNull(JavaRuntimeManager.recommendedVersion(22, "x86"));
        assertNull(JavaRuntimeManager.recommendedVersion(25, "x86"));
        assertNull(JavaRuntimeManager.recommendedVersion(26, "arm64-v8a"));
        assertNull(JavaRuntimeManager.recommendedVersion(27, "arm64-v8a"));
    }

    @Test
    public void resolvesDeclaredJavaMetadataBeforeVersionInference() {
        assertEquals(25, JavaRuntimeManager.resolveRequiredJavaMajor(25, "26.1"));
        assertEquals(26, JavaRuntimeManager.resolveRequiredJavaMajor(26, "26.1"));
    }

    @Test
    public void infersKnownMinecraftVersionRequirementsWithoutGuessingFutureVersions() {
        assertEquals(8, JavaRuntimeManager.resolveRequiredJavaMajor(0, "1.16.5"));
        assertEquals(16, JavaRuntimeManager.resolveRequiredJavaMajor(0, "1.17"));
        assertEquals(17, JavaRuntimeManager.resolveRequiredJavaMajor(0, "1.18.2"));
        assertEquals(17, JavaRuntimeManager.resolveRequiredJavaMajor(0, "1.20.4"));
        assertEquals(21, JavaRuntimeManager.resolveRequiredJavaMajor(0, "1.20.5"));
        assertEquals(21, JavaRuntimeManager.resolveRequiredJavaMajor(0, "1.21.1"));
        assertEquals(-1, JavaRuntimeManager.resolveRequiredJavaMajor(0, "1.22.1"));
        assertEquals(-1, JavaRuntimeManager.resolveRequiredJavaMajor(0, "22.1"));
        assertEquals(-1, JavaRuntimeManager.resolveRequiredJavaMajor(0, "26.1"));
        assertEquals(-1, JavaRuntimeManager.resolveRequiredJavaMajor(0, "unknown-version"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnsupportedAbiForRuntimeRecommendation() {
        JavaRuntimeManager.recommendedVersion(21, "mips");
    }
}

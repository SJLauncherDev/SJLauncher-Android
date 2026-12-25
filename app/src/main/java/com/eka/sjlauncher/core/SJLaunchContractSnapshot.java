package com.eka.sjlauncher.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable Java-side representation of SJ Rust launch contract v1.
 *
 * This is a data snapshot only. It is not a JNI binding and does not start
 * or alter the Minecraft launch process.
 */
public final class SJLaunchContractSnapshot {

    public static final int CONTRACT_VERSION = 1;

    private final String requestId;
    private final String javaHome;
    private final String javaExecutable;
    private final String jvmLibrary;
    private final String gameDirectory;
    private final String nativesDirectory;
    private final String minecraftVersion;
    private final String rendererId;
    private final List<String> classpathEntries;

    SJLaunchContractSnapshot(
            String requestId,
            String javaHome,
            String javaExecutable,
            String jvmLibrary,
            String gameDirectory,
            String nativesDirectory,
            String minecraftVersion,
            String rendererId,
            List<String> classpathEntries) {
        this.requestId = requestId;
        this.javaHome = javaHome;
        this.javaExecutable = javaExecutable;
        this.jvmLibrary = jvmLibrary;
        this.gameDirectory = gameDirectory;
        this.nativesDirectory = nativesDirectory;
        this.minecraftVersion = minecraftVersion;
        this.rendererId = rendererId;
        this.classpathEntries = Collections.unmodifiableList(
                new ArrayList<>(classpathEntries));
    }

    public int getContractVersion() { return CONTRACT_VERSION; }
    public String getRequestId() { return requestId; }
    public String getJavaHome() { return javaHome; }
    public String getJavaExecutable() { return javaExecutable; }
    public String getJvmLibrary() { return jvmLibrary; }
    public String getGameDirectory() { return gameDirectory; }
    public String getNativesDirectory() { return nativesDirectory; }
    public String getMinecraftVersion() { return minecraftVersion; }
    public String getRendererId() { return rendererId; }
    public List<String> getClasspathEntries() { return classpathEntries; }
}

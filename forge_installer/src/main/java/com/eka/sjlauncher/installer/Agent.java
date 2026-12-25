package com.eka.sjlauncher.installer;

/**
 * Shared entry point for SJ Launcher's Forge-family installer agents.
 * Concrete agents select the installer-specific UI handling strategy.
 */
public abstract class Agent {
    protected Agent() {
    }

    protected static void start(boolean neoForge, boolean optiFine) {
        // Load the native bridge from the installer JVM as well as the Android
        // VM. Its second JNI_OnLoad attaches the runtime JavaVM to the AWT
        // renderer thread created by InstallerAwtActivity.
        System.loadLibrary("sjawt");
        InstallerMonitor monitor = new InstallerMonitor(neoForge, optiFine);
        monitor.install();
    }
}

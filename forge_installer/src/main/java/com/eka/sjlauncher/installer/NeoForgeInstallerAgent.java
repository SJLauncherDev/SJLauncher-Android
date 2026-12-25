package com.eka.sjlauncher.installer;

/** Java-agent entry point for the official NeoForge installer. */
public final class NeoForgeInstallerAgent extends Agent {
    private NeoForgeInstallerAgent() {
    }

    public static void premain(String arguments, java.lang.instrument.Instrumentation instrumentation) {
        start(true, false);
    }
}

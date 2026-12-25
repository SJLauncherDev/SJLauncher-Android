package com.eka.sjlauncher.installer;

/** Java-agent entry point for the official Forge installer. */
public final class ForgeInstallerAgent extends Agent {
    private ForgeInstallerAgent() {
    }

    public static void premain(String arguments, java.lang.instrument.Instrumentation instrumentation) {
        start(false, arguments != null && arguments.contains("OF"));
    }
}

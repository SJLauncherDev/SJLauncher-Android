package com.eka.sjlauncher.renderer;

public final class RendererConfig {
    public final String id;
    public final String displayName;
    public final int minimumGlesMajor;
    public final boolean requiresVulkan;
    public final boolean hardwareSpecific;

    public RendererConfig(String id, String displayName, int minimumGlesMajor,
                          boolean requiresVulkan, boolean hardwareSpecific) {
        this.id = id;
        this.displayName = displayName;
        this.minimumGlesMajor = minimumGlesMajor;
        this.requiresVulkan = requiresVulkan;
        this.hardwareSpecific = hardwareSpecific;
    }
}

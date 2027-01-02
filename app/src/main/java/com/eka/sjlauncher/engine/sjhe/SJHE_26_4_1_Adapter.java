package com.eka.sjlauncher.engine.sjhe;

/** Independent SJHE compatibility boundary for Minecraft 26.4.1. */
public final class SJHE_26_4_1_Adapter
        extends SJHEBaseVersionAdapter implements SJHEEngineServiceProvider {
    private final SJHESharedEngineServices services;

    public SJHE_26_4_1_Adapter() {
        super("26.4.1", "sjhe-version-26.4.1");
        this.services = SJHEUnavailableServiceFactory.create("26.4.1");
    }

    @Override
    public SJHESharedEngineServices getSharedEngineServices() {
        return services;
    }
}

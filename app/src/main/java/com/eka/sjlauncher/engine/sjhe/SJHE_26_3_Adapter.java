package com.eka.sjlauncher.engine.sjhe;

/** Independent SJHE compatibility boundary for Minecraft 26.3. */
public final class SJHE_26_3_Adapter
        extends SJHEBaseVersionAdapter implements SJHEEngineServiceProvider {
    private final SJHESharedEngineServices services;

    public SJHE_26_3_Adapter() {
        super("26.3", "sjhe-version-26.3");
        this.services = SJHEUnavailableServiceFactory.create("26.3");
    }

    @Override
    public SJHESharedEngineServices getSharedEngineServices() {
        return services;
    }
}

package com.eka.sjlauncher.engine.sjhe;

/**
 * Independent SJHE compatibility boundary for Minecraft 26.3.
 *
 * Protocol 777 is the pinned 26.3 protocol identified by the Starling v0.9.0
 * source. World, gameplay and rendering services remain explicitly unavailable.
 */
public final class SJHE_26_3_Adapter
        extends SJHEBaseVersionAdapter implements SJHEEngineServiceProvider {
    private final SJHESharedEngineServices services;

    public SJHE_26_3_Adapter() {
        super("26.3", "sjhe-version-26.3",
                ImplementationState.COMPATIBILITY_IN_DEVELOPMENT);
        this.services = SJHE26_3ServiceFactory.create();
    }

    /** Returns whether the optional Starling metadata .so loaded successfully. */
    public boolean isStarlingNativeBridgeAvailable() {
        return SJHEStarlingNativeBridge.isAvailable();
    }

    /** True only when the native JNI metadata matches the pinned 26.3 source. */
    public boolean isStarlingMetadataValid() {
        return SJHEStarlingNativeBridge.isMetadataValid();
    }

    /** Returns the verified native protocol version, or -1 when unavailable. */
    public int getStarlingProtocolVersion() {
        return SJHEStarlingNativeBridge.getProtocolVersion();
    }

    /** Returns the verified native data version, or -1 when unavailable. */
    public int getStarlingDataVersion() {
        return SJHEStarlingNativeBridge.getDataVersion();
    }

    /** Diagnostic status; this does not imply gameplay protocol support. */
    public String getStarlingNativeBridgeStatus() {
        return SJHEStarlingNativeBridge.getStatus();
    }

    @Override
    public SJHESharedEngineServices getSharedEngineServices() {
        return services;
    }
}

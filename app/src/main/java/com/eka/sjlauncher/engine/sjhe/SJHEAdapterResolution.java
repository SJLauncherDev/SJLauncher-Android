package com.eka.sjlauncher.engine.sjhe;

/** Immutable result of selecting a version adapter. */
public final class SJHEAdapterResolution {
    public enum Status {
        ADAPTER_SELECTED,
        UNSUPPORTED_VERSION,
        INVALID_VERSION
    }

    private final Status status;
    private final String requestedVersion;
    private final SJHEVersionAdapter adapter;

    SJHEAdapterResolution(Status status, String requestedVersion,
                          SJHEVersionAdapter adapter) {
        this.status = status;
        this.requestedVersion = requestedVersion;
        this.adapter = adapter;
    }

    public Status getStatus() { return status; }
    public String getRequestedVersion() { return requestedVersion; }
    public SJHEVersionAdapter getAdapter() { return adapter; }

    public boolean hasAdapter() {
        return status == Status.ADAPTER_SELECTED && adapter != null;
    }

    /** Adapter selection alone must never authorize native launch. */
    public boolean isNativeLaunchAllowed() { return false; }
}

package com.eka.sjlauncher;

public final class FabricVersion {

    public final String version;
    public final boolean stable;

    public FabricVersion(String version, boolean stable) {
        this.version = version;
        this.stable = stable;
    }

    @Override
    public String toString() {
        return version;
    }
}

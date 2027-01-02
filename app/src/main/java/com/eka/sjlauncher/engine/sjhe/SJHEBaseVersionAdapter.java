package com.eka.sjlauncher.engine.sjhe;

/**
 * Shared base for exact-version adapters.
 *
 * This base intentionally contains no Minecraft implementation and performs
 * no native loading. Version-specific behavior must be implemented and tested
 * before an adapter can be promoted beyond ARCHITECTURE_ONLY.
 */
abstract class SJHEBaseVersionAdapter implements SJHEVersionAdapter {
    private final String gameVersion;
    private final String adapterId;

    SJHEBaseVersionAdapter(String gameVersion, String adapterId) {
        this.gameVersion = gameVersion;
        this.adapterId = adapterId;
    }

    @Override
    public final String getGameVersion() {
        return gameVersion;
    }

    @Override
    public final String getAdapterId() {
        return adapterId;
    }

    @Override
    public final ImplementationState getImplementationState() {
        return ImplementationState.ARCHITECTURE_ONLY;
    }
}

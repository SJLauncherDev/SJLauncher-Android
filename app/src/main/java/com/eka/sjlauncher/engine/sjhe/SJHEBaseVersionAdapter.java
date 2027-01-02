package com.eka.sjlauncher.engine.sjhe;

/**
 * Shared base for exact-version adapters.
 *
 * This base intentionally contains no Minecraft implementation and performs
 * no native loading. Version-specific behavior must be implemented and tested
 * before an adapter can be promoted beyond its declared maturity state.
 */
abstract class SJHEBaseVersionAdapter implements SJHEVersionAdapter {
    private final String gameVersion;
    private final String adapterId;
    private final ImplementationState implementationState;

    SJHEBaseVersionAdapter(String gameVersion, String adapterId) {
        this(gameVersion, adapterId, ImplementationState.ARCHITECTURE_ONLY);
    }

    SJHEBaseVersionAdapter(String gameVersion, String adapterId,
                           ImplementationState implementationState) {
        if (gameVersion == null || gameVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("gameVersion is required");
        }
        if (adapterId == null || adapterId.trim().isEmpty()) {
            throw new IllegalArgumentException("adapterId is required");
        }
        if (implementationState == null) {
            throw new IllegalArgumentException("implementationState is required");
        }
        this.gameVersion = gameVersion.trim();
        this.adapterId = adapterId.trim();
        this.implementationState = implementationState;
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
        return implementationState;
    }
}

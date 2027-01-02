package com.eka.sjlauncher.engine.sjhe;

/**
 * Immutable service bundle for one exact Minecraft version.
 * The bundle refuses cross-version service mixing.
 */
public final class SJHESharedEngineServices {
    private final String gameVersion;
    private final SJHEGameplayService gameplay;
    private final SJHEWorldService world;
    private final SJHERenderingBackendService rendering;
    private final SJHENetworkCompatibilityService network;
    private final SJHEResourceRegistryService resources;

    public SJHESharedEngineServices(String gameVersion,
                                    SJHEGameplayService gameplay,
                                    SJHEWorldService world,
                                    SJHERenderingBackendService rendering,
                                    SJHENetworkCompatibilityService network,
                                    SJHEResourceRegistryService resources) {
        if (gameVersion == null || gameVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("gameVersion is required");
        }
        requireVersion(gameVersion, gameplay == null ? null : gameplay.getGameVersion(),
                "gameplay");
        requireVersion(gameVersion, world == null ? null : world.getGameVersion(),
                "world");
        requireVersion(gameVersion, network == null ? null : network.getGameVersion(),
                "network");
        requireVersion(gameVersion, resources == null ? null : resources.getGameVersion(),
                "resources");
        if (rendering == null) {
            throw new IllegalArgumentException("rendering service is required");
        }
        this.gameVersion = gameVersion.trim();
        this.gameplay = gameplay;
        this.world = world;
        this.rendering = rendering;
        this.network = network;
        this.resources = resources;
    }

    private static void requireVersion(String expected, String actual, String service) {
        if (actual == null || !expected.trim().equals(actual.trim())) {
            throw new IllegalArgumentException(
                    service + " service version must match " + expected);
        }
    }

    public String getGameVersion() { return gameVersion; }
    public SJHEGameplayService getGameplay() { return gameplay; }
    public SJHEWorldService getWorld() { return world; }
    public SJHERenderingBackendService getRendering() { return rendering; }
    public SJHENetworkCompatibilityService getNetwork() { return network; }
    public SJHEResourceRegistryService getResources() { return resources; }
}

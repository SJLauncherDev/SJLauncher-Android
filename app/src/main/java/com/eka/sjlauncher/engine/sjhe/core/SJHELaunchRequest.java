package com.eka.sjlauncher.engine.sjhe.core;

/** Immutable, Android-independent description of a requested game session. */
public final class SJHELaunchRequest {
    private final String minecraftVersion;
    private final String loader;
    private final String gameDirectory;
    private final String playerName;

    public SJHELaunchRequest(String minecraftVersion, String loader,
                             String gameDirectory, String playerName) {
        this.minecraftVersion = required(minecraftVersion, "Minecraft version");
        this.loader = optional(loader);
        this.gameDirectory = required(gameDirectory, "Game directory");
        this.playerName = required(playerName, "Player name");
    }

    public String getMinecraftVersion() { return minecraftVersion; }
    public String getLoader() { return loader; }
    public String getGameDirectory() { return gameDirectory; }
    public String getPlayerName() { return playerName; }

    private static String required(String value, String label) {
        String cleaned = optional(value);
        if (cleaned == null) throw new IllegalArgumentException(label + " is required.");
        return cleaned;
    }

    private static String optional(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}

package com.eka.sjlauncher;

import java.io.File;

public final class MinecraftLaunchConfig {

    private final String instanceName;
    private final String version;
    private final String runtimeSelection;
    private final String username;
    private final String uuid;
    private final String accessToken;
    private final boolean offline;

    private final File gameDirectory;
    private final File runtimeHome;
    private final File versionJson;

    public MinecraftLaunchConfig(
            String instanceName,
            String version,
            String runtimeSelection,
            String username,
            String uuid,
            String accessToken,
            boolean offline,
            File gameDirectory,
            File runtimeHome,
            File versionJson) {

        this.instanceName = instanceName;
        this.version = version;
        this.runtimeSelection = runtimeSelection;
        this.username = username;
        this.uuid = uuid;
        this.accessToken = accessToken;
        this.offline = offline;
        this.gameDirectory = gameDirectory;
        this.runtimeHome = runtimeHome;
        this.versionJson = versionJson;
    }

    public String getInstanceName() {
        return instanceName;
    }

    public String getVersion() {
        return version;
    }

    public String getRuntimeSelection() {
        return runtimeSelection;
    }

    public String getUsername() {
        return username;
    }

    public String getUuid() {
        return uuid;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public boolean isOffline() {
        return offline;
    }

    public File getGameDirectory() {
        return gameDirectory;
    }

    public File getRuntimeHome() {
        return runtimeHome;
    }

    public File getVersionJson() {
        return versionJson;
    }

    public boolean isBasicConfigurationValid() {
        return isNotEmpty(instanceName)
                && isNotEmpty(version)
                && isNotEmpty(username)
                && gameDirectory != null
                && runtimeHome != null
                && versionJson != null;
    }

    private boolean isNotEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }
}

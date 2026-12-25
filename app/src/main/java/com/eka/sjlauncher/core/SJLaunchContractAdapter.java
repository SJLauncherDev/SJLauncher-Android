package com.eka.sjlauncher.core;

import com.eka.sjlauncher.JavaRuntimeManager;
import com.eka.sjlauncher.SJLaunchEngine;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Builds a version-1 Rust validation snapshot from the existing Java launch
 * configuration. Java remains authoritative for launch validation and launch.
 */
public final class SJLaunchContractAdapter {

    private SJLaunchContractAdapter() {
    }

    /** Build a snapshot with a generated correlation ID. */
    public static SJLaunchContractSnapshot create(
            SJLaunchEngine.Config config) {
        return create(config, UUID.randomUUID().toString());
    }

    /** Build a snapshot with a caller-supplied, non-secret correlation ID. */
    public static SJLaunchContractSnapshot create(
            SJLaunchEngine.Config config,
            String requestId) {
        if (config == null) {
            throw new IllegalArgumentException("Launch configuration is missing.");
        }
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("Launch contract request ID is missing.");
        }
        if (config.runtimeHome == null) {
            throw new IllegalArgumentException("Java runtime home is missing.");
        }
        if (config.gameDirectory == null) {
            throw new IllegalArgumentException("Game directory is missing.");
        }
        if (config.nativesDirectory == null) {
            throw new IllegalArgumentException("Natives directory is missing.");
        }
        if (config.version == null || config.version.trim().isEmpty()) {
            throw new IllegalArgumentException("Minecraft version is missing.");
        }
        if (config.classPath == null || config.classPath.trim().isEmpty()) {
            throw new IllegalArgumentException("Minecraft classpath is missing.");
        }

        File javaExecutable =
                JavaRuntimeManager.findJavaExecutable(config.runtimeHome);
        File jvmLibrary =
                JavaRuntimeManager.findJvmLibrary(config.runtimeHome);
        if (javaExecutable == null) {
            throw new IllegalArgumentException("Java executable could not be resolved.");
        }
        if (jvmLibrary == null) {
            throw new IllegalArgumentException("JVM library could not be resolved.");
        }

        String renderer = SJLaunchEngine.Renderer.normalize(config.renderer);
        if (!SJLaunchEngine.Renderer.isSupported(renderer)) {
            throw new IllegalArgumentException("Unsupported renderer: " + renderer);
        }

        String[] rawEntries = config.classPath.split(
                Pattern.quote(File.pathSeparator), -1);
        List<String> entries = new ArrayList<>(rawEntries.length);
        for (String rawEntry : rawEntries) {
            if (rawEntry == null || rawEntry.trim().isEmpty()) {
                throw new IllegalArgumentException(
                        "Classpath contains an empty entry.");
            }
            entries.add(new File(rawEntry).getAbsolutePath());
        }

        // Deliberately exclude username, accessToken, JVM arguments and game
        // arguments. Contract v1 validates resolved paths only.
        return new SJLaunchContractSnapshot(
                requestId.trim(),
                config.runtimeHome.getAbsolutePath(),
                javaExecutable.getAbsolutePath(),
                jvmLibrary.getAbsolutePath(),
                config.gameDirectory.getAbsolutePath(),
                config.nativesDirectory.getAbsolutePath(),
                config.version.trim(),
                renderer,
                entries);
    }
}

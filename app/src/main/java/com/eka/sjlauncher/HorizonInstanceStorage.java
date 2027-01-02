package com.eka.sjlauncher;

import android.content.Context;

import java.io.File;
import java.io.IOException;

public final class HorizonInstanceStorage {

    private HorizonInstanceStorage() {
    }

    // Shared Horizon engine directory
    public static File getEngineHome(Context context) {
        return new File(
                context.getFilesDir(),
                "horizon"
        );
    }

    /**
     * Returns the isolated resource directory for one supported exact version.
     * The caller supplies the same path to installation and SJHE service lookup.
     */
    public static File getResourceDirectory(Context context, String gameVersion) {
        if (context == null || !("26.3".equals(gameVersion)
                || "26.4".equals(gameVersion)
                || "26.4.1".equals(gameVersion))) {
            throw new IllegalArgumentException("Unsupported Horizon resource version.");
        }
        return new File(new File(getEngineHome(context),
                ".local/horizon-client"), gameVersion);
    }

    /**
     * Creates the SJHE service bundle bound to this exact version's installed
     * resource directory. Non-resource services remain fail-closed contracts.
     */
    public static com.eka.sjlauncher.engine.sjhe.SJHESharedEngineServices
            getSharedEngineServices(Context context, String gameVersion) {
        File resources = getResourceDirectory(context, gameVersion);
        if (!com.eka.sjlauncher.engine.sjhe.SJHEResourceInstallationManager
                .isInstalled(resources)) {
            throw new IllegalStateException(
                    "Horizon resources are missing or failed structural validation.");
        }
        return com.eka.sjlauncher.engine.sjhe.SJHEUnavailableServiceFactory
                .create(gameVersion, resources);
    }

    // Horizon installer cache
    public static File getEngineCache(Context context) {
        return new File(
                context.getCacheDir(),
                "horizon"
        );
    }

    // Session directory
    public static File getSessionDirectory(Context context) {
        return new File(
                getEngineHome(context),
                "host-sessions"
        );
    }

    // Separate game directory for each Horizon instance
    public static File getInstanceDirectory(
            Context context,
            String instanceId
    ) {
        if (instanceId == null || instanceId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Invalid Horizon instance ID"
            );
        }

        String safeId = instanceId.trim();

        if (!safeId.matches("[a-zA-Z0-9_-]+")) {
            throw new IllegalArgumentException(
                    "Invalid characters in instance ID"
            );
        }

        return new File(
                new File(
                        context.getFilesDir(),
                        "horizon-instances"
                ),
                safeId
        );
    }

    // Create and validate instance directories
    public static File createInstanceDirectory(
            Context context,
            String instanceId
    ) throws IOException {

        File directory = getInstanceDirectory(
                context,
                instanceId
        );

        createDirectory(directory);
        createDirectory(new File(directory, "saves"));
        createDirectory(new File(directory, "logs"));
        createDirectory(new File(directory, "resourcepacks"));
        createDirectory(new File(directory, "screenshots"));

        return directory;
    }

    // Create shared engine directories
    public static void prepareEngineDirectories(
            Context context
    ) throws IOException {

        createDirectory(getEngineHome(context));
        createDirectory(getEngineCache(context));
        createDirectory(getSessionDirectory(context));
    }

    private static void createDirectory(File directory)
            throws IOException {

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException(
                    "Could not create directory: "
                            + directory.getAbsolutePath()
            );
        }

        if (!directory.isDirectory()) {
            throw new IOException(
                    "Path is not a directory: "
                            + directory.getAbsolutePath()
            );
        }
    }
}

package com.eka.sjlauncher;

import android.content.Context;
import android.content.Intent;

import java.io.File;
import java.io.IOException;



public final class HorizonLaunchManager {

    private HorizonLaunchManager() {
    }

    public static void launch(
            Context context,
            String accountId,
            String username,
            String uuid,
            String xuid,
            File gameDirectory
    ) throws IOException {

        if (context == null) {
            throw new IOException("Context is unavailable.");
        }

        if (gameDirectory == null) {
            throw new IOException("Horizon game directory is missing.");
        }

        if (!gameDirectory.isDirectory()
                && !gameDirectory.mkdirs()) {
            throw new IOException("Cannot create Horizon game directory.");
        }

        File engineHome = HorizonInstanceStorage.getEngineHome(context);

        if (!engineHome.isDirectory()
                && !engineHome.mkdirs()) {
            throw new IOException("Cannot create Horizon engine directory.");
        }

        HorizonInstanceStorage.prepareEngineDirectories(context);

        // Create a fresh Microsoft session file for this launch.
        File sessionFile = HorizonSessionWriter.write(
                context,
                accountId,
                username,
                uuid,
                xuid
        );

        Intent intent = new Intent(
                context,
                HorizonGameActivity.class
        );

        intent.putExtra(
                HorizonGameActivity.EXTRA_ENGINE_HOME,
                engineHome.getAbsolutePath()
        );

        intent.putExtra(
                HorizonGameActivity.EXTRA_GAME_DIR,
                gameDirectory.getAbsolutePath()
        );

        intent.putExtra(
                HorizonGameActivity.EXTRA_SESSION_FILE,
                sessionFile.getAbsolutePath()
        );

        // Keep the launcher Activity underneath the game Activity. Clearing the task
        // here destroys LaunchActivity and its download/progress UI before the game
        // has even rendered its first frame.
        if (!(context instanceof android.app.Activity)) {
            // Application/service contexts must start an Activity in a new task.
            // Activity contexts should retain the existing task and back stack.
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }

        try {
            context.startActivity(intent);

        } catch (RuntimeException error) {
            // Remove the session file if Android could not start the host.
            //noinspection ResultOfMethodCallIgnored
            sessionFile.delete();

            throw new IOException(
                    "Could not start Horizon Activity.",
                    error
            );
        }
    }
}

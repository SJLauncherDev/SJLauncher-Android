package com.eka.sjlauncher;

import android.content.Context;
import android.content.Intent;

import com.eka.sjlauncher.engine.sjhe.host.SJHELaunchContract;
import com.eka.sjlauncher.engine.sjhe.host.SJHorizonNativeActivity;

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

        if (!gameDirectory.isDirectory() && !gameDirectory.mkdirs()) {
            throw new IOException("Cannot create Horizon game directory.");
        }

        File engineHome = HorizonInstanceStorage.getEngineHome(context);

        if (!engineHome.isDirectory() && !engineHome.mkdirs()) {
            throw new IOException("Cannot create Horizon engine directory.");
        }

        HorizonInstanceStorage.prepareEngineDirectories(context);

        File sessionFile = HorizonSessionWriter.write(
                context,
                accountId,
                username,
                uuid,
                xuid
        );

        Intent intent = new Intent(context, SJHorizonNativeActivity.class);

        try {
            SJHELaunchContract.applyRequiredPaths(
                    intent,
                    engineHome,
                    gameDirectory,
                    sessionFile
            );

            // Activity callers retain their existing task and back stack.
            // Service/application callers must create a new task.
            if (!(context instanceof android.app.Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }

            context.startActivity(intent);

        } catch (RuntimeException error) {
            // Do not leave a short-lived authentication session behind when
            // host validation or Activity startup fails.
            //noinspection ResultOfMethodCallIgnored
            sessionFile.delete();

            throw new IOException(
                    "Could not start the SJHE native host.",
                    error
            );
        }
    }
}

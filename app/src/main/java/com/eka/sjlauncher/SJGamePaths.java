package com.eka.sjlauncher;

import android.content.Context;

import java.io.File;

public final class SJGamePaths {

    private SJGamePaths() {
    }

    public static File getGameDirectory(Context context) {
        return new File(context.getFilesDir(), ".minecraft");
    }

    public static File ensureGameDirectory(Context context) {
        File dir = getGameDirectory(context);

        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException(
                    "Cannot create Minecraft directory: "
                            + dir.getAbsolutePath()
            );
        }

        if (!dir.isDirectory()) {
            throw new IllegalStateException(
                    "Minecraft path is not a directory: "
                            + dir.getAbsolutePath()
            );
        }

        return dir;
    }
}

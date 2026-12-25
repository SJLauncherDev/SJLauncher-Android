package com.eka.sjlauncher;

import android.content.Context;
import android.util.Log;

import java.io.File;

public final class SJRuntimeDiagnostics {

    private static final String TAG = "SJRuntimeDiagnostics";

    private SJRuntimeDiagnostics() {
    }

    public static String inspect(Context context) {
        StringBuilder report = new StringBuilder();

        report.append("SJ Launcher Runtime Diagnostics\n");
        report.append("--------------------------------\n");

        File runtimeHome =
                JavaRuntimeManager.findRuntimeHome(context);

        if (runtimeHome == null) {
            report.append("Runtime: NOT FOUND\n");
            report.append(
                    "Check the selected Java version and runtime folders.\n"
            );

            Log.e(TAG, report.toString());
            return report.toString();
        }

        report.append("Runtime home: ")
                .append(runtimeHome.getAbsolutePath())
                .append('\n');

        File javaExecutable =
                JavaRuntimeManager.findJavaExecutable(runtimeHome);

        report.append("Java executable: ")
                .append(javaExecutable != null
                        ? javaExecutable.getAbsolutePath()
                        : "NOT FOUND")
                .append('\n');

        File jvmLibrary =
                JavaRuntimeManager.findJvmLibrary(runtimeHome);

        report.append("JVM library: ")
                .append(jvmLibrary != null
                        ? jvmLibrary.getAbsolutePath()
                        : "NOT FOUND")
                .append('\n');

        report.append("Native bridge loaded: ")
                .append(NativeLaunchBridge.isAvailable())
                .append('\n');

        if (!NativeLaunchBridge.isAvailable()) {
            report.append("Native load error: ")
                    .append(NativeLaunchBridge.getLoadError())
                    .append('\n');
        }

        report.append("JVM files detected: ")
                .append(JavaRuntimeManager.hasJvmLibrary(runtimeHome))
                .append('\n');

        report.append(
                "\nNote: file detection does not verify ABI compatibility "
                + "or guarantee that the JVM can start.\n"
        );

        Log.i(TAG, report.toString());

        return report.toString();
    }
}

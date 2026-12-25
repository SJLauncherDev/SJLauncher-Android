package com.eka.sjlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class InstanceInstaller {

    public interface InstallCallback {
        void onSuccess(String path);
        void onError(String message);
    }

    private final Context context;
    private final String minecraftVersion;
    private final String forgeVersion;

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    public InstanceInstaller(
            Context context,
            String minecraftVersion,
            String forgeVersion
    ) {
        this.context = context.getApplicationContext();
        this.minecraftVersion = minecraftVersion;
        this.forgeVersion = forgeVersion;
    }

    // Backward compatibility
    public void start() {
        start(new InstallCallback() {
            @Override
            public void onSuccess(String path) {
                showMessage("Forge installer ready.");
            }

            @Override
            public void onError(String message) {
                showMessage("Forge download failed:\n" + message);
            }
        });
    }

    public void start(InstallCallback callback) {

        new Thread(() -> {
            try {
                File installerDirectory = new File(
                        context.getFilesDir(),
                        "forge_installer"
                );

                if (!installerDirectory.exists()
                        && !installerDirectory.mkdirs()) {
                    throw new Exception(
                            "Could not create installer directory"
                    );
                }

                String fileName = "forge-"
                        + forgeVersion
                        + "-installer.jar";

                File installerFile = new File(
                        installerDirectory,
                        fileName
                );

                String downloadUrl =
                        "https://maven.minecraftforge.net/"
                                + "net/minecraftforge/forge/"
                                + forgeVersion
                                + "/"
                                + fileName;

                downloadFile(downloadUrl, installerFile);

                if (!installerFile.exists()
                        || installerFile.length() == 0) {
                    throw new Exception("Downloaded installer is empty.");
                }

                savePendingInstaller(installerFile);

                mainHandler.post(() -> {
                    if (callback != null) {
                        callback.onSuccess(
                                installerFile.getAbsolutePath()
                        );
                    }
                });

            } catch (Exception e) {
                String error = e.getMessage();

                if (error == null || error.trim().isEmpty()) {
                    error = "Unknown error";
                }

                final String finalError = error;

                mainHandler.post(() -> {
                    if (callback != null) {
                        callback.onError(finalError);
                    }
                });
            }
        }).start();
    }

    private void downloadFile(
            String downloadUrl,
            File outputFile
    ) throws Exception {

        HttpURLConnection connection =
                (HttpURLConnection) new URL(downloadUrl).openConnection();

        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "SJLauncher");

        try {
            int responseCode = connection.getResponseCode();

            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP error: " + responseCode);
            }

            try (InputStream inputStream = connection.getInputStream();
                 FileOutputStream outputStream =
                         new FileOutputStream(outputFile)) {

                byte[] buffer = new byte[8192];
                int bytesRead;

                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }

                outputStream.flush();
            }

        } finally {
            connection.disconnect();
        }
    }

    private void savePendingInstaller(File installerFile) {

        SharedPreferences prefs =
                context.getSharedPreferences(
                        "SJLauncher",
                        Context.MODE_PRIVATE
                );

        prefs.edit()
                .putBoolean("forge_install_pending", true)
                .putString(
                        "forge_installer_path",
                        installerFile.getAbsolutePath()
                )
                .putString(
                        "forge_minecraft_version",
                        minecraftVersion
                )
                .putString("forge_version", forgeVersion)
                .putString("forge_installer_url", buildInstallerUrl())
                .apply();
    }

    private String buildInstallerUrl() {
        return "https://maven.minecraftforge.net/"
                + "net/minecraftforge/forge/"
                + forgeVersion
                + "/forge-"
                + forgeVersion
                + "-installer.jar";
    }

    private void showMessage(String message) {
        mainHandler.post(() ->
                Toast.makeText(
                        context,
                        message,
                        Toast.LENGTH_LONG
                ).show()
        );
    }

    public String getMinecraftVersion() {
        return minecraftVersion;
    }

    public String getForgeVersion() {
        return forgeVersion;
    }
}
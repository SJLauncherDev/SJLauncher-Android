package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class DownloadTaskActivity extends Activity {

    public static final String EXTRA_TITLE = "task_title";
    public static final String EXTRA_URL = "task_url";
    public static final String EXTRA_FILENAME = "task_filename";
    public static final String EXTRA_RUNTIME_JAVA_VERSION =
            "runtime_java_version";

    private TextView titleView;
    private TextView statusView;
    private TextView percentView;
    private TextView sizeView;
    private TextView speedView;

    private ProgressBar progressBar;
    private Button cancelButton;
    private Button retryButton;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private volatile boolean cancelled = false;
    private volatile HttpURLConnection connection;
    private volatile boolean installing = false;

    private Thread worker;

    private String taskTitle;
    private String downloadUrl;
    private String fileName;

    private int runtimeJavaVersion;

    private File outputFile;

    private long downloadedBytes;
    private long totalBytes = -1;
    private long startedAt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_download_task);

        titleView = findViewById(R.id.txtTaskTitle);
        statusView = findViewById(R.id.txtTaskStatus);
        percentView = findViewById(R.id.txtTaskPercent);
        sizeView = findViewById(R.id.txtTaskSize);
        speedView = findViewById(R.id.txtTaskSpeed);
        progressBar = findViewById(R.id.progressTask);
        cancelButton = findViewById(R.id.btnTaskCancel);
        retryButton = findViewById(R.id.btnTaskRetry);

        taskTitle = getIntent().getStringExtra(EXTRA_TITLE);
        downloadUrl = getIntent().getStringExtra(EXTRA_URL);
        fileName = getIntent().getStringExtra(EXTRA_FILENAME);

        runtimeJavaVersion = getIntent().getIntExtra(
                EXTRA_RUNTIME_JAVA_VERSION, 0);

        if (taskTitle == null || taskTitle.trim().isEmpty()) {
            taskTitle = "Download";
        }

        if (fileName == null || fileName.trim().isEmpty()) {
            fileName = "download.bin";
        }

        // Keep the output filename inside the downloads directory.
        fileName = new File(fileName).getName();

        titleView.setText(taskTitle);

        File directory = new File(getFilesDir(), "downloads");

        if (!directory.exists() && !directory.mkdirs()) {
            showError("Cannot create download directory.");
            return;
        }

        outputFile = new File(directory, fileName);

        cancelButton.setOnClickListener(v -> {
            if (installing) {
                statusView.setText(
                        "Installation is in progress. Please wait.");
                return;
            }

            cancelled = true;

            HttpURLConnection c = connection;
            if (c != null) {
                c.disconnect();
            }

            statusView.setText("Cancelling...");
            cancelButton.setEnabled(false);
        });

        retryButton.setOnClickListener(v -> startDownload());

        if (!isHttpsUrl(downloadUrl)) {
            showError("Only valid HTTPS download URLs are allowed.");
            return;
        }

        if (runtimeJavaVersion != 0
                && runtimeJavaVersion != 8
                && runtimeJavaVersion != 17
                && runtimeJavaVersion != 21
                && runtimeJavaVersion != 25) {
            showError("Unsupported Java runtime version.");
            return;
        }

        startDownload();
    }

    private void startDownload() {
        if (worker != null && worker.isAlive()) {
            return;
        }

        cancelled = false;
        installing = false;

        downloadedBytes = 0;
        totalBytes = -1;
        startedAt = System.currentTimeMillis();

        progressBar.setIndeterminate(true);
        progressBar.setProgress(0);

        percentView.setText("0%");
        sizeView.setText("0 MB / Unknown");
        speedView.setText("Speed: calculating...");
        statusView.setText("Connecting to server...");

        retryButton.setVisibility(View.GONE);
        cancelButton.setVisibility(View.VISIBLE);
        cancelButton.setEnabled(true);

        worker = new Thread(
                this::downloadFile, "SJDownloadTask");

        worker.start();
    }

    private void downloadFile() {
        File tempFile = new File(
                outputFile.getAbsolutePath() + ".part");

        try {
            HttpURLConnection c = openHttpsConnection(
                    new URL(downloadUrl));
            connection = c;

            int response = c.getResponseCode();

            if (response < 200 || response >= 300) {
                throw new Exception(
                        "Server returned HTTP " + response);
            }

            totalBytes = c.getContentLengthLong();

            handler.post(() -> {
                progressBar.setIndeterminate(totalBytes <= 0);
                statusView.setText("Downloading...");
            });

            try (InputStream input =
                         new BufferedInputStream(c.getInputStream());
                 FileOutputStream output =
                         new FileOutputStream(tempFile, false)) {

                byte[] buffer = new byte[32768];
                int count;

                while ((count = input.read(buffer)) != -1) {
                    if (cancelled) {
                        throw new InterruptedException(
                                "Download cancelled");
                    }

                    output.write(buffer, 0, count);
                    downloadedBytes += count;

                    updateProgress();
                }

                output.flush();
            }

            if (cancelled) {
                throw new InterruptedException(
                        "Download cancelled");
            }

            if (tempFile.length() == 0) {
                throw new Exception(
                        "Downloaded file is empty.");
            }

            if (totalBytes > 0
                    && tempFile.length() != totalBytes) {
                throw new Exception(
                        "Download size mismatch. Please retry.");
            }

            if (outputFile.exists() && !outputFile.delete()) {
                throw new Exception(
                        "Cannot replace existing download.");
            }

            if (!tempFile.renameTo(outputFile)) {
                throw new Exception(
                        "Cannot finalize downloaded file.");
            }

            // A normal download ends here.
            // A runtime download continues to installation.
            if (runtimeJavaVersion > 0) {
                installRuntime();
                return;
            }

            handler.post(() -> {
                progressBar.setIndeterminate(false);
                progressBar.setProgress(100);
                percentView.setText("100%");

                sizeView.setText(
                        formatSize(outputFile.length())
                        + " / "
                        + formatSize(outputFile.length()));

                statusView.setText("Download completed.");
                speedView.setText("Download ready");

                cancelButton.setVisibility(View.GONE);
                retryButton.setVisibility(View.GONE);
            });

            setResult(RESULT_OK);

        } catch (InterruptedException e) {
            tempFile.delete();

            handler.post(() -> {
                statusView.setText("Download cancelled.");
                cancelButton.setVisibility(View.GONE);
                retryButton.setVisibility(View.VISIBLE);
                progressBar.setIndeterminate(false);
            });

        } catch (Exception e) {
            handler.post(() -> showError(
                    e.getMessage() == null
                            ? "Download failed."
                            : e.getMessage()));

        } finally {
            HttpURLConnection c = connection;

            if (c != null) {
                c.disconnect();
            }

            connection = null;
        }
    }

    private static boolean isHttpsUrl(String value) {
        if (value == null || value.trim().isEmpty()) {
            return false;
        }
        try {
            return "https".equalsIgnoreCase(new URL(value).getProtocol());
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Follows redirects explicitly and rejects every HTTPS-to-HTTP downgrade.
     */
    private HttpURLConnection openHttpsConnection(URL initialUrl)
            throws Exception {
        URL currentUrl = initialUrl;

        for (int redirects = 0; redirects <= 5; redirects++) {
            if (!"https".equalsIgnoreCase(currentUrl.getProtocol())) {
                throw new Exception("Download redirect must remain HTTPS.");
            }

            HttpURLConnection current =
                    (HttpURLConnection) currentUrl.openConnection();
            connection = current;
            current.setConnectTimeout(15000);
            current.setReadTimeout(20000);
            current.setRequestProperty(
                    "User-Agent", "SJLauncher/1.0");
            current.setInstanceFollowRedirects(false);

            int status = current.getResponseCode();
            boolean redirect = status == HttpURLConnection.HTTP_MOVED_PERM
                    || status == HttpURLConnection.HTTP_MOVED_TEMP
                    || status == HttpURLConnection.HTTP_SEE_OTHER
                    || status == 307
                    || status == 308;

            if (!redirect) {
                return current;
            }

            String location = current.getHeaderField("Location");
            current.disconnect();
            connection = null;

            if (location == null || location.trim().isEmpty()) {
                throw new Exception("Download redirect has no destination.");
            }
            if (redirects == 5) {
                throw new Exception("Too many download redirects.");
            }

            URL nextUrl = new URL(currentUrl, location);
            if (!"https".equalsIgnoreCase(nextUrl.getProtocol())) {
                throw new Exception("Download redirect to non-HTTPS URL blocked.");
            }
            currentUrl = nextUrl;
        }

        throw new Exception("Too many download redirects.");
    }

    private void installRuntime() throws Exception {
        if (cancelled) {
            throw new InterruptedException(
                    "Download cancelled");
        }

        installing = true;

        handler.post(() -> {
            statusView.setText(
                    "Verifying and installing Java "
                    + runtimeJavaVersion + "...");

            progressBar.setIndeterminate(true);
            cancelButton.setEnabled(false);
            retryButton.setVisibility(View.GONE);
        });

        RuntimeArchiveInstaller.Result result =
                RuntimeArchiveInstaller.install(
                        getApplicationContext(),
                        outputFile,
                        runtimeJavaVersion);

        if (result == null || !result.success) {
            String message = result == null
                    ? "Installer returned no result."
                    : result.message;

            throw new Exception(
                    "Runtime installation failed: " + message);
        }

        handler.post(() -> {
            progressBar.setIndeterminate(false);
            progressBar.setProgress(100);
            percentView.setText("100%");

            statusView.setText(
                    "Java " + runtimeJavaVersion
                    + " Runtime installed.");

            sizeView.setText(
                    formatSize(outputFile.length()));

            speedView.setText("Installation completed");

            cancelButton.setVisibility(View.GONE);
            retryButton.setVisibility(View.GONE);
        });

        setResult(RESULT_OK);
    }

    private void updateProgress() {
        long elapsed = Math.max(
                1, System.currentTimeMillis() - startedAt);

        double bytesPerSecond =
                downloadedBytes * 1000.0 / elapsed;

        int percent = totalBytes > 0
                ? (int) Math.min(
                        100,
                        downloadedBytes * 100.0 / totalBytes)
                : 0;

        handler.post(() -> {
            if (totalBytes > 0) {
                progressBar.setIndeterminate(false);
                progressBar.setProgress(percent);
                percentView.setText(percent + "%");

                sizeView.setText(
                        formatSize(downloadedBytes)
                        + " / "
                        + formatSize(totalBytes));
            } else {
                sizeView.setText(
                        formatSize(downloadedBytes)
                        + " / Unknown");
            }

            speedView.setText(
                    "Speed: "
                    + formatSize((long) bytesPerSecond)
                    + "/s");
        });
    }

    private void showError(String message) {
        statusView.setText("Error: " + message);

        progressBar.setIndeterminate(false);
        cancelButton.setVisibility(View.GONE);
        retryButton.setVisibility(View.VISIBLE);
    }

    private String formatSize(long bytes) {
        if (bytes < 0) {
            return "Unknown";
        }

        double mb = bytes / (1024.0 * 1024.0);

        if (mb >= 1024) {
            return String.format(
                    Locale.US, "%.2f GB", mb / 1024.0);
        }

        return String.format(
                Locale.US, "%.2f MB", mb);
    }

    @Override
    protected void onDestroy() {
        // Do not interrupt runtime extraction mid-operation.
        if (!installing) {
            cancelled = true;

            HttpURLConnection c = connection;

            if (c != null) {
                c.disconnect();
            }
        }

        handler.removeCallbacksAndMessages(null);

        super.onDestroy();
    }
}

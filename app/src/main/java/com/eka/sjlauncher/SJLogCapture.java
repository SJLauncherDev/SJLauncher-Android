package com.eka.sjlauncher;

import android.content.Context;
import android.os.Build;
import android.os.Process;
import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class SJLogCapture {

    private static final String TAG = "SJLogCapture";
    private static final int MAX_LOG_CHARS = 4 * 1024 * 1024;
    private static final int MAX_SNAPSHOT_LINES = 10000;

    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)([\"']?(?:access[_-]?token|refresh[_-]?token|id[_-]?token|xsts[_-]?token|xbl[_-]?token|client[_-]?(?:secret|token)|api[_-]?key|password|token|secret)[\"']?\\s*[=:]\\s*)([\"']?)([^\\s,;&#\"']+)([\"']?)"
    );

    private static final Pattern BEARER_PATTERN = Pattern.compile(
            "(?i)Bearer\\s+[A-Za-z0-9._~+/-]+=*"
    );

    private static final Pattern QUERY_SECRET_PATTERN = Pattern.compile(
            "(?i)([?&](?:access[_-]?token|refresh[_-]?token|id[_-]?token|xsts[_-]?token|xbl[_-]?token|"
                    + "client[_-]?(?:secret|token)|api[_-]?key|password|session[_-]?token|"
                    + "authorization|token|secret|code)=)[^&#\\s]*"
    );

    private static volatile File latestLogFile;
    private static volatile Session activeSession;

    private SJLogCapture() {
    }

    public static Session startSession(Context context) throws Exception {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        synchronized (SJLogCapture.class) {
            if (activeSession != null) {
                activeSession.stop("Previous diagnostic session replaced.");
            }

            Context appContext = context.getApplicationContext();
            archivePreviousLog(appContext);
            Session session = new Session(appContext);
            try {
                session.start();
            } catch (Exception e) {
                session.stop("FAILED: could not start Logcat: " + e);
                throw e;
            }

            activeSession = session;
            latestLogFile = session.getFile();
            Log.i(TAG, "Live launch diagnostic session started for PID "
                    + Process.myPid() + ".");
            return session;
        }
    }

    public static File capture(Context context) throws Exception {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }

        Context appContext = context.getApplicationContext();

        // If a launch is still being recorded, share that live file. Otherwise
        // take a fresh snapshot: a previous process may have left a non-empty
        // cache file, and returning it here would silently share stale logs.
        Session session = activeSession;
        if (session != null && session.isActive()) {
            File liveFile = session.getFile();
            if (liveFile.isFile() && liveFile.length() > 0L) {
                return liveFile;
            }
        }

        File logDirectory = getLogDirectory(appContext);
        File latest = new File(logDirectory, "sjlauncher-latest.log");
        File previous = new File(logDirectory, "sjlauncher-previous.log");

        try {
            return captureSnapshot(appContext, latest);
        } catch (Exception snapshotError) {
            // Preserve access to the last completed launch log if Android
            // restricts the one-time Logcat snapshot on this device.
            if (previous.isFile() && previous.length() > 0L) {
                Log.w(TAG, "Fresh Logcat snapshot failed; sharing previous log.",
                        snapshotError);
                return previous;
            }
            throw snapshotError;
        }
    }

    private static File getLogDirectory(Context appContext) throws IOException {
        File directory = new File(appContext.getCacheDir(), "diagnostics");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Could not create diagnostics cache directory.");
        }
        return directory;
    }

    private static void archivePreviousLog(Context appContext) throws IOException {
        File logDirectory = getLogDirectory(appContext);
        File current = new File(logDirectory, "sjlauncher-latest.log");
        if (!current.isFile() || current.length() <= 0L) return;

        File previous = new File(logDirectory, "sjlauncher-previous.log");
        if (previous.exists() && !previous.delete()) {
            Log.w(TAG, "Could not replace the previous diagnostic archive.");
            return;
        }
        if (!current.renameTo(previous)) {
            Log.w(TAG, "Could not archive the previous diagnostic log.");
        } else {
            Log.i(TAG, "Previous launch log archived before starting a new session.");
        }
    }

    private static File captureSnapshot(Context appContext, File logFile)
            throws Exception {
        int processId = Process.myPid();
        StringBuilder output = new StringBuilder();

        output.append("SJ Launcher Diagnostic Log\n");
        output.append("Capture mode: one-time snapshot (main, system and crash buffers)\n");
        output.append("Package: ").append(appContext.getPackageName()).append('\n');
        output.append("Android SDK: ").append(Build.VERSION.SDK_INT).append('\n');
        output.append("Process ID: ").append(processId).append('\n');
        output.append("Captured: ").append(new Date()).append("\n\n");
        output.append("===== APP PROCESS LOGCAT SNAPSHOT =====\n");

        // Include the crash buffer and system-side debuggerd records.
        // A PID-only filter hides the native tombstone/backtrace because those
        // lines are emitted by debuggerd rather than by the launcher PID.
        java.lang.Process process = new ProcessBuilder(
                "logcat",
                "-d",
                "-v",
                "threadtime",
                "-b", "main",
                "-b", "system",
                "-b", "crash",
                "*:S",
                "SJLauncher:V",
                "SJRuntimeBootstrap:V",
                "SJNativeRuntime:V",
                "SJNativeBridge:V",
                "SJNativeLauncher:V",
                "SJRenderer:V",
                "SJLaunchEngine:V",
                "SJLogCapture:V",
                "SJInstallerService:V",
                "SJForgeLikeInstaller:V",
                "SJAwtBridge:V",
                "libc:V",
                "DEBUG:V",
                "debuggerd:V",
                "crash_dump64:V",
                "tombstoned:V",
                "-t",
                String.valueOf(MAX_SNAPSHOT_LINES)
        ).redirectErrorStream(true).start();

        boolean truncated = false;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String safeLine = redactSecrets(line);
                if (output.length() + safeLine.length() + 1 > MAX_LOG_CHARS) {
                    truncated = true;
                    break;
                }
                output.append(safeLine).append('\n');
            }
        }

        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("Logcat snapshot timed out.");
        }

        if (process.exitValue() != 0 && output.length() == 0) {
            throw new IllegalStateException(
                    "logcat exited with code " + process.exitValue()
            );
        }

        if (truncated) {
            output.append("\n[Snapshot truncated at 4 MB]\n");
        }

        try (FileOutputStream stream = new FileOutputStream(logFile, false)) {
            stream.write(output.toString().getBytes(StandardCharsets.UTF_8));
            stream.flush();
            stream.getFD().sync();
        }

        latestLogFile = logFile;
        return logFile;
    }

    public static final class Session {
        private final File file;
        private final int processId;
        private BufferedWriter writer;
        private java.lang.Process logcatProcess;
        private Thread readerThread;
        private volatile boolean stopping;
        private volatile boolean stopped;
        private boolean truncated;
        private int writtenChars;

        private Session(Context appContext) throws Exception {
            processId = Process.myPid();
            file = new File(getLogDirectory(appContext), "sjlauncher-latest.log");
            writer = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(file, false),
                    StandardCharsets.UTF_8
            ));

            writeLine("SJ Launcher Diagnostic Log");
            writeLine("Capture mode: continuous main, system and crash buffers");
            writeLine("Package: " + appContext.getPackageName());
            writeLine("Android SDK: " + Build.VERSION.SDK_INT);
            writeLine("Process ID: " + processId);
            writeLine("Started: " + new Date());
            writeLine("");
            writeLine("===== LIVE APP PROCESS LOGCAT =====");
        }

        private File getFile() {
            return file;
        }

        private boolean isActive() {
            return !stopping && !stopped;
        }

        private void start() throws Exception {
            // Do not PID-filter the live stream: Android's native crash
            // backtrace is written by debuggerd into the crash/system buffers.
            logcatProcess = new ProcessBuilder(
                    "logcat",
                    "-v",
                    "threadtime",
                    "-b", "main",
                    "-b", "system",
                    "-b", "crash",
                    "*:S",
                    "SJLauncher:V",
                    "SJRuntimeBootstrap:V",
                    "SJNativeRuntime:V",
                    "SJNativeBridge:V",
                    "SJNativeLauncher:V",
                    "SJRenderer:V",
                    "SJLaunchEngine:V",
                    "SJLogCapture:V",
                    "SJInstallerService:V",
                    "SJForgeLikeInstaller:V",
                    "SJAwtBridge:V",
                    "libc:V",
                    "DEBUG:V",
                    "debuggerd:V",
                    "crash_dump64:V",
                    "tombstoned:V"
            ).redirectErrorStream(true).start();

            readerThread = new Thread(this::readLogcat, "SJ-Live-Logcat");
            readerThread.setDaemon(true);
            readerThread.start();
        }

        private void readLogcat() {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            logcatProcess.getInputStream(),
                            StandardCharsets.UTF_8
                    ))) {
                String line;
                while (!stopped && (line = reader.readLine()) != null) {
                    appendLogLine(line);
                }
            } catch (Exception e) {
                if (!stopped) {
                    appendLogLine("[Logcat reader error: " + e + "]");
                    Log.e(TAG, "Live Logcat reader failed", e);
                }
            }
        }

        private synchronized void appendLogLine(String line) {
            if (writer == null || stopped) {
                return;
            }

            String safeLine = redactSecrets(line);
            if (writtenChars + safeLine.length() + 1 > MAX_LOG_CHARS) {
                if (!truncated) {
                    truncated = true;
                    writeLine("[Live log reached the 4 MB limit; remaining lines omitted]");
                }
                return;
            }

            writeLine(safeLine);
            writtenChars += safeLine.length() + 1;
        }

        private synchronized void writeLine(String line) {
            if (writer == null) {
                return;
            }
            try {
                writer.write(line);
                writer.newLine();
                writer.flush();
            } catch (Exception e) {
                Log.e(TAG, "Could not write diagnostic log", e);
            }
        }

        public void stop(String outcome) {
            // Claim shutdown once without holding this monitor while waiting
            // for the reader thread; the reader also synchronizes on this
            // session when appending lines.
            synchronized (this) {
                if (stopping || stopped) {
                    return;
                }
                stopping = true;
            }
            // Drain the Logcat pipe before closing the file. Setting stopped
            // before destroying logcat can discard the final exception lines.

            try {
                if (logcatProcess != null) {
                    logcatProcess.destroy();
                    if (!logcatProcess.waitFor(2, TimeUnit.SECONDS)) {
                        logcatProcess.destroyForcibly();
                        logcatProcess.waitFor(2, TimeUnit.SECONDS);
                    }
                }
                if (readerThread != null) {
                    readerThread.join(2500);
                }
            } catch (Exception e) {
                Log.w(TAG, "Error stopping live Logcat process", e);
                if (logcatProcess != null) {
                    logcatProcess.destroyForcibly();
                }
            }

            stopped = true;

            synchronized (this) {
                writeLine("");
                writeLine("===== LAUNCH RESULT =====");
                writeLine("Finished: " + new Date());
                writeLine("Outcome: " + redactSecrets(
                        outcome == null || outcome.trim().isEmpty()
                                ? "Launch call finished."
                                : outcome
                ));
                try {
                    if (writer != null) {
                        writer.flush();
                        writer.close();
                        writer = null;
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Could not finalize diagnostic log", e);
                }
            }

            synchronized (SJLogCapture.class) {
                if (activeSession == this) {
                    activeSession = null;
                }
            }
            latestLogFile = file;
            Log.i(TAG, "Live launch diagnostic session saved.");
        }

        public void stop() {
            stop("Launch call finished.");
        }
    }

    static String redactSecrets(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        // Redact bearer credentials first. Otherwise the key/value matcher
        // can consume only the word "Bearer" and leave the credential exposed.
        String safe = BEARER_PATTERN.matcher(value)
                .replaceAll("Bearer [REDACTED]");
        java.util.regex.Matcher queryMatcher = Pattern.compile(
                "([?&])([^=&#]+)=([^&#]*)"
        ).matcher(safe);
        StringBuffer queryRedacted = new StringBuffer();
        while (queryMatcher.find()) {
            String key = queryMatcher.group(2).toLowerCase(java.util.Locale.ROOT);
            boolean secretQuery = key.contains("token")
                    || key.contains("secret")
                    || key.contains("password")
                    || key.contains("authorization")
                    || key.contains("api_key")
                    || key.contains("api-key")
                    || key.equals("code");
            String replacement = queryMatcher.group(1) + queryMatcher.group(2) + "="
                    + (secretQuery ? "[REDACTED]" : queryMatcher.group(3));
            queryMatcher.appendReplacement(queryRedacted,
                    java.util.regex.Matcher.quoteReplacement(replacement));
        }
        queryMatcher.appendTail(queryRedacted);
        safe = queryRedacted.toString();
        return SECRET_PATTERN.matcher(safe)
                .replaceAll("$1$2[REDACTED]$4");
    }
}

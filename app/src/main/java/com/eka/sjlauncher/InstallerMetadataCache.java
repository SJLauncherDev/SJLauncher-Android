package com.eka.sjlauncher;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Small disk cache for remote loader version metadata.
 * Cached metadata is only used for the version picker; installer JARs are
 * still downloaded and validated separately when the user confirms install.
 */
public final class InstallerMetadataCache {
    private static final long DEFAULT_MAX_AGE_MS = 12L * 60L * 60L * 1000L;

    private InstallerMetadataCache() {
    }

    public static String readFresh(Context context, String fileName) {
        return readFresh(context, fileName, DEFAULT_MAX_AGE_MS);
    }

    public static String readFresh(Context context, String fileName, long maxAgeMs) {
        File file = cacheFile(context, fileName);
        if (file == null || !file.isFile() || file.length() <= 0L
                || file.length() > 4L * 1024L * 1024L) {
            return null;
        }
        long age = System.currentTimeMillis() - file.lastModified();
        if (age < 0L || age > maxAgeMs) return null;

        StringBuilder result = new StringBuilder((int) file.length());
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line).append('\n');
            }
            return result.length() == 0 ? null : result.toString();
        } catch (Exception ignored) {
            return null;
        }
    }

    public static void write(Context context, String fileName, String content) {
        if (content == null || content.isEmpty()) return;
        File file = cacheFile(context, fileName);
        if (file == null) return;
        File parent = file.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) return;

        File temporary = new File(parent, file.getName() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            output.write(content.getBytes(StandardCharsets.UTF_8));
            output.flush();
            if (file.exists() && !file.delete()) {
                temporary.delete();
                return;
            }
            if (!temporary.renameTo(file)) {
                temporary.delete();
            }
        } catch (Exception ignored) {
            temporary.delete();
        }
    }

    private static File cacheFile(Context context, String fileName) {
        if (context == null || fileName == null
                || !fileName.matches("[A-Za-z0-9._-]+")) {
            return null;
        }
        return new File(new File(context.getCacheDir(), "installer-version-cache"),
                fileName);
    }
}

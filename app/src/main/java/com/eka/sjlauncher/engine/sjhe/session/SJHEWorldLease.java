package com.eka.sjlauncher.engine.sjhe.session;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;

/**
 * Process-level exclusive writer lease for a world directory.
 * The lock file is intentionally retained; the OS lock is released on close
 * or process death, so stale lock-file presence is not treated as ownership.
 */
public final class SJHEWorldLease implements Closeable {
    private final RandomAccessFile file;
    private final FileChannel channel;
    private final FileLock lock;
    private boolean closed;

    private SJHEWorldLease(RandomAccessFile file, FileChannel channel, FileLock lock) {
        this.file = file;
        this.channel = channel;
        this.lock = lock;
    }

    public static SJHEWorldLease acquire(File worldDirectory) throws IOException {
        if (worldDirectory == null || !worldDirectory.isDirectory()
                || !worldDirectory.canRead() || !worldDirectory.canWrite()) {
            throw new IOException("World directory is not accessible.");
        }
        File lockFile = new File(worldDirectory, ".sjhe-world.lock");
        RandomAccessFile file = new RandomAccessFile(lockFile, "rw");
        FileChannel channel = file.getChannel();
        try {
            FileLock lock = channel.tryLock();
            if (lock == null) throw new IOException("World is already in use by another session.");
            return new SJHEWorldLease(file, channel, lock);
        } catch (OverlappingFileLockException busy) {
            closeQuietly(channel, file);
            throw new IOException("World is already in use by this process.", busy);
        } catch (IOException failure) {
            closeQuietly(channel, file);
            throw failure;
        } catch (RuntimeException failure) {
            closeQuietly(channel, file);
            throw failure;
        }
    }

    @Override public synchronized void close() throws IOException {
        if (closed) return;
        closed = true;
        IOException failure = null;
        try { if (lock.isValid()) lock.release(); }
        catch (IOException e) { failure = e; }
        try { channel.close(); }
        catch (IOException e) { if (failure == null) failure = e; }
        try { file.close(); }
        catch (IOException e) { if (failure == null) failure = e; }
        if (failure != null) throw failure;
    }

    private static void closeQuietly(FileChannel channel, RandomAccessFile file) {
        try { channel.close(); } catch (IOException ignored) { }
        try { file.close(); } catch (IOException ignored) { }
    }
}

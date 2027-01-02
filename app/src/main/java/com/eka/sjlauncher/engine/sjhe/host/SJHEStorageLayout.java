package com.eka.sjlauncher.engine.sjhe.host;

import android.content.Context;

import java.io.File;

/**
 * Explicit owner of SJHE app-private storage locations.
 *
 * inspect() must remain side-effect free; call prepare() only when a launch
 * or import workflow is actually ready to create these directories.
 */
public final class SJHEStorageLayout {
    private final File root;
    private final File engine;
    private final File sessions;
    private final File imports;
    private final File diagnostics;
    private final File staging;

    private SJHEStorageLayout(File root) {
        this.root = root;
        this.engine = child(root, "engine");
        this.sessions = child(root, "sessions");
        this.imports = child(root, "imports");
        this.diagnostics = child(root, "diagnostics");
        this.staging = child(root, "staging");
    }

    public static SJHEStorageLayout prepare(Context context) {
        if (context == null) throw new IllegalArgumentException("Android context is required.");
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        File base = app.getNoBackupFilesDir();
        if (base == null) throw new IllegalStateException("No private SJHE storage root is available.");
        SJHEStorageLayout layout = new SJHEStorageLayout(child(base, "sjhe"));
        ensure(layout.root);
        ensure(layout.engine);
        ensure(layout.sessions);
        ensure(layout.imports);
        ensure(layout.diagnostics);
        ensure(layout.staging);
        return layout;
    }

    public File getRoot() { return root; }
    public File getEngineDirectory() { return engine; }
    public File getSessionsDirectory() { return sessions; }
    public File getImportsDirectory() { return imports; }
    public File getDiagnosticsDirectory() { return diagnostics; }
    public File getStagingDirectory() { return staging; }

    /** Resolve one child without permitting absolute paths or parent traversal. */
    public File resolveUnderRoot(String relativePath) {
        if (relativePath == null || relativePath.trim().isEmpty()) {
            throw new IllegalArgumentException("A relative path is required.");
        }
        File candidate = new File(root, relativePath);
        try {
            String rootPath = root.getCanonicalPath() + File.separator;
            String candidatePath = candidate.getCanonicalPath();
            if (!candidatePath.startsWith(rootPath)) {
                throw new IllegalArgumentException("Path escapes SJHE storage.");
            }
            return candidate;
        } catch (java.io.IOException error) {
            throw new IllegalArgumentException("Cannot validate SJHE storage path.", error);
        }
    }

    private static File child(File parent, String name) {
        return new File(parent, name);
    }

    private static void ensure(File directory) {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IllegalStateException("Cannot create SJHE directory: " + directory);
        }
        if (!directory.canRead() || !directory.canWrite()) {
            throw new IllegalStateException("SJHE directory is not accessible: " + directory);
        }
    }
}

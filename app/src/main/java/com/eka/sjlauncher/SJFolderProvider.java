package com.eka.sjlauncher;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsProvider;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

public class SJFolderProvider extends DocumentsProvider {

    private static final String ROOT_ID = "sj_launcher_root";

    private static final String[] ROOT_COLUMNS = {
            DocumentsContract.Root.COLUMN_ROOT_ID,
            DocumentsContract.Root.COLUMN_DOCUMENT_ID,
            DocumentsContract.Root.COLUMN_TITLE,
            DocumentsContract.Root.COLUMN_FLAGS,
            DocumentsContract.Root.COLUMN_MIME_TYPES
    };

    private static final String[] DOC_COLUMNS = {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_FLAGS,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
    };

    @Override
    public boolean onCreate() {
        return true;
    }

    private File baseDir() throws FileNotFoundException {
        try {
            File base = LauncherStorage.getAppStorage(
                    getContext()
            ).getCanonicalFile();

            if (!base.exists() && !base.mkdirs()) {
                throw new IOException("Cannot create SJLauncher storage");
            }

            // MJLauncher-style top-level directories.
            String[] folders = {
                    "components",
                    "runtimes",
                    "instances",
                    "shared_dir"
            };

            for (String name : folders) {
                File folder = new File(base, name);

                if (!folder.exists()) {
                    folder.mkdirs();
                }
            }

            return base;

        } catch (Exception e) {
            FileNotFoundException error =
                    new FileNotFoundException(
                            "SJLauncher storage unavailable: "
                                    + e.getMessage()
                    );

            error.initCause(e);
            throw error;
        }
    }

    @Override
    public Cursor queryRoots(String[] projection) {
        if (projection == null) {
            projection = ROOT_COLUMNS;
        }

        MatrixCursor cursor = new MatrixCursor(projection);

        try {
            File base = baseDir();

            MatrixCursor.RowBuilder row = cursor.newRow();

            for (String col : projection) {
                switch (col) {
                    case DocumentsContract.Root.COLUMN_ROOT_ID:
                        row.add(ROOT_ID);
                        break;

                    case DocumentsContract.Root.COLUMN_DOCUMENT_ID:
                        row.add(base.getAbsolutePath());
                        break;

                    case DocumentsContract.Root.COLUMN_TITLE:
                        row.add("SJLauncher");
                        break;

                    case DocumentsContract.Root.COLUMN_FLAGS:
                        row.add(
                                DocumentsContract.Root.FLAG_LOCAL_ONLY
                        );
                        break;

                    case DocumentsContract.Root.COLUMN_MIME_TYPES:
                        row.add("*/*");
                        break;

                    default:
                        row.add(null);
                        break;
                }
            }

        } catch (FileNotFoundException e) {
            android.util.Log.e(
                    "SJFolderProvider",
                    "Root unavailable",
                    e
            );
        }

        return cursor;
    }

    private File safeFile(String id)
            throws FileNotFoundException {

        try {
            File base = baseDir();
            File file = new File(id).getCanonicalFile();

            if (!file.toPath().startsWith(base.toPath())) {
                throw new FileNotFoundException(
                        "Access outside SJLauncher directory denied"
                );
            }

            return file;

        } catch (IOException e) {
            FileNotFoundException error =
                    new FileNotFoundException(e.getMessage());

            error.initCause(e);
            throw error;
        }
    }

    private String mime(File file) {
        if (file.isDirectory()) {
            return DocumentsContract.Document.MIME_TYPE_DIR;
        }

        String name = file.getName();
        int dot = name.lastIndexOf('.');

        if (dot >= 0 && dot < name.length() - 1) {
            String extension = name.substring(dot + 1)
                    .toLowerCase(java.util.Locale.ROOT);

            String type = MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(extension);

            if (type != null) {
                return type;
            }
        }

        return "application/octet-stream";
    }

    private void addRow(MatrixCursor cursor, File file) {
        MatrixCursor.RowBuilder row = cursor.newRow();

        for (String col : cursor.getColumnNames()) {
            switch (col) {
                case DocumentsContract.Document.COLUMN_DOCUMENT_ID:
                    row.add(file.getAbsolutePath());
                    break;

                case DocumentsContract.Document.COLUMN_DISPLAY_NAME:
                    row.add(file.getName());
                    break;

                case DocumentsContract.Document.COLUMN_MIME_TYPE:
                    row.add(mime(file));
                    break;

                case DocumentsContract.Document.COLUMN_FLAGS:
                    // Read-only provider. No unsupported delete/edit flags.
                    row.add(0);
                    break;

                case DocumentsContract.Document.COLUMN_SIZE:
                    row.add(file.isFile() ? file.length() : 0);
                    break;

                case DocumentsContract.Document.COLUMN_LAST_MODIFIED:
                    row.add(file.lastModified());
                    break;

                default:
                    row.add(null);
                    break;
            }
        }
    }

    private Cursor oneFile(File file, String[] projection) {
        MatrixCursor cursor = new MatrixCursor(
                projection == null ? DOC_COLUMNS : projection
        );

        addRow(cursor, file);

        return cursor;
    }

    @Override
    public Cursor queryDocument(
            String documentId,
            String[] projection
    ) throws FileNotFoundException {

        return oneFile(
                safeFile(documentId),
                projection
        );
    }

    @Override
    public Cursor queryChildDocuments(
            String parentDocumentId,
            String[] projection,
            String sortOrder
    ) throws FileNotFoundException {

        File parent = safeFile(parentDocumentId);

        if (!parent.isDirectory()) {
            throw new FileNotFoundException(
                    "Not a directory"
            );
        }

        MatrixCursor cursor = new MatrixCursor(
                projection == null ? DOC_COLUMNS : projection
        );

        File[] files = parent.listFiles();

        if (files == null) {
            return cursor;
        }

        java.util.Arrays.sort(
                files,
                (first, second) -> {
                    if (first.isDirectory()
                            && !second.isDirectory()) {
                        return -1;
                    }

                    if (!first.isDirectory()
                            && second.isDirectory()) {
                        return 1;
                    }

                    return first.getName().compareToIgnoreCase(
                            second.getName()
                    );
                }
        );

        for (File file : files) {
            addRow(cursor, file);
        }

        return cursor;
    }

    @Override
    public String getDocumentType(String documentId)
            throws FileNotFoundException {

        return mime(safeFile(documentId));
    }

    @Override
    public ParcelFileDescriptor openDocument(
            String documentId,
            String mode,
            android.os.CancellationSignal signal
    ) throws FileNotFoundException {

        File file = safeFile(documentId);

        if (!file.isFile()) {
            throw new FileNotFoundException("Not a file");
        }

        if (!"r".equals(mode)) {
            throw new FileNotFoundException(
                    "Read-only access is supported"
            );
        }

        return ParcelFileDescriptor.open(
                file,
                ParcelFileDescriptor.MODE_READ_ONLY
        );
    }
}

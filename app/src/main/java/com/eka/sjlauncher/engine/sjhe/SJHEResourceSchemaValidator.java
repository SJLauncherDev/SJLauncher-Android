package com.eka.sjlauncher.engine.sjhe;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;

/**
 * Structural validation for the two required Horizon resource JSON documents.
 *
 * The exact upstream schema is intentionally not guessed here. This validator
 * verifies safe file placement, bounded size, complete JSON syntax and an
 * object/array root; version-specific semantic validation can be added once
 * the resource format is documented.
 */
public final class SJHEResourceSchemaValidator {
    private static final long MAX_JSON_BYTES = 8L * 1024L * 1024L;

    public enum Status {
        VALID,
        RESOURCE_DIRECTORY_MISSING,
        INVALID_RESOURCE_DIRECTORY,
        REQUIRED_FILE_MISSING,
        INVALID_FILE_PATH,
        EMPTY_FILE,
        FILE_TOO_LARGE,
        INVALID_JSON,
        UNSUPPORTED_JSON_ROOT
    }

    public static final class Result {
        private final Status status;
        private final String fileName;
        private final String detail;

        private Result(Status status, String fileName, String detail) {
            this.status = status;
            this.fileName = fileName;
            this.detail = detail;
        }

        public Status getStatus() { return status; }
        public String getFileName() { return fileName; }
        public String getDetail() { return detail; }
        public boolean isValid() { return status == Status.VALID; }
    }

    private SJHEResourceSchemaValidator() { }

    public static Result validateDirectory(File directory) {
        if (directory == null || !directory.exists()) {
            return result(Status.RESOURCE_DIRECTORY_MISSING, null,
                    "Resource directory does not exist.");
        }
        try {
            File root = directory.getCanonicalFile();
            if (!root.isDirectory() || !root.equals(directory.getAbsoluteFile())) {
                return result(Status.INVALID_RESOURCE_DIRECTORY, null,
                        "Resource directory is not a canonical directory.");
            }

            for (String name : new String[]{"attributes.json", "registries.json"}) {
                File file = new File(root, name);
                if (!file.exists() || !file.isFile()) {
                    return result(Status.REQUIRED_FILE_MISSING, name,
                            name + " is missing.");
                }
                if (!file.getCanonicalFile().getParentFile().equals(root)) {
                    return result(Status.INVALID_FILE_PATH, name,
                            name + " resolves outside the resource directory.");
                }
                if (file.length() <= 0) {
                    return result(Status.EMPTY_FILE, name, name + " is empty.");
                }
                if (file.length() > MAX_JSON_BYTES) {
                    return result(Status.FILE_TOO_LARGE, name,
                            name + " exceeds the 8 MiB validation limit.");
                }
                Result parsed = validateJson(file, name);
                if (!parsed.isValid()) return parsed;
            }
            return result(Status.VALID, null,
                    "Required Horizon resource JSON documents are structurally valid.");
        } catch (IOException error) {
            return result(Status.INVALID_RESOURCE_DIRECTORY, null,
                    error.getMessage() == null ? "Cannot inspect resource directory." : error.getMessage());
        }
    }

    private static Result validateJson(File file, String name) {
        try {
            StringBuilder json = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), "UTF-8"))) {
                char[] buffer = new char[4096];
                int read;
                int total = 0;
                while ((read = reader.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_JSON_BYTES) {
                        return result(Status.FILE_TOO_LARGE, name,
                                name + " exceeds the 8 MiB validation limit.");
                    }
                    json.append(buffer, 0, read);
                }
            }

            JSONTokener tokener = new JSONTokener(json.toString());
            Object value = tokener.nextValue();
            if (tokener.nextClean() != 0) {
                return result(Status.INVALID_JSON, name,
                        name + " contains trailing data after the JSON document.");
            }
            if (!(value instanceof JSONObject) && !(value instanceof JSONArray)) {
                return result(Status.UNSUPPORTED_JSON_ROOT, name,
                        name + " must contain a JSON object or array at its root.");
            }
            return result(Status.VALID, name, "Valid JSON.");
        } catch (IOException | JSONException error) {
            return result(Status.INVALID_JSON, name,
                    error.getMessage() == null ? "Invalid JSON document." : error.getMessage());
        }
    }

    private static Result result(Status status, String fileName, String detail) {
        return new Result(status, fileName, detail);
    }
}

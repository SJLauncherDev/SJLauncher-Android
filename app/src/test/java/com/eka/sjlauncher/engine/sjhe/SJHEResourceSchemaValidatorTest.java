package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

import static org.junit.Assert.*;

public class SJHEResourceSchemaValidatorTest {

    @Test public void acceptsRequiredJsonObjectAndArrayDocuments() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "attributes.json"), "{\"resource_format\":7}");
            write(new File(root, "registries.json"), "[{\"id\":\"minecraft:block\"}]");

            SJHEResourceSchemaValidator.Result result =
                    SJHEResourceSchemaValidator.validateDirectory(root);

            assertTrue(result.getDetail(), result.isValid());
            assertEquals(SJHEResourceSchemaValidator.Status.VALID, result.getStatus());
        } finally {
            delete(root);
        }
    }

    @Test public void rejectsMalformedJsonAndTrailingDocuments() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "attributes.json"), "{invalid");
            write(new File(root, "registries.json"), "{}");
            assertEquals(SJHEResourceSchemaValidator.Status.INVALID_JSON,
                    SJHEResourceSchemaValidator.validateDirectory(root).getStatus());

            write(new File(root, "attributes.json"), "{} {}");
            assertEquals(SJHEResourceSchemaValidator.Status.INVALID_JSON,
                    SJHEResourceSchemaValidator.validateDirectory(root).getStatus());
        } finally {
            delete(root);
        }
    }

    @Test public void rejectsMissingRequiredFile() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "attributes.json"), "{}");
            assertEquals(SJHEResourceSchemaValidator.Status.REQUIRED_FILE_MISSING,
                    SJHEResourceSchemaValidator.validateDirectory(root).getStatus());
        } finally {
            delete(root);
        }
    }

    @Test public void rejectsScalarJsonRoot() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "attributes.json"), "true");
            write(new File(root, "registries.json"), "{}");
            assertEquals(SJHEResourceSchemaValidator.Status.UNSUPPORTED_JSON_ROOT,
                    SJHEResourceSchemaValidator.validateDirectory(root).getStatus());
        } finally {
            delete(root);
        }
    }

    private static File createDirectory() throws IOException {
        File root = File.createTempFile("sjhe-schema-", "");
        if (!root.delete() || !root.mkdir()) throw new IOException("Cannot create test directory.");
        return root;
    }

    private static void write(File file, String value) throws IOException {
        try (FileWriter writer = new FileWriter(file)) { writer.write(value); }
    }

    private static void delete(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) delete(child);
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}

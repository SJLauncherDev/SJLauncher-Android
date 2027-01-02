package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

import static org.junit.Assert.*;

public class SJHEJsonResourceRegistryServiceTest {

    @Test public void resolvesEntryFromIdKeyedRegistryJson() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "registries.json"),
                    "{\"minecraft:block\":{\"minecraft:stone\":{\"id\":\"minecraft:stone\","
                    + "\"default_state\":1}}}");
            SJHEJsonResourceRegistryService service =
                    new SJHEJsonResourceRegistryService("26.3", root);

            SJHEResourceRegistryService.LookupResult result =
                    service.lookup("minecraft:block", "minecraft:stone");

            assertEquals(SJHEResourceRegistryService.LookupResult.Status.FOUND,
                    result.getStatus());
            assertTrue(result.getValue().contains("\"default_state\":1"));
            assertEquals("26.3", service.getGameVersion());
        } finally {
            delete(root);
        }
    }

    @Test public void resolvesEntryFromArrayWithIdFields() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "registries.json"),
                    "{\"registries\":[{\"id\":\"minecraft:item\","
                    + "\"entries\":[{\"id\":\"minecraft:apple\",\"protocol_id\":4}]}]}");
            SJHEJsonResourceRegistryService service =
                    new SJHEJsonResourceRegistryService("26.4", root);

            SJHEResourceRegistryService.LookupResult result =
                    service.lookup("minecraft:item", "minecraft:apple");

            assertEquals(SJHEResourceRegistryService.LookupResult.Status.FOUND,
                    result.getStatus());
            assertTrue(result.getValue().contains("minecraft:apple"));
        } finally {
            delete(root);
        }
    }

    @Test public void resolvesAttributeFromAttributesJson() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "attributes.json"),
                    "{\\"version\\":\\"26.3\\",\\"resource_format\\":7}");
            SJHEJsonResourceRegistryService service =
                    new SJHEJsonResourceRegistryService("26.3", root);

            SJHEResourceRegistryService.LookupResult result =
                    service.lookupAttribute("resource_format");

            assertEquals(SJHEResourceRegistryService.LookupResult.Status.FOUND,
                    result.getStatus());
            assertEquals("7", result.getValue());
        } finally {
            delete(root);
        }
    }

    @Test public void reportsMissingIdsAndInvalidIdentifiers() throws Exception {
        File root = createDirectory();
        try {
            write(new File(root, "registries.json"), "{\"minecraft:block\":{}}");
            SJHEJsonResourceRegistryService service =
                    new SJHEJsonResourceRegistryService("26.4.1", root);

            assertEquals(SJHEResourceRegistryService.LookupResult.Status.NOT_FOUND,
                    service.lookup("minecraft:block", "minecraft:stone").getStatus());
            assertEquals(SJHEResourceRegistryService.LookupResult.Status.INVALID_ID,
                    service.lookup("../block", "minecraft:stone").getStatus());
        } finally {
            delete(root);
        }
    }

    @Test public void reportsUnavailableOrInvalidResourceData() throws Exception {
        File missing = createDirectory();
        try {
            SJHEJsonResourceRegistryService service =
                    new SJHEJsonResourceRegistryService("26.3", missing);
            assertEquals(SJHEResourceRegistryService.LookupResult.Status.RESOURCE_UNAVAILABLE,
                    service.lookup("minecraft:block", "minecraft:stone").getStatus());
            assertEquals(SJHEResourceRegistryService.LookupResult.Status.RESOURCE_UNAVAILABLE,
                    new SJHEJsonResourceRegistryService("26.3", null)
                            .lookup("minecraft:block", "minecraft:stone").getStatus());

            write(new File(missing, "registries.json"), "{invalid-json");
            assertEquals(SJHEResourceRegistryService.LookupResult.Status.INVALID_DATA,
                    service.lookup("minecraft:block", "minecraft:stone").getStatus());
        } finally {
            delete(missing);
        }
    }

    private static File createDirectory() throws IOException {
        File root = File.createTempFile("sjhe-registry-", "");
        if (!root.delete() || !root.mkdir()) throw new IOException("Cannot create test directory.");
        return root;
    }

    private static void write(File file, String value) throws IOException {
        try (FileWriter writer = new FileWriter(file)) {
            writer.write(value);
        }
    }

    private static void delete(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) delete(child);
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}

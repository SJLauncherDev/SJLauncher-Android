package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

import static org.junit.Assert.*;

public class SJHESharedEngineServicesTest {

    @Test public void eachVersionAdapterProvidesMatchingServiceBundle() {
        SJHEVersionAdapter[] adapters = {
                new SJHE_26_3_Adapter(),
                new SJHE_26_4_Adapter(),
                new SJHE_26_4_1_Adapter()
        };

        for (SJHEVersionAdapter adapter : adapters) {
            assertTrue(adapter instanceof SJHEEngineServiceProvider);
            SJHESharedEngineServices services =
                    ((SJHEEngineServiceProvider) adapter).getSharedEngineServices();
            assertNotNull(services);
            assertEquals(adapter.getGameVersion(), services.getGameVersion());
            assertEquals(adapter.getGameVersion(),
                    services.getGameplay().getGameVersion());
            assertEquals(adapter.getGameVersion(),
                    services.getWorld().getGameVersion());
            assertEquals(adapter.getGameVersion(),
                    services.getNetwork().getGameVersion());
            assertEquals(adapter.getGameVersion(),
                    services.getResources().getGameVersion());
        }
    }

    @Test public void unavailableServicesFailClosed() {
        SJHESharedEngineServices services =
                SJHEUnavailableServiceFactory.create("26.3");

        assertEquals(SJHEGameplayService.CapabilityState.API_DEFINED,
                services.getGameplay().getCapabilityState());
        assertEquals(SJHEWorldService.OperationResult.NOT_IMPLEMENTED,
                services.getWorld().openWorld("test-world"));
        assertTrue(services.getRendering().getAvailableBackends().isEmpty());
        assertEquals(SJHERenderingBackendService.OperationResult.NOT_IMPLEMENTED,
                services.getRendering().initialize());
        assertEquals(SJHENetworkCompatibilityService.CompatibilityResult.Status.NOT_IMPLEMENTED,
                services.getNetwork().checkProtocol(777).getStatus());
        assertEquals(SJHEResourceRegistryService.LookupResult.Status.RESOURCE_UNAVAILABLE,
                services.getResources().lookup("minecraft:block", "minecraft:stone")
                        .getStatus());
    }

    @Test public void resourceRootIsWiredIntoSharedRegistryService() throws Exception {
        File root = File.createTempFile("sjhe-service-root-", "");
        assertTrue(root.delete());
        assertTrue(root.mkdir());
        try {
            File registries = new File(root, "registries.json");
            try (FileWriter writer = new FileWriter(registries)) {
                writer.write("{\\"minecraft:block\\":{\\"minecraft:stone\\":{\\"id\\":\\"minecraft:stone\\"}}}");
            }

            SJHESharedEngineServices services =
                    SJHEUnavailableServiceFactory.create("26.3", root);
            SJHEResourceRegistryService.LookupResult result =
                    services.getResources().lookup("minecraft:block", "minecraft:stone");

            assertEquals(SJHEResourceRegistryService.LookupResult.Status.FOUND,
                    result.getStatus());
            assertTrue(result.getValue().contains("minecraft:stone"));
        } finally {
            File file = new File(root, "registries.json");
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            //noinspection ResultOfMethodCallIgnored
            root.delete();
        }
    }

    @Test public void rejectsCrossVersionServiceBundles() {
        SJHESharedEngineServices services =
                SJHEUnavailableServiceFactory.create("26.4");
        try {
            new SJHESharedEngineServices(
                    "26.3",
                    services.getGameplay(),
                    services.getWorld(),
                    services.getRendering(),
                    services.getNetwork(),
                    services.getResources());
            fail("Expected cross-version service bundle to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("26.3"));
        }
    }

    @Test public void rejectsBlankVersion() {
        try {
            SJHEUnavailableServiceFactory.create(" ");
            fail("Expected blank version to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
    }
}

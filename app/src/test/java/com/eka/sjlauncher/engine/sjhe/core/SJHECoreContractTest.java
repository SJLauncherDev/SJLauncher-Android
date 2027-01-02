package com.eka.sjlauncher.engine.sjhe.core;

import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;
import static org.junit.Assert.*;

public class SJHECoreContractTest {
    @Test public void sessionLifecycleAllowsOnlyDeclaredTransitions() {
        assertTrue(SJHESessionState.CREATED.canTransitionTo(SJHESessionState.PREPARING));
        assertTrue(SJHESessionState.RUNNING.canTransitionTo(SJHESessionState.PAUSED));
        assertTrue(SJHESessionState.PAUSED.canTransitionTo(SJHESessionState.RUNNING));
        assertFalse(SJHESessionState.STOPPED.canTransitionTo(SJHESessionState.RUNNING));
        assertFalse(SJHESessionState.RUNNING.canTransitionTo(SJHESessionState.CREATED));
    }

    @Test public void capabilityAllowlistDoesNotGuessUnknownProfiles() {
        SJHEBackendCapabilities caps = new SJHEBackendCapabilities(true,
                new HashSet<>(Arrays.asList("26.3:vanilla")),
                new HashSet<>(Arrays.asList("vulkan")), null);
        assertTrue(caps.supports("26.3", "vanilla"));
        assertTrue(caps.supports("26.3", null));
        assertFalse(caps.supports("26.4", "vanilla"));
        assertFalse(caps.supports("26.3", "fabric"));
        assertFalse(caps.supportsGraphicsApi("vulkan"));
    }

    @Test public void capabilityNamesAreNormalizedAndImmutable() {
        SJHEBackendCapabilities caps = new SJHEBackendCapabilities(true,
                new HashSet<>(Arrays.asList(" 1.21.11:FABRIC ")),
                new HashSet<>(Arrays.asList(" Vulkan ")), null);
        assertTrue(caps.supports("1.21.11", "fabric"));
        assertTrue(caps.supportsGraphicsApi("VULKAN"));
        try {
            caps.getProfiles().add("26.4:vanilla");
            fail("Capabilities must be immutable");
        } catch (UnsupportedOperationException expected) { }
    }

    @Test public void unavailableBackendNeverReportsProfileSupport() {
        SJHEBackendCapabilities caps = new SJHEBackendCapabilities(false,
                new HashSet<>(Arrays.asList("26.3:vanilla")), null, "native host missing");
        assertFalse(caps.supports("26.3", "vanilla"));
    }

    @Test public void launchRequestNormalizesOptionalLoader() {
        SJHELaunchRequest request = new SJHELaunchRequest(" 26.3 ", " ",
                "/data/user/0/app/files/game", "Player");
        assertEquals("26.3", request.getMinecraftVersion());
        assertNull(request.getLoader());
    }
}

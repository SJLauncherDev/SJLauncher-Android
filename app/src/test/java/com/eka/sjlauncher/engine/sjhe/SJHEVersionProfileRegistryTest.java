package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;
import static org.junit.Assert.*;

public class SJHEVersionProfileRegistryTest {
    @Test public void registersOnlyTheThreeExactHorizonTargets() {
        assertEquals(3, SJHEVersionProfileRegistry.getSupportedTargetVersions().size());
        assertNotNull(SJHEVersionProfileRegistry.find("26.3"));
        assertNotNull(SJHEVersionProfileRegistry.find("26.4"));
        assertNotNull(SJHEVersionProfileRegistry.find("26.4.1"));
        assertNull(SJHEVersionProfileRegistry.find("26.4.2"));
        assertNull(SJHEVersionProfileRegistry.find("1.21.11"));
    }

    @Test public void profilesRemainDisabledUntilAllValidationGatesPass() {
        assertFalse(SJHEVersionProfileRegistry.find("26.3").isNativeLaunchEnabled());
        assertFalse(SJHEVersionProfileRegistry.find("26.4").isNativeLaunchEnabled());
        assertFalse(SJHEVersionProfileRegistry.find("26.4.1").isNativeLaunchEnabled());
    }
}

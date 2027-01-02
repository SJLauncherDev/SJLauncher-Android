package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SJHEBackendPolicyTest {

    @Test
    public void nativeBackendRequiresReadyStatus() {
        assertEquals(
                SJHEBackendPolicy.Backend.NATIVE_HORIZON,
                SJHEBackendPolicy.select(SJHEBackendPolicy.NativeStatus.READY)
        );
        assertEquals(
                SJHEBackendPolicy.Backend.JAVA,
                SJHEBackendPolicy.select(SJHEBackendPolicy.NativeStatus.HOST_UNAVAILABLE)
        );
        assertEquals(
                SJHEBackendPolicy.Backend.JAVA,
                SJHEBackendPolicy.select(SJHEBackendPolicy.NativeStatus.LIBRARY_MISSING)
        );
        assertEquals(
                SJHEBackendPolicy.Backend.JAVA,
                SJHEBackendPolicy.select(null)
        );
    }

    @Test
    public void nativeProfileAllowlistIsConservative() {
        assertTrue(SJHEBackendPolicy.supportsNativeProfile("26.3", "vanilla"));
        assertTrue(SJHEBackendPolicy.supportsNativeProfile("26.3", null));
        assertFalse(SJHEBackendPolicy.supportsNativeProfile("26.4", "vanilla"));
        assertFalse(SJHEBackendPolicy.supportsNativeProfile("1.21.11", "fabric"));
        assertFalse(SJHEBackendPolicy.supportsNativeProfile("26.3", "fabric"));
        assertFalse(SJHEBackendPolicy.supportsNativeProfile(null, "vanilla"));
    }
}

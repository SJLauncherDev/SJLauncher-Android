package com.eka.sjlauncher.engine.sjhe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Android device/emulator tests for the explicit SJHE platform capability probe. */
@RunWith(AndroidJUnit4.class)
public final class SJHEPlatformProbeInstrumentedTest {

    @Test
    public void probeReturnsConsistentPlatformSnapshot() {
        Context context = ApplicationProvider.getApplicationContext();
        SJHEPlatformProbe.Capabilities capabilities = SJHEPlatformProbe.probe(context);

        assertNotNull("Capability snapshot must be returned", capabilities);
        assertEquals("API level must match the running device",
                android.os.Build.VERSION.SDK_INT, capabilities.androidApiLevel);
        assertTrue("Display width must be positive", capabilities.displayWidth > 0);
        assertTrue("Display height must be positive", capabilities.displayHeight > 0);
        assertTrue("Refresh rate must be non-negative",
                capabilities.displayRefreshRate >= 0.0f);
        assertFalse("Refresh rate must not be NaN",
                Float.isNaN(capabilities.displayRefreshRate));
        assertFalse("Refresh rate must be finite",
                Float.isInfinite(capabilities.displayRefreshRate));

        assertEquals("GLES availability must agree with its reported major version",
                capabilities.openGlesMajor > 0, capabilities.openGlesAvailable);
        assertTrue("GLES major version cannot be negative", capabilities.openGlesMajor >= 0);
        assertTrue("GLES minor version cannot be negative", capabilities.openGlesMinor >= 0);

        if (capabilities.vulkanAvailable) {
            assertTrue("Declared Vulkan version must be positive",
                    capabilities.vulkanApiVersion > 0);
        } else {
            assertEquals("Unavailable Vulkan must not expose a usable version",
                    0, capabilities.vulkanApiVersion);
        }
    }

    @Test
    public void probeDoesNotClaimNativeWindowOwnership() {
        SJHEPlatformProbe.Capabilities capabilities = SJHEPlatformProbe.probe(
                ApplicationProvider.<Context>getApplicationContext());

        SJHERuntimeCoordinator.Config config = capabilities.toConfig(
                "26.4.1", 0, false, false, false, 0);

        assertNotNull(config);
        assertEquals("26.4.1", config.gameVersion);
        assertEquals(capabilities.androidApiLevel, config.androidApiLevel);
        assertEquals(capabilities.vulkanAvailable, config.vulkanAvailable);
        assertEquals(capabilities.vulkanApiVersion, config.vulkanApiVersion);
        assertEquals(capabilities.openGlesAvailable, config.openGlesAvailable);
        assertEquals(capabilities.openGlesMajor, config.openGlesMajor);
        assertEquals(capabilities.openGlesMinor, config.openGlesMinor);
        assertEquals(capabilities.eglAvailable, config.eglAvailable);
        assertFalse("Probe must not invent an attached native window",
                config.nativeWindowAvailable);
        assertEquals(0, config.requestedBackend);
        assertFalse(config.compatibilityAvailable);
        assertEquals(capabilities.displayWidth, config.displayWidth);
        assertEquals(capabilities.displayHeight, config.displayHeight);
        assertEquals(capabilities.displayRefreshRate, config.displayRefreshRate, 0.001f);
    }

    @Test
    public void nullContextIsRejected() {
        try {
            SJHEPlatformProbe.probe(null);
            fail("A null Context must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("context"));
        }
    }

    @Test
    public void probeCanBeRepeatedWithoutStartingCoordinator() {
        SJHEPlatformProbe.Capabilities first = SJHEPlatformProbe.probe(
                ApplicationProvider.<Context>getApplicationContext());
        SJHEPlatformProbe.Capabilities second = SJHEPlatformProbe.probe(
                ApplicationProvider.<Context>getApplicationContext());

        assertNotNull(first);
        assertNotNull(second);
        assertEquals(SJHERuntimeCoordinator.STATE_STOPPED,
                SJHERuntimeCoordinator.getState());
    }
}

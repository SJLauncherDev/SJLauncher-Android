package com.eka.sjlauncher.engine.sjhe.host;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Device/emulator coverage for the SJHE JNI registration and host lifecycle.
 * This test deliberately does not start the launcher UI or a Minecraft runtime.
 */
@RunWith(AndroidJUnit4.class)
public final class SJHEHostInstrumentedTest {

    @Test
    public void nativeLibrariesLoadAndHostLifecycleWorks() {
        assertTrue("SJHE core/host libraries must load", SJHEHost.load());

        assertEquals("Unexpected host ABI", 1, SJHEHost.getHostAbiVersion());
        assertEquals("Unexpected core ABI", 1, SJHEHost.getCoreAbiVersion());

        assertEquals("Host initialization failed",
                SJHEHost.STATUS_OK, SJHEHost.initialize());
        assertEquals(SJHEHost.STATE_INITIALIZED, SJHEHost.getState());

        assertEquals("Host shutdown failed",
                SJHEHost.STATUS_OK, SJHEHost.shutdown());
        assertEquals(SJHEHost.STATE_SHUTDOWN, SJHEHost.getState());
    }
}

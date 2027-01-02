package com.eka.sjlauncher.engine.sjhe.host;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.eka.sjlauncher.engine.sjhe.SJHELibraryLoader;
import com.eka.sjlauncher.engine.sjhe.SJHERuntimeCoordinator;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Device/emulator coverage for SJHE loading, JNI registration and host lifecycle. */
@RunWith(AndroidJUnit4.class)
public final class SJHEHostInstrumentedTest {

    @Test
    public void completeNativeDependencyPlanLoads() {
        SJHELibraryLoader.Result result = SJHELibraryLoader.loadAll();
        assertTrue("SJHE load failed at " + result.failedLibrary + ": " + result.error,
                result.isSuccess());
        assertNotNull("Selected ABI must be reported", result.abi);
        assertTrue("All planned libraries must be loaded", result.complete);
        assertEquals(9, result.loadedLibraries.size());
    }


    @Test
    public void coordinatorJniRegistrationAndFailureRollbackWork() {
        SJHERuntimeCoordinator.Config config = new SJHERuntimeCoordinator.Config(
                "unsupported-test-version", 35,
                false, 0, false, 0, 0, false, false,
                0, false, false, 0, 0, 0, 0.0f);
        assertEquals(SJHERuntimeCoordinator.STATUS_RUNTIME_ERROR,
                SJHERuntimeCoordinator.start(config));
        assertEquals(SJHERuntimeCoordinator.STATE_FAILED,
                SJHERuntimeCoordinator.getState());
        assertEquals(SJHERuntimeCoordinator.STATUS_OK,
                SJHERuntimeCoordinator.shutdown());
        assertEquals(SJHERuntimeCoordinator.STATE_STOPPED,
                SJHERuntimeCoordinator.getState());
    }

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

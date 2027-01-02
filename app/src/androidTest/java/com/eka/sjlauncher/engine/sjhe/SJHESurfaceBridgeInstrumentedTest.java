package com.eka.sjlauncher.engine.sjhe;

import static org.junit.Assert.assertEquals;

import android.view.Surface;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.eka.sjlauncher.engine.sjhe.host.SJHEHost;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class SJHESurfaceBridgeInstrumentedTest {
    @Test
    public void nullOrInvalidSurfaceIsRejected() {
        assertEquals(SJHESurfaceBridge.STATUS_INVALID_ARGUMENT,
                SJHESurfaceBridge.attachSurface(null));
        Surface invalid = new Surface();
        try {
            assertEquals(SJHESurfaceBridge.STATUS_INVALID_ARGUMENT,
                    SJHESurfaceBridge.attachSurface(invalid));
        } finally {
            invalid.release();
        }
    }

    @Test
    public void nonPositiveSurfaceDimensionsAreRejected() {
        assertEquals(SJHESurfaceBridge.STATUS_INVALID_ARGUMENT,
                SJHESurfaceBridge.updateSurfaceSize(0, 720));
        assertEquals(SJHESurfaceBridge.STATUS_INVALID_ARGUMENT,
                SJHESurfaceBridge.updateSurfaceSize(1280, 0));
    }

    @Test
    public void detachWithoutAttachmentIsRejected() {
        if (!SJHEHost.load()) {
            throw new AssertionError("SJHE host native library failed to load: "
                    + SJHEHost.getLoadError());
        }
        assertEquals(SJHESurfaceBridge.STATUS_INVALID_STATE,
                SJHESurfaceBridge.detachSurface());
    }
}

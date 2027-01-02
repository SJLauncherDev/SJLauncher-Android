package com.eka.sjlauncher.engine.sjhe.session;

import com.eka.sjlauncher.engine.sjhe.core.SJHEBackend;
import com.eka.sjlauncher.engine.sjhe.core.SJHEBackendCapabilities;
import com.eka.sjlauncher.engine.sjhe.core.SJHELaunchRequest;
import com.eka.sjlauncher.engine.sjhe.core.SJHESessionState;
import org.junit.Test;
import java.util.Collections;
import java.util.HashSet;
import static org.junit.Assert.*;

public class SJHESessionControllerTest {
    private static final SJHELaunchRequest REQUEST =
            new SJHELaunchRequest("1.21.11", "fabric", "/tmp/game", "Player");

    private static final class FakeBackend implements SJHEBackend {
        final String id;
        final SJHEBackendCapabilities capabilities;
        boolean failStart;
        boolean failStop;
        int starts, stops, pauses, resumes;

        FakeBackend(String id, boolean available, String profile) {
            this.id = id;
            this.capabilities = new SJHEBackendCapabilities(available,
                    profile == null ? Collections.<String>emptySet()
                            : new HashSet<>(Collections.singleton(profile)),
                    Collections.<String>emptySet(), null);
        }
        public String getId() { return id; }
        public SJHEBackendCapabilities getCapabilities() { return capabilities; }
        public void start(SJHELaunchRequest request) {
            starts++;
            if (failStart) throw new IllegalStateException("start failed");
        }
        public void pause() { pauses++; }
        public void resume() { resumes++; }
        public void stop() {
            stops++;
            if (failStop) throw new IllegalStateException("stop failed");
        }
    }

    @Test public void unsupportedNativeProfileUsesJavaBackend() {
        FakeBackend java = new FakeBackend("java", true, "1.21.11:fabric");
        FakeBackend nativeBackend = new FakeBackend("native", true, "26.4.1:vanilla");
        SJHESessionController controller = new SJHESessionController(java, nativeBackend);
        controller.start(REQUEST);
        assertEquals("java", controller.getActiveBackendId());
        assertEquals(1, java.starts);
        assertEquals(0, nativeBackend.starts);
    }

    @Test public void lifecycleIsForwardedToSelectedBackend() {
        FakeBackend java = new FakeBackend("java", true, "1.21.11:fabric");
        SJHESessionController controller = new SJHESessionController(java, null);
        controller.start(REQUEST);
        controller.pause();
        controller.resume();
        controller.stop();
        assertEquals(1, java.pauses);
        assertEquals(1, java.resumes);
        assertEquals(1, java.stops);
        assertEquals(SJHESessionState.STOPPED, controller.getState());
    }

    @Test public void failedStartAttemptsBackendCleanupAndKeepsFailureState() {
        FakeBackend java = new FakeBackend("java", true, "1.21.11:fabric");
        java.failStart = true;
        SJHESessionController controller = new SJHESessionController(java, null);
        try {
            controller.start(REQUEST);
            fail("Expected start failure");
        } catch (IllegalStateException expected) {
            assertEquals("start failed", expected.getMessage());
        }
        assertEquals(1, java.stops);
        assertEquals(SJHESessionState.FAILED, controller.getState());
        assertNull(controller.getActiveBackendId());
    }

    @Test public void failedCleanupCanBeRetriedWithStop() {
        FakeBackend java = new FakeBackend("java", true, "1.21.11:fabric");
        java.failStart = true;
        java.failStop = true;
        SJHESessionController controller = new SJHESessionController(java, null);
        try { controller.start(REQUEST); fail("Expected start failure"); }
        catch (IllegalStateException expected) { }
        java.failStop = false;
        controller.stop();
        assertEquals(2, java.stops);
        assertEquals(SJHESessionState.FAILED, controller.getState());
        assertNull(controller.getActiveBackendId());
    }
}

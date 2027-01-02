package com.eka.sjlauncher.engine.sjhe.session;

import com.eka.sjlauncher.engine.sjhe.core.SJHESessionState;
import org.junit.Test;
import static org.junit.Assert.*;

public class SJHESessionStateTest {
    @Test public void terminalStatesCannotRestart() {
        assertFalse(SJHESessionState.STOPPED.canTransitionTo(SJHESessionState.PREPARING));
        assertFalse(SJHESessionState.FAILED.canTransitionTo(SJHESessionState.RUNNING));
    }

    @Test public void stopCanFollowPause() {
        assertTrue(SJHESessionState.PAUSED.canTransitionTo(SJHESessionState.STOPPING));
    }
}

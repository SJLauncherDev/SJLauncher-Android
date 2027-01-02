package com.eka.sjlauncher.engine.sjhe.session;

import com.eka.sjlauncher.engine.sjhe.core.SJHEBackend;
import com.eka.sjlauncher.engine.sjhe.core.SJHEBackendCapabilities;
import com.eka.sjlauncher.engine.sjhe.core.SJHELaunchRequest;
import com.eka.sjlauncher.engine.sjhe.core.SJHESessionState;

/**
 * Serializes one game session and guarantees that only one backend owns it.
 * Callers must invoke methods from one lifecycle executor.
 */
public final class SJHESessionController {
    private final SJHEBackend javaBackend;
    private final SJHEBackend nativeBackend;
    private SJHEBackend activeBackend;
    private SJHESessionState state = SJHESessionState.CREATED;

    public SJHESessionController(SJHEBackend javaBackend, SJHEBackend nativeBackend) {
        if (javaBackend == null) throw new IllegalArgumentException("Java backend is required.");
        this.javaBackend = javaBackend;
        this.nativeBackend = nativeBackend;
    }

    public synchronized SJHESessionState getState() { return state; }

    public synchronized String getActiveBackendId() {
        return activeBackend == null ? null : activeBackend.getId();
    }

    public synchronized void start(SJHELaunchRequest request) {
        if (request == null || state != SJHESessionState.CREATED) {
            throw new IllegalStateException("Session cannot be started in state " + state);
        }
        transition(SJHESessionState.PREPARING);
        SJHEBackend selected = canRun(nativeBackend, request) ? nativeBackend : javaBackend;
        activeBackend = selected;
        try {
            selected.start(request);
            transition(SJHESessionState.RUNNING);
        } catch (RuntimeException failure) {
            // Startup may have allocated native/window resources before throwing.
            // Keep ownership so stop() can retry cleanup; never start another backend here.
            transition(SJHESessionState.FAILED);
            try {
                selected.stop();
                activeBackend = null;
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    public synchronized void pause() {
        requireActive(SJHESessionState.RUNNING);
        try {
            activeBackend.pause();
            transition(SJHESessionState.PAUSED);
        } catch (RuntimeException failure) {
            transition(SJHESessionState.FAILED);
            throw failure;
        }
    }

    public synchronized void resume() {
        requireActive(SJHESessionState.PAUSED);
        try {
            activeBackend.resume();
            transition(SJHESessionState.RUNNING);
        } catch (RuntimeException failure) {
            transition(SJHESessionState.FAILED);
            throw failure;
        }
    }

    public synchronized void stop() {
        if (state == SJHESessionState.STOPPED) return;
        if (state == SJHESessionState.CREATED) {
            transition(SJHESessionState.STOPPED);
            return;
        }

        // FAILED is terminal, but resource cleanup is still allowed and retriable.
        boolean alreadyFailed = state == SJHESessionState.FAILED;
        if (!alreadyFailed && state != SJHESessionState.STOPPING) {
            transition(SJHESessionState.STOPPING);
        }
        if (activeBackend == null) {
            if (!alreadyFailed) transition(SJHESessionState.STOPPED);
            return;
        }

        try {
            activeBackend.stop();
            activeBackend = null;
            if (!alreadyFailed) transition(SJHESessionState.STOPPED);
        } catch (RuntimeException failure) {
            if (!alreadyFailed) transition(SJHESessionState.FAILED);
            throw failure;
        }
    }

    private boolean canRun(SJHEBackend backend, SJHELaunchRequest request) {
        if (backend == null) return false;
        SJHEBackendCapabilities caps = backend.getCapabilities();
        return caps != null && caps.supports(
                request.getMinecraftVersion(), request.getLoader());
    }

    private void requireActive(SJHESessionState expected) {
        if (state != expected || activeBackend == null) {
            throw new IllegalStateException("Session is not " + expected);
        }
    }

    private void transition(SJHESessionState next) {
        if (!state.canTransitionTo(next)) {
            throw new IllegalStateException("Illegal session transition: " + state + " -> " + next);
        }
        state = next;
    }
}

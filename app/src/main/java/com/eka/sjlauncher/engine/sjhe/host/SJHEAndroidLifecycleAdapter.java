package com.eka.sjlauncher.engine.sjhe.host;

/**
 * Translates Android Activity lifecycle callbacks into a small, ordered host
 * lifecycle contract. It deliberately does not call JNI or own a renderer.
 */
public final class SJHEAndroidLifecycleAdapter {
    public enum State { CREATED, STARTED, RESUMED, PAUSED, STOPPED, DESTROYED }

    public interface Listener {
        void onHostStart();
        void onHostResume();
        void onHostPause();
        void onHostStop();
        void onHostDestroy();
    }

    private final Listener listener;
    private State state = State.CREATED;

    public SJHEAndroidLifecycleAdapter(Listener listener) {
        if (listener == null) throw new IllegalArgumentException("Lifecycle listener is required.");
        this.listener = listener;
    }

    public synchronized State getState() { return state; }

    public synchronized void onStart() {
        requireNotDestroyed();
        if (state == State.STARTED || state == State.RESUMED || state == State.PAUSED) return;
        listener.onHostStart();
        state = State.STARTED;
    }

    public synchronized void onResume() {
        requireNotDestroyed();
        if (state == State.RESUMED) return;
        if (state == State.CREATED || state == State.STOPPED) {
            listener.onHostStart();
            state = State.STARTED;
        }
        listener.onHostResume();
        state = State.RESUMED;
    }

    public synchronized void onPause() {
        requireNotDestroyed();
        if (state != State.RESUMED) return;
        listener.onHostPause();
        state = State.PAUSED;
    }

    public synchronized void onStop() {
        requireNotDestroyed();
        if (state == State.RESUMED) {
            listener.onHostPause();
            state = State.PAUSED;
        }
        if (state == State.STARTED || state == State.PAUSED) {
            listener.onHostStop();
            state = State.STOPPED;
        }
    }

    public synchronized void onDestroy() {
        if (state == State.DESTROYED) return;
        if (state == State.RESUMED) {
            listener.onHostPause();
            state = State.PAUSED;
        }
        if (state == State.STARTED || state == State.PAUSED) {
            listener.onHostStop();
            state = State.STOPPED;
        }
        listener.onHostDestroy();
        state = State.DESTROYED;
    }

    private void requireNotDestroyed() {
        if (state == State.DESTROYED) {
            throw new IllegalStateException("SJHE Android host is already destroyed.");
        }
    }
}

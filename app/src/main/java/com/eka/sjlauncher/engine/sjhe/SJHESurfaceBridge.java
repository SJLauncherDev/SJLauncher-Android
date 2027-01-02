package com.eka.sjlauncher.engine.sjhe;

import android.view.Surface;

import com.eka.sjlauncher.engine.sjhe.host.SJHEHost;

/**
 * Explicit bridge for attaching a real Android Surface to an initialized SJHE
 * platform module. This class does not create a Surface or start the engine.
 *
 * The caller that owns the Surface must call detachSurface before the Surface
 * is destroyed. Native code holds its own ANativeWindow reference until detach.
 */
public final class SJHESurfaceBridge {
    public static final int STATUS_OK = 0;
    public static final int STATUS_INVALID_ARGUMENT = 1;
    public static final int STATUS_INVALID_STATE = 2;
    public static final int STATUS_UNSUPPORTED = 3;
    public static final int STATUS_WINDOW_ACQUISITION_FAILED = 4;

    private SJHESurfaceBridge() {}

    /** Attaches a valid Surface after SJHERuntimeCoordinator.start(). */
    public static synchronized int attachSurface(Surface surface) {
        if (surface == null || !surface.isValid()) return STATUS_INVALID_ARGUMENT;
        if (SJHEHost.getState() == SJHEHost.STATE_UNAVAILABLE) {
            return STATUS_INVALID_STATE;
        }
        return nativeAttachSurface(surface);
    }

    /**
     * Detaches the native window reference. Call from the Surface owner's
     * surfaceDestroyed callback before the Java Surface becomes invalid.
     */
    public static synchronized int updateSurfaceSize(int width, int height) {
        if (width <= 0 || height <= 0) return STATUS_INVALID_ARGUMENT;
        return nativeUpdateSurfaceSize(width, height);
    }

    /** Makes the EGL context current on the calling render thread. GLES calls must use this thread. */
    public static synchronized int makeEglCurrent() {
        return nativeMakeEglCurrent();
    }

    /** Unbinds EGL on the same thread that made it current; call before detach. */
    public static synchronized int clearEglCurrent() {
        return nativeClearEglCurrent();
    }

    /** Swaps the EGL window buffers on the thread that made the context current. */
    public static synchronized int swapEglBuffers() {
        return nativeSwapEglBuffers();
    }

    /**
     * Begins a GLES frame, sets the viewport to the EGL surface size, and clears
     * the color buffer. Color components must be in the inclusive range [0, 1].
     */
    public static synchronized int beginEglFrame(float red, float green,
                                                  float blue, float alpha) {
        return nativeBeginEglFrame(red, green, blue, alpha);
    }

    /** Ends the current frame by swapping the EGL window buffers. */
    public static synchronized int endEglFrame() {
        return nativeEndEglFrame();
    }

    public static synchronized int detachSurface() {
        return nativeDetachSurface();
    }

    private static native int nativeMakeEglCurrent();
    private static native int nativeSwapEglBuffers();
    private static native int nativeBeginEglFrame(float red, float green, float blue, float alpha);
    private static native int nativeEndEglFrame();
    private static native int nativeClearEglCurrent();
    private static native int nativeAttachSurface(Surface surface);
    private static native int nativeDetachSurface();
    private static native int nativeUpdateSurfaceSize(int width, int height);
}

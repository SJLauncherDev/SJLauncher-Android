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

    /** Creates and compiles a GLES vertex or fragment shader; writes its ID to outputId[0]. */
    public static synchronized int createGlesShader(int type, String source, int[] outputId) {
        if (source == null || outputId == null || outputId.length < 1) return STATUS_INVALID_ARGUMENT;
        return nativeGlesCreateShader(type, source, outputId);
    }

    /** Links two previously created shader IDs into a GLES program. */
    public static synchronized int createGlesProgram(int vertexShader, int fragmentShader,
                                                       int[] outputId) {
        if (outputId == null || outputId.length < 1) return STATUS_INVALID_ARGUMENT;
        return nativeGlesCreateProgram(vertexShader, fragmentShader, outputId);
    }

    /** Uploads bytes into an array or element buffer. */
    public static synchronized int createGlesBuffer(int target, byte[] data, int usage,
                                                     int[] outputId) {
        if (data == null || data.length == 0 || outputId == null || outputId.length < 1)
            return STATUS_INVALID_ARGUMENT;
        return nativeGlesCreateBuffer(target, data, usage, outputId);
    }

    /** Uploads an RGBA8 pixel array into a 2D texture. */
    public static synchronized int createGlesTextureRgba(int width, int height, byte[] pixels,
                                                          int[] outputId) {
        if (width <= 0 || height <= 0 || pixels == null || outputId == null
                || outputId.length < 1 || (long) width * height * 4L > pixels.length)
            return STATUS_INVALID_ARGUMENT;
        return nativeGlesCreateTexture(width, height, pixels, outputId);
    }

    public static synchronized int deleteGlesResource(int resourceType, int resourceId) {
        return nativeGlesDeleteResource(resourceType, resourceId);
    }

    /** Releases all SJHE-tracked GLES objects; call with the owning context current. */
    public static synchronized int releaseAllGlesResources() {
        return nativeGlesReleaseAll();
    }

    private static native int nativeMakeEglCurrent();
    private static native int nativeSwapEglBuffers();
    private static native int nativeBeginEglFrame(float red, float green, float blue, float alpha);
    private static native int nativeEndEglFrame();
    private static native int nativeClearEglCurrent();
    private static native int nativeAttachSurface(Surface surface);
    private static native int nativeDetachSurface();
    private static native int nativeUpdateSurfaceSize(int width, int height);
    private static native int nativeGlesCreateShader(int type, String source, int[] outputId);
    private static native int nativeGlesCreateProgram(int vertexShader, int fragmentShader, int[] outputId);
    private static native int nativeGlesCreateBuffer(int target, byte[] data, int usage, int[] outputId);
    private static native int nativeGlesCreateTexture(int width, int height, byte[] pixels, int[] outputId);
    private static native int nativeGlesDeleteResource(int resourceType, int resourceId);
    private static native int nativeGlesReleaseAll();
}

package com.eka.sjlauncher.engine.sjhe;

import android.view.Surface;
import android.view.SurfaceHolder;

/**
 * Optional SurfaceHolder lifecycle adapter for a future SJHE-owned rendering
 * view. The existing launcher and legacy NativeActivity are not wired to it.
 *
 * Start the coordinator before registering this callback where possible.
 * surfaceChanged retries attachment so a Surface created before coordinator
 * startup can be attached when its first size callback arrives.
 */
public final class SJHESurfaceHolderCallback implements SurfaceHolder.Callback {
    private final SurfaceHolder holder;
    private boolean attached;

    public SJHESurfaceHolderCallback(SurfaceHolder holder) {
        if (holder == null) throw new IllegalArgumentException("holder must not be null");
        this.holder = holder;
    }

    @Override
    public synchronized void surfaceCreated(SurfaceHolder surfaceHolder) {
        attachCurrentSurface();
    }

    @Override
    public synchronized void surfaceChanged(
            SurfaceHolder surfaceHolder, int format, int width, int height) {
        if (width <= 0 || height <= 0) return;
        if (!attached) {
            attachCurrentSurface();
        }
        if (attached) {
            SJHESurfaceBridge.updateSurfaceSize(width, height);
        }
    }

    @Override
    public synchronized void surfaceDestroyed(SurfaceHolder surfaceHolder) {
        if (attached) {
            SJHESurfaceBridge.detachSurface();
            attached = false;
        }
    }

    /** Retries attachment after the coordinator has entered RUNNING state. */
    public synchronized int attachCurrentSurface() {
        Surface surface = holder.getSurface();
        if (surface == null || !surface.isValid()) {
            return SJHESurfaceBridge.STATUS_INVALID_ARGUMENT;
        }
        if (attached) return SJHESurfaceBridge.STATUS_OK;
        int status = SJHESurfaceBridge.attachSurface(surface);
        attached = status == SJHESurfaceBridge.STATUS_OK;
        return status;
    }

    public synchronized boolean isAttached() {
        return attached;
    }
}

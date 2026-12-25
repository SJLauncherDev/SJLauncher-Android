package com.eka.sjlauncher.awt;

import android.content.Context;
import android.util.AttributeSet;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import androidx.annotation.NonNull;

public final class AwtSurfaceView extends SurfaceView implements SurfaceHolder.Callback {
    public static final int CANVAS_WIDTH = 1024;
    public static final int CANVAS_HEIGHT = 768;

    private volatile boolean renderingReady;

    public AwtSurfaceView(Context context) { this(context, null); }
    public AwtSurfaceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        getHolder().addCallback(this);
    }

    @Override public void surfaceCreated(@NonNull SurfaceHolder holder) {
        renderingReady = false;
        AwtBridge.nativeBeginRendering(holder.getSurface(), Math.max(1, getWidth()), Math.max(1, getHeight()));
        renderingReady = true;
        AwtBridge.markUiReady(getContext());
    }

    public boolean isRenderingReady() {
        return renderingReady;
    }

    @Override public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
        if (width > 0 && height > 0) AwtBridge.nativeResize(width, height);
    }

    @Override public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        renderingReady = false;
        AwtBridge.nativeEndRendering();
    }
}
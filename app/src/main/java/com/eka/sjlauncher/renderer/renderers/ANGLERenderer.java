package com.eka.sjlauncher.renderer.renderers;

import com.eka.sjlauncher.SJLaunchEngine;
import com.eka.sjlauncher.renderer.RendererConfig;

/** Experimental ARM64 ANGLE backend (Vulkan platform). */
public final class ANGLERenderer extends RendererBackend {
    private static final RendererConfig CONFIG =
            new RendererConfig(SJLaunchEngine.Renderer.ANGLE, "ANGLE", 3, true, false);

    @Override
    public RendererConfig config() {
        return CONFIG;
    }
}

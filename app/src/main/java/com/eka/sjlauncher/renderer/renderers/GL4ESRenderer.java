package com.eka.sjlauncher.renderer.renderers;
import com.eka.sjlauncher.SJLaunchEngine;
import com.eka.sjlauncher.renderer.RendererConfig;
public final class GL4ESRenderer extends RendererBackend {
    private static final RendererConfig CONFIG = new RendererConfig(SJLaunchEngine.Renderer.GL4ES, "GL4ES", 2, false, false);
    @Override public RendererConfig config() { return CONFIG; }
}

package com.eka.sjlauncher.renderer.renderers;
import com.eka.sjlauncher.SJLaunchEngine;
import com.eka.sjlauncher.renderer.RendererConfig;
public final class PanfrostRenderer extends RendererBackend {
    private static final RendererConfig CONFIG = new RendererConfig(SJLaunchEngine.Renderer.PANFROST, "Panfrost (Mali GPU)", 0, false, true);
    @Override public RendererConfig config() { return CONFIG; }
}

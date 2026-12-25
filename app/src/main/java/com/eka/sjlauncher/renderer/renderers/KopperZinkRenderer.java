package com.eka.sjlauncher.renderer.renderers;
import com.eka.sjlauncher.SJLaunchEngine;
import com.eka.sjlauncher.renderer.RendererConfig;
public final class KopperZinkRenderer extends RendererBackend {
    private static final RendererConfig CONFIG = new RendererConfig(SJLaunchEngine.Renderer.KOPPER_ZINK, "Kopper Zink", 3, true, false);
    @Override public RendererConfig config() { return CONFIG; }
}

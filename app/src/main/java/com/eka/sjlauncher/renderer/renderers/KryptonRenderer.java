package com.eka.sjlauncher.renderer.renderers;
import com.eka.sjlauncher.SJLaunchEngine;
import com.eka.sjlauncher.renderer.RendererConfig;
public final class KryptonRenderer extends RendererBackend {
    private static final RendererConfig CONFIG = new RendererConfig(SJLaunchEngine.Renderer.KRYPTON, "Krypton Wrapper", 3, false, false);
    @Override public RendererConfig config() { return CONFIG; }
}

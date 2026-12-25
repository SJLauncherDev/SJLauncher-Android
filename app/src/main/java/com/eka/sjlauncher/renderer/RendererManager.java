package com.eka.sjlauncher.renderer;

import com.eka.sjlauncher.SJLaunchEngine;
import com.eka.sjlauncher.renderer.renderers.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class RendererManager {
    private static final List<RendererBackend> BACKENDS;
    static {
        List<RendererBackend> items = new ArrayList<>();
        items.add(new KryptonRenderer());
        items.add(new GL4ESRenderer());
        items.add(new MobileGluesRenderer());
        items.add(new KopperZinkRenderer());
        items.add(new ANGLERenderer());
        items.add(new VirGLRenderer());
        items.add(new FreedrenoRenderer());
        items.add(new PanfrostRenderer());
        BACKENDS = Collections.unmodifiableList(items);
    }
    private RendererManager() {}

    public static List<RendererBackend> getRenderers() { return BACKENDS; }

    public static RendererConfig find(String id) {
        if (id == null) return null;
        String normalized = SJLaunchEngine.Renderer.normalize(id);
        for (RendererBackend backend : BACKENDS) {
            if (backend.config().id.equals(normalized)) return backend.config();
        }
        if ("software".equals(normalized)) return new RendererConfig("software", "Legacy Software", 2, false, false);
        return null;
    }

    public static String normalize(String id) {
        return id == null ? SJLaunchEngine.Renderer.GL4ES
                : SJLaunchEngine.Renderer.normalize(id.trim().toLowerCase(Locale.ROOT));
    }
}

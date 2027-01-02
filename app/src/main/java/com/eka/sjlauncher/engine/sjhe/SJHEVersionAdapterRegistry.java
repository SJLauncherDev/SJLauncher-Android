package com.eka.sjlauncher.engine.sjhe;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Exact-version adapter registry. No fuzzy or cross-version fallback is used. */
public final class SJHEVersionAdapterRegistry {
    private static final Map<String, SJHEVersionAdapter> ADAPTERS;

    static {
        Map<String, SJHEVersionAdapter> adapters = new LinkedHashMap<>();
        register(adapters, new SJHE_26_3_Adapter());
        register(adapters, new SJHE_26_4_Adapter());
        register(adapters, new SJHE_26_4_1_Adapter());
        ADAPTERS = Collections.unmodifiableMap(adapters);
    }

    private SJHEVersionAdapterRegistry() { }

    private static void register(Map<String, SJHEVersionAdapter> adapters,
                                 SJHEVersionAdapter adapter) {
        adapters.put(adapter.getGameVersion(), adapter);
    }

    public static SJHEAdapterResolution resolve(String version) {
        if (version == null || version.trim().isEmpty()) {
            return new SJHEAdapterResolution(
                    SJHEAdapterResolution.Status.INVALID_VERSION, null, null);
        }

        String exactVersion = version.trim();
        SJHEVersionAdapter adapter = ADAPTERS.get(exactVersion);
        if (adapter == null) {
            return new SJHEAdapterResolution(
                    SJHEAdapterResolution.Status.UNSUPPORTED_VERSION,
                    exactVersion, null);
        }

        return new SJHEAdapterResolution(
                SJHEAdapterResolution.Status.ADAPTER_SELECTED,
                exactVersion, adapter);
    }

    public static Map<String, SJHEVersionAdapter> getAdapters() {
        return ADAPTERS;
    }
}

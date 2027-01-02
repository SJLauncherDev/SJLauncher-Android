package com.eka.sjlauncher.engine.sjhe.core;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Explicit capability declaration; unknown profiles are never assumed supported. */
public final class SJHEBackendCapabilities {
    private final boolean available;
    private final Set<String> profiles;
    private final Set<String> graphicsApis;
    private final String unavailableReason;

    public SJHEBackendCapabilities(boolean available, Set<String> profiles,
                                   Set<String> graphicsApis, String unavailableReason) {
        this.available = available;
        this.profiles = immutableCopy(profiles);
        this.graphicsApis = immutableCopy(graphicsApis);
        this.unavailableReason = clean(unavailableReason);
    }

    public boolean isAvailable() { return available; }
    public Set<String> getProfiles() { return profiles; }
    public Set<String> getGraphicsApis() { return graphicsApis; }
    public String getUnavailableReason() { return unavailableReason; }

    public boolean supports(String minecraftVersion, String loader) {
        if (!available || minecraftVersion == null) return false;
        String profile = minecraftVersion.trim() + ":" +
                (loader == null || loader.trim().isEmpty()
                        ? "vanilla" : loader.trim().toLowerCase(java.util.Locale.ROOT));
        return profiles.contains(profile);
    }

    private static Set<String> immutableCopy(Set<String> source) {
        return source == null ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new HashSet<>(source));
    }

    private static String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}

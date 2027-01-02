package com.eka.sjlauncher.engine.sjhe.core;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Immutable, explicit capability declaration; unknown profiles are never assumed supported. */
public final class SJHEBackendCapabilities {
    private final boolean available;
    private final Set<String> profiles;
    private final Set<String> graphicsApis;
    private final String unavailableReason;

    public SJHEBackendCapabilities(boolean available, Set<String> profiles,
                                   Set<String> graphicsApis, String unavailableReason) {
        this.available = available;
        this.profiles = normalizeProfiles(profiles);
        this.graphicsApis = normalizeNames(graphicsApis);
        this.unavailableReason = clean(unavailableReason);
    }

    public boolean isAvailable() { return available; }
    public Set<String> getProfiles() { return profiles; }
    public Set<String> getGraphicsApis() { return graphicsApis; }
    public String getUnavailableReason() { return unavailableReason; }

    public boolean supports(String minecraftVersion, String loader) {
        if (!available || minecraftVersion == null || minecraftVersion.trim().isEmpty()) {
            return false;
        }
        String normalizedLoader = loader == null || loader.trim().isEmpty()
                ? "vanilla" : loader.trim().toLowerCase(Locale.ROOT);
        return profiles.contains(minecraftVersion.trim() + ":" + normalizedLoader);
    }

    public boolean supportsGraphicsApi(String graphicsApi) {
        return available && graphicsApi != null
                && graphicsApis.contains(graphicsApi.trim().toLowerCase(Locale.ROOT));
    }

    private static Set<String> normalizeProfiles(Set<String> source) {
        Set<String> result = new HashSet<>();
        if (source != null) {
            for (String profile : source) {
                if (profile == null) continue;
                String value = profile.trim();
                int separator = value.indexOf(':');
                if (separator <= 0 || separator == value.length() - 1) continue;
                String version = value.substring(0, separator).trim();
                String loader = value.substring(separator + 1).trim().toLowerCase(Locale.ROOT);
                if (!version.isEmpty() && !loader.isEmpty()) {
                    result.add(version + ":" + loader);
                }
            }
        }
        return Collections.unmodifiableSet(result);
    }

    private static Set<String> normalizeNames(Set<String> source) {
        Set<String> result = new HashSet<>();
        if (source != null) {
            for (String name : source) {
                if (name != null && !name.trim().isEmpty()) {
                    result.add(name.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return Collections.unmodifiableSet(result);
    }

    private static String clean(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}

package com.eka.sjlauncher.engine.sjhe;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Exact-version registry for Horizon distributions supported by SJHE.
 *
 * A profile describes a target; it does not imply that the native runtime is
 * ready. Launch remains disabled until every validation gate is explicitly
 * completed for that exact version.
 */
public final class SJHEVersionProfileRegistry {

    public static final class Profile {
        private final String version;
        private final String id;
        private final boolean runtimeValidated;
        private final boolean jniValidated;
        private final boolean rendererValidated;
        private final boolean launchValidated;

        private Profile(String version, String id) {
            this.version = version;
            this.id = id;
            this.runtimeValidated = false;
            this.jniValidated = false;
            this.rendererValidated = false;
            this.launchValidated = false;
        }

        public String getVersion() { return version; }
        public String getId() { return id; }

        public boolean isNativeLaunchEnabled() {
            return runtimeValidated && jniValidated
                    && rendererValidated && launchValidated;
        }
    }

    private static final Map<String, Profile> PROFILES;
    private static final List<String> VERSIONS = Collections.unmodifiableList(
            Arrays.asList("26.3", "26.4", "26.4.1"));

    static {
        Map<String, Profile> profiles = new LinkedHashMap<>();
        profiles.put("26.3", new Profile("26.3", "horizon-26.3"));
        profiles.put("26.4", new Profile("26.4", "horizon-26.4"));
        profiles.put("26.4.1", new Profile("26.4.1", "horizon-26.4.1"));
        PROFILES = Collections.unmodifiableMap(profiles);
    }

    private SJHEVersionProfileRegistry() { }

    public static Profile find(String version) {
        return version == null ? null : PROFILES.get(version.trim());
    }

    public static List<String> getSupportedTargetVersions() {
        return VERSIONS;
    }
}

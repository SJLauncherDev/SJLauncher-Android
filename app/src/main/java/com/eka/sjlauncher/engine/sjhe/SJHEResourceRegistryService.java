package com.eka.sjlauncher.engine.sjhe;

/** Version-scoped resource and registry lookup contract. */
public interface SJHEResourceRegistryService {
    String getGameVersion();
    LookupResult lookup(String registryId, String entryId);
    LookupResult lookupAttribute(String attributeId);

    final class LookupResult {
        public enum Status {
            FOUND,
            NOT_FOUND,
            INVALID_ID,
            NOT_IMPLEMENTED,
            RESOURCE_UNAVAILABLE,
            INVALID_DATA
        }

        private final Status status;
        private final String value;

        public LookupResult(Status status, String value) {
            if (status == null) throw new IllegalArgumentException("status is required");
            this.status = status;
            this.value = value;
        }

        public Status getStatus() { return status; }
        public String getValue() { return value; }
    }
}

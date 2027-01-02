package com.eka.sjlauncher.engine.sjhe;

import java.util.List;

/** Shared renderer discovery and lifecycle contract. No renderer is loaded here. */
public interface SJHERenderingBackendService {
    List<BackendDescriptor> getAvailableBackends();
    OperationResult selectBackend(String backendId);
    OperationResult initialize();
    OperationResult shutdown();

    enum OperationResult {
        SUCCESS,
        NOT_IMPLEMENTED,
        BACKEND_NOT_FOUND,
        DEVICE_UNSUPPORTED,
        INITIALIZATION_FAILED,
        INVALID_STATE
    }

    final class BackendDescriptor {
        private final String id;
        private final String displayName;
        private final boolean available;
        private final String status;

        public BackendDescriptor(String id, String displayName,
                                 boolean available, String status) {
            if (id == null || id.trim().isEmpty()) {
                throw new IllegalArgumentException("backend id is required");
            }
            this.id = id;
            this.displayName = displayName == null ? id : displayName;
            this.available = available;
            this.status = status == null ? "" : status;
        }

        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
        public boolean isAvailable() { return available; }
        public String getStatus() { return status; }
    }
}

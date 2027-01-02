package com.eka.sjlauncher.engine.sjhe;

/** Shared protocol compatibility boundary; it does not open network sockets. */
public interface SJHENetworkCompatibilityService {
    String getGameVersion();
    CompatibilityResult checkProtocol(int protocolVersion);

    final class CompatibilityResult {
        public enum Status {
            COMPATIBLE,
            INCOMPATIBLE,
            UNKNOWN,
            NOT_IMPLEMENTED
        }

        private final Status status;
        private final int protocolVersion;
        private final String detail;

        public CompatibilityResult(Status status, int protocolVersion, String detail) {
            if (status == null) throw new IllegalArgumentException("status is required");
            this.status = status;
            this.protocolVersion = protocolVersion;
            this.detail = detail == null ? "" : detail;
        }

        public Status getStatus() { return status; }
        public int getProtocolVersion() { return protocolVersion; }
        public String getDetail() { return detail; }
    }
}

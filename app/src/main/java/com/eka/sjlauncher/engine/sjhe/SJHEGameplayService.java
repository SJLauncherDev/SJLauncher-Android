package com.eka.sjlauncher.engine.sjhe;

/**
 * Version-independent gameplay operations exposed by a validated game adapter.
 * This is an API contract only; it does not implement Minecraft gameplay.
 */
public interface SJHEGameplayService {
    String getGameVersion();
    CapabilityState getCapabilityState();

    enum CapabilityState {
        API_DEFINED,
        IMPLEMENTATION_IN_DEVELOPMENT,
        IMPLEMENTED_PENDING_VALIDATION,
        VALIDATED
    }
}

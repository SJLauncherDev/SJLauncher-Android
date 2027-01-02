package com.eka.sjlauncher.engine.sjhe;

/**
 * Version-specific compatibility boundary used by the SJHE unified core.
 *
 * Implementations describe an exact game-version target. A registered adapter
 * is not proof that runtime execution or gameplay compatibility is implemented.
 */
public interface SJHEVersionAdapter {
    String getGameVersion();
    String getAdapterId();

    /**
     * Reports implementation maturity without attempting to start native code.
     */
    ImplementationState getImplementationState();

    enum ImplementationState {
        ARCHITECTURE_ONLY,
        COMPATIBILITY_IN_DEVELOPMENT,
        IMPLEMENTED_PENDING_VALIDATION,
        VALIDATED
    }
}

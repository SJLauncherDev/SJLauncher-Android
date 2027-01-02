package com.eka.sjlauncher.engine.sjhe.core;

/**
 * Backend boundary. Implementations own their process/rendering resources;
 * the orchestrator must never start two backends for one session.
 */
public interface SJHEBackend {
    String getId();
    SJHEBackendCapabilities getCapabilities();
    void start(SJHELaunchRequest request);
    void pause();
    void resume();
    void stop();
}

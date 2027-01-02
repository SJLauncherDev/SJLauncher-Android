package com.eka.sjlauncher.engine.sjhe;

/**
 * Optional service-provider boundary implemented by a version adapter once
 * its shared services exist. Architecture-only adapters need not implement it.
 */
public interface SJHEEngineServiceProvider {
    SJHESharedEngineServices getSharedEngineServices();
}

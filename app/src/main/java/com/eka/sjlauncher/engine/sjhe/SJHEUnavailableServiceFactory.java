package com.eka.sjlauncher.engine.sjhe;

import java.util.Collections;
import java.util.List;

/**
 * Creates an explicitly unavailable service bundle for an exact version.
 *
 * This is integration scaffolding, not a gameplay, world, renderer, protocol,
 * or registry implementation. Every operation fails closed until a real
 * subsystem is implemented and validated.
 */
public final class SJHEUnavailableServiceFactory {
    private SJHEUnavailableServiceFactory() { }

    public static SJHESharedEngineServices create(String version) {
        if (version == null || version.trim().isEmpty()) {
            throw new IllegalArgumentException("version is required");
        }
        final String exactVersion = version.trim();

        SJHEGameplayService gameplay = new SJHEGameplayService() {
            @Override public String getGameVersion() { return exactVersion; }
            @Override public CapabilityState getCapabilityState() {
                return CapabilityState.API_DEFINED;
            }
        };

        SJHEWorldService world = new SJHEWorldService() {
            @Override public String getGameVersion() { return exactVersion; }
            @Override public OperationResult inspectWorld(String id) {
                return validId(id) ? OperationResult.NOT_IMPLEMENTED
                        : OperationResult.WORLD_NOT_FOUND;
            }
            @Override public OperationResult openWorld(String id) {
                return validId(id) ? OperationResult.NOT_IMPLEMENTED
                        : OperationResult.WORLD_NOT_FOUND;
            }
            @Override public OperationResult saveWorld() {
                return OperationResult.NOT_IMPLEMENTED;
            }
            @Override public OperationResult closeWorld() {
                return OperationResult.NOT_IMPLEMENTED;
            }
        };

        SJHERenderingBackendService rendering = new SJHERenderingBackendService() {
            @Override public List<BackendDescriptor> getAvailableBackends() {
                return Collections.emptyList();
            }
            @Override public OperationResult selectBackend(String id) {
                return OperationResult.BACKEND_NOT_FOUND;
            }
            @Override public OperationResult initialize() {
                return OperationResult.NOT_IMPLEMENTED;
            }
            @Override public OperationResult shutdown() {
                return OperationResult.NOT_IMPLEMENTED;
            }
        };

        SJHENetworkCompatibilityService network =
                new SJHENetworkCompatibilityService() {
            @Override public String getGameVersion() { return exactVersion; }
            @Override public CompatibilityResult checkProtocol(int protocol) {
                return new CompatibilityResult(
                        CompatibilityResult.Status.NOT_IMPLEMENTED, protocol,
                        "Protocol compatibility has not been implemented.");
            }
        };

        SJHEResourceRegistryService resources = new SJHEResourceRegistryService() {
            @Override public String getGameVersion() { return exactVersion; }
            @Override public LookupResult lookup(String registry, String entry) {
                if (!validId(registry) || !validId(entry)) {
                    return new LookupResult(LookupResult.Status.INVALID_ID, null);
                }
                return new LookupResult(LookupResult.Status.NOT_IMPLEMENTED, null);
            }
        };

        return new SJHESharedEngineServices(
                exactVersion, gameplay, world, rendering, network, resources);
    }

    private static boolean validId(String value) {
        return value != null && !value.trim().isEmpty();
    }
}

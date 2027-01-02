package com.eka.sjlauncher.engine.sjhe;

import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 * Creates an explicitly unavailable service bundle for an exact version.
 *
 * Gameplay, world, rendering, and network remain fail-closed contracts.
 * Registry and attribute lookups use the supplied installed resource directory;
 * without that directory they report RESOURCE_UNAVAILABLE.
 */
public final class SJHEUnavailableServiceFactory {
    private SJHEUnavailableServiceFactory() { }

    public static SJHESharedEngineServices create(String version) {
        return create(version, null);
    }

    public static SJHESharedEngineServices create(String version, File resourceRoot) {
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

        SJHEResourceRegistryService resources =
                new SJHEJsonResourceRegistryService(exactVersion, resourceRoot);

        return new SJHESharedEngineServices(
                exactVersion, gameplay, world, rendering, network, resources);
    }

    private static boolean validId(String value) {
        return value != null && !value.trim().isEmpty();
    }
}

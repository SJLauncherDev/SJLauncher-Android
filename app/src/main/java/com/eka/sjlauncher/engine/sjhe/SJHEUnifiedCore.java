package com.eka.sjlauncher.engine.sjhe;

import java.io.File;

/**
 * Entry point for resolving an exact Minecraft version and Android ABI.
 *
 * The unified core currently performs routing and preflight resolution only.
 * It does not load native libraries, start Minecraft, or approve launch.
 */
public final class SJHEUnifiedCore {
    public enum Status {
        READY_FOR_ADAPTER_PREFLIGHT,
        UNSUPPORTED_VERSION,
        INVALID_VERSION,
        UNSUPPORTED_DEVICE_ABI,
        RUNTIME_NOT_READY,
        INVALID_RUNTIME_PROFILE
    }

    public static final class Resolution {
        private final Status status;
        private final SJHEVersionAdapter adapter;
        private final String version;
        private final String abi;
        private final SJHERuntimeCompatibilityResolver.Resolution runtime;

        private Resolution(Status status, SJHEVersionAdapter adapter,
                           String version, String abi,
                           SJHERuntimeCompatibilityResolver.Resolution runtime) {
            this.status = status;
            this.adapter = adapter;
            this.version = version;
            this.abi = abi;
            this.runtime = runtime;
        }

        public Status getStatus() { return status; }
        public SJHEVersionAdapter getAdapter() { return adapter; }
        public String getVersion() { return version; }
        public String getAbi() { return abi; }
        public SJHERuntimeCompatibilityResolver.Resolution getRuntimeResolution() {
            return runtime;
        }

        /**
         * Returns the adapter's version-scoped service bundle when its provider
         * is wired. These services are currently fail-closed placeholders.
         */
        public SJHESharedEngineServices getSharedEngineServices() {
            if (!(adapter instanceof SJHEEngineServiceProvider)) return null;
            return ((SJHEEngineServiceProvider) adapter).getSharedEngineServices();
        }

        /**
         * Builds a service bundle bound to the caller's installed resource
         * directory. Other subsystems remain fail-closed until implemented.
         */
        public SJHESharedEngineServices getSharedEngineServices(File resourceRoot) {
            if (adapter == null) return null;
            return SJHEUnavailableServiceFactory.create(version, resourceRoot);
        }

        /** This foundation deliberately cannot authorize native launch. */
        public boolean isNativeLaunchAllowed() { return false; }
    }

    private SJHEUnifiedCore() { }

    public static Resolution resolve(File runtimeRoot, String version,
                                     String[] deviceAbis) {
        SJHEAdapterResolution adapterResolution =
                SJHEVersionAdapterRegistry.resolve(version);

        if (adapterResolution.getStatus()
                == SJHEAdapterResolution.Status.INVALID_VERSION) {
            return result(Status.INVALID_VERSION, null, null, null, null);
        }
        if (adapterResolution.getStatus()
                == SJHEAdapterResolution.Status.UNSUPPORTED_VERSION) {
            return result(Status.UNSUPPORTED_VERSION, null,
                    adapterResolution.getRequestedVersion(), null, null);
        }

        String selectedAbi = SJHEAbiSelector.selectFirstSupported(deviceAbis);
        if (selectedAbi == null) {
            return result(Status.UNSUPPORTED_DEVICE_ABI,
                    adapterResolution.getAdapter(), adapterResolution.getRequestedVersion(),
                    null, null);
        }

        SJHERuntimeCompatibilityResolver.Resolution runtime =
                SJHERuntimeCompatibilityResolver.resolve(
                        runtimeRoot, adapterResolution.getRequestedVersion(), selectedAbi);

        Status status;
        switch (runtime.getStatus()) {
            case READY_FOR_VALIDATION:
                status = Status.READY_FOR_ADAPTER_PREFLIGHT;
                break;
            case UNSUPPORTED_VERSION:
                status = Status.UNSUPPORTED_VERSION;
                break;
            case UNSUPPORTED_ABI:
                status = Status.UNSUPPORTED_DEVICE_ABI;
                break;
            case INVALID_PROFILE_MANIFEST:
            case INVALID_RUNTIME_ROOT:
                status = Status.INVALID_RUNTIME_PROFILE;
                break;
            default:
                status = Status.RUNTIME_NOT_READY;
                break;
        }

        return result(status, adapterResolution.getAdapter(),
                adapterResolution.getRequestedVersion(), selectedAbi, runtime);
    }

    private static Resolution result(Status status, SJHEVersionAdapter adapter,
                                     String version, String abi,
                                     SJHERuntimeCompatibilityResolver.Resolution runtime) {
        return new Resolution(status, adapter, version, abi, runtime);
    }
}

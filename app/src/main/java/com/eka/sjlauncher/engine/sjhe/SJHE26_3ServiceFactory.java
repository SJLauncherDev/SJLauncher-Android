package com.eka.sjlauncher.engine.sjhe;

/**
 * Minecraft 26.3 compatibility services.
 *
 * The exact 26.3 wire protocol is recognized. This is not a complete protocol
 * implementation: packet decoding, registry translation and session handling
 * are still pending. Other protocol numbers are UNKNOWN, not rejected, because
 * older-version translation may be added in a later module.
 */
public final class SJHE26_3ServiceFactory {
    public static final int MINECRAFT_26_3_PROTOCOL = 777;

    private SJHE26_3ServiceFactory() { }

    public static SJHESharedEngineServices create() {
        SJHESharedEngineServices unavailable =
                SJHEUnavailableServiceFactory.create("26.3");

        SJHENetworkCompatibilityService network =
                new SJHENetworkCompatibilityService() {
            @Override
            public String getGameVersion() {
                return "26.3";
            }

            @Override
            public CompatibilityResult checkProtocol(int protocolVersion) {
                if (protocolVersion == MINECRAFT_26_3_PROTOCOL) {
                    return new CompatibilityResult(
                            CompatibilityResult.Status.COMPATIBLE,
                            protocolVersion,
                            "Exact Minecraft 26.3 protocol identified; packet/session "
                                    + "runtime validation is still pending.");
                }
                return new CompatibilityResult(
                        CompatibilityResult.Status.UNKNOWN,
                        protocolVersion,
                        "No verified protocol translation is registered for this "
                                + "protocol in the SJHE 26.3 adapter.");
            }
        };

        return new SJHESharedEngineServices(
                "26.3",
                unavailable.getGameplay(),
                unavailable.getWorld(),
                unavailable.getRendering(),
                network,
                unavailable.getResources());
    }
}

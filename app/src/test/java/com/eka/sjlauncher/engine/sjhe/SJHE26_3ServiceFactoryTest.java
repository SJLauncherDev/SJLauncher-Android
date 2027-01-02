package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SJHE26_3ServiceFactoryTest {
    @Test
    public void identifiesExactMinecraft263Protocol() {
        SJHE_26_3_Adapter adapter = new SJHE_26_3_Adapter();

        assertEquals("26.3", adapter.getGameVersion());
        assertEquals(SJHEVersionAdapter.ImplementationState.COMPATIBILITY_IN_DEVELOPMENT,
                adapter.getImplementationState());
        assertEquals(SJHENetworkCompatibilityService.CompatibilityResult.Status.COMPATIBLE,
                adapter.getSharedEngineServices().getNetwork()
                        .checkProtocol(777).getStatus());
    }

    @Test
    public void leavesUnverifiedProtocolsUnknown() {
        SJHE_26_3_Adapter adapter = new SJHE_26_3_Adapter();

        assertEquals(SJHENetworkCompatibilityService.CompatibilityResult.Status.UNKNOWN,
                adapter.getSharedEngineServices().getNetwork()
                        .checkProtocol(776).getStatus());
        assertEquals(SJHENetworkCompatibilityService.CompatibilityResult.Status.UNKNOWN,
                adapter.getSharedEngineServices().getNetwork()
                        .checkProtocol(-1).getStatus());
    }
}

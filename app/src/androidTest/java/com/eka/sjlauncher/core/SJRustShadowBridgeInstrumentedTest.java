package com.eka.sjlauncher.core;

import static org.junit.Assert.assertTrue;

import com.eka.sjlauncher.NativeLaunchBridge;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;

import androidx.test.ext.junit.runners.AndroidJUnit4;

/**
 * Device-side smoke test for the optional Rust C ABI/JNI bridge.
 *
 * The fixture deliberately uses missing paths: the expected result is a
 * positive diagnostic mask, not a launch attempt or a successful validation.
 */
@RunWith(AndroidJUnit4.class)
public final class SJRustShadowBridgeInstrumentedTest {

    @Test
    public void packagedRustLibraryIsCallableThroughJni() {
        assertTrue("SJ native launch library must load",
                NativeLaunchBridge.isAvailable());

        SJLaunchContractSnapshot snapshot = new SJLaunchContractSnapshot(
                "instrumented-shadow-test",
                "/data/local/tmp/sj-shadow/missing-runtime",
                "/data/local/tmp/sj-shadow/missing-runtime/bin/java",
                "/data/local/tmp/sj-shadow/missing-runtime/lib/server/libjvm.so",
                "/data/local/tmp/sj-shadow/missing-game",
                "/data/local/tmp/sj-shadow/missing-natives",
                "1.20.1",
                "opengles2",
                Collections.singletonList(
                        "/data/local/tmp/sj-shadow/missing-classpath.jar"));

        long result = NativeLaunchBridge.validateContractShadow(snapshot);

        assertTrue("Rust shadow library must be packaged and loaded",
                result != NativeLaunchBridge.SHADOW_UNAVAILABLE);
        assertTrue("JNI must return a non-negative Rust diagnostic bitmask",
                result >= 0L);
        assertTrue("Missing fixture paths must produce validation diagnostics",
                result != 0L);
    }
}

package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;
import java.io.File;
import static org.junit.Assert.*;

public class SJHERuntimeCompatibilityResolverTest {

    @Test public void rejectsUnknownVersionAndAbi() {
        File root = new File("build/test-runtime-root");
        assertEquals(SJHERuntimeCompatibilityResolver.Status.UNSUPPORTED_VERSION,
                SJHERuntimeCompatibilityResolver.resolve(root, "26.5", "arm64-v8a").getStatus());
        assertEquals(SJHERuntimeCompatibilityResolver.Status.UNSUPPORTED_ABI,
                SJHERuntimeCompatibilityResolver.resolve(root, "26.3", "riscv64").getStatus());
    }

    @Test public void requiresReadableRuntimeRoot() {
        assertEquals(SJHERuntimeCompatibilityResolver.Status.INVALID_RUNTIME_ROOT,
                SJHERuntimeCompatibilityResolver.resolve(null, "26.3", "arm64-v8a").getStatus());
    }

    @Test public void missingPayloadDoesNotBecomeReady() {
        File root = new File(System.getProperty("java.io.tmpdir"),
                "sjhe-runtime-resolver-test-root");
        if (!root.isDirectory()) assertTrue(root.mkdirs());
        assertEquals(SJHERuntimeCompatibilityResolver.Status.RUNTIME_NOT_INSTALLED,
                SJHERuntimeCompatibilityResolver.resolve(root, "26.4.1", "arm64-v8a").getStatus());
    }
}

package com.eka.sjlauncher.engine.sjhe;

import org.junit.Test;
import static org.junit.Assert.*;

public class SJHEAbiSelectorTest {
    @Test public void selectsFirstSupportedAbiInDeviceOrder() {
        assertEquals("x86_64", SJHEAbiSelector.selectFirstSupported(
                new String[]{"riscv64", "x86_64", "arm64-v8a"}));
    }

    @Test public void skipsUnsupportedEntries() {
        assertEquals("armeabi-v7a", SJHEAbiSelector.selectFirstSupported(
                new String[]{"mips", "unknown", "armeabi-v7a"}));
    }

    @Test public void returnsNullForNullEmptyOrUnsupportedLists() {
        assertNull(SJHEAbiSelector.selectFirstSupported(null));
        assertNull(SJHEAbiSelector.selectFirstSupported(new String[0]));
        assertNull(SJHEAbiSelector.selectFirstSupported(
                new String[]{"mips", "riscv64"}));
    }

    @Test public void recognizesOnlyTheFourDeclaredAndroidAbis() {
        assertTrue(SJHEAbiSelector.isSupported("arm64-v8a"));
        assertTrue(SJHEAbiSelector.isSupported("armeabi-v7a"));
        assertTrue(SJHEAbiSelector.isSupported("x86"));
        assertTrue(SJHEAbiSelector.isSupported("x86_64"));
        assertFalse(SJHEAbiSelector.isSupported("riscv64"));
        assertFalse(SJHEAbiSelector.isSupported(null));
    }

    @Test public void supportedAbiListIsDefensiveCopy() {
        String[] abis = SJHEAbiSelector.getSupportedAbis();
        abis[0] = "changed";
        assertTrue(SJHEAbiSelector.isSupported("arm64-v8a"));
    }
}

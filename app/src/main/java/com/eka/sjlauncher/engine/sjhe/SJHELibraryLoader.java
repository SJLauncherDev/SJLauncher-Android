package com.eka.sjlauncher.engine.sjhe;

import android.os.Build;
import android.os.Process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Explicit, process-wide loader for the SJHE native library dependency graph.
 *
 * Loading libraries does not initialize an engine module or start Minecraft.
 * Android's linker resolves each library's DT_NEEDED dependencies.
 */
public final class SJHELibraryLoader {
    public static final int STATUS_OK = 0;
    public static final int STATUS_UNSUPPORTED_ABI = -1;
    public static final int STATUS_LOAD_FAILED = -2;

    private static final String[] SUPPORTED_ABIS = {
            "arm64-v8a", "armeabi-v7a", "x86", "x86_64"
    };

    /*
     * Explicit topological order from the current CMake target links:
     * sjhe_host -> sjhe_core
     * sjhe_runtime -> sjhe_core, sjhe_compat
     * sjhe_exec -> sjexec
     */
    private static final String[] LOAD_ORDER = {
            "sjexec",
            "sjhe_core",
            "sjhe_compat",
            "sjhe_host",
            "sjhe_runtime",
            "sjhe_renderer",
            "sjhe_platform",
            "sjhe_exec",
            "sjhe_resource"
    };

    private static final List<String> loadedLibraries = new ArrayList<>();
    private static boolean complete;
    private static String selectedAbi;
    private static String failedLibrary;
    private static String lastError;

    private SJHELibraryLoader() {}

    /** Loads all SJHE libraries on explicit request. Safe to call repeatedly. */
    public static synchronized Result loadAll() {
        if (complete) return snapshot(STATUS_OK);

        String abi = selectSupportedAbi();
        if (abi == null) {
            failedLibrary = null;
            lastError = "No supported SJHE ABI in Build.SUPPORTED_ABIS";
            return snapshot(STATUS_UNSUPPORTED_ABI);
        }
        selectedAbi = abi;

        for (String library : LOAD_ORDER) {
            if (loadedLibraries.contains(library)) continue;
            try {
                System.loadLibrary(library);
                loadedLibraries.add(library);
                failedLibrary = null;
                lastError = null;
            } catch (LinkageError error) {
                failedLibrary = library;
                lastError = error.getClass().getSimpleName() + ": "
                        + String.valueOf(error.getMessage());
                return snapshot(STATUS_LOAD_FAILED);
            } catch (SecurityException error) {
                failedLibrary = library;
                lastError = error.getClass().getSimpleName() + ": "
                        + String.valueOf(error.getMessage());
                return snapshot(STATUS_LOAD_FAILED);
            }
        }

        complete = true;
        failedLibrary = null;
        lastError = null;
        return snapshot(STATUS_OK);
    }

    /** Loads only the host's direct dependencies, for the existing host facade. */
    public static synchronized Result loadHost() {
        selectedAbi = selectSupportedAbi();
        if (selectedAbi == null) {
            lastError = "Device ABI is not supported by SJHE";
            return snapshot(STATUS_UNSUPPORTED_ABI);
        }
        final String[] hostOrder = {"sjhe_core", "sjhe_host"};
        for (String library : hostOrder) {
            if (loadedLibraries.contains(library)) continue;
            try {
                System.loadLibrary(library);
                loadedLibraries.add(library);
            } catch (LinkageError error) {
                failedLibrary = library;
                lastError = error.getClass().getSimpleName() + ": "
                        + String.valueOf(error.getMessage());
                return snapshot(STATUS_LOAD_FAILED);
            } catch (SecurityException error) {
                failedLibrary = library;
                lastError = error.getClass().getSimpleName() + ": "
                        + String.valueOf(error.getMessage());
                return snapshot(STATUS_LOAD_FAILED);
            }
        }
        failedLibrary = null;
        lastError = null;
        return snapshot(STATUS_OK);
    }

    private static String selectSupportedAbi() {
        if (Build.SUPPORTED_ABIS == null) return null;
        for (String deviceAbi : Build.SUPPORTED_ABIS) {
            for (String supported : SUPPORTED_ABIS) {
                if (supported.equals(deviceAbi)
                        && ((supported.endsWith("64") || supported.equals("arm64-v8a"))
                        == Process.is64Bit())) {
                    return supported;
                }
            }
        }
        return null;
    }

    private static boolean isSupportedDeviceAbi() {
        return selectSupportedAbi() != null;
    }

    private static Result snapshot(int status) {
        return new Result(status, selectedAbi, failedLibrary, lastError,
                new ArrayList<>(loadedLibraries), complete);
    }

    public static synchronized boolean isComplete() {
        return complete;
    }

    public static synchronized List<String> getLoadedLibraries() {
        return Collections.unmodifiableList(new ArrayList<>(loadedLibraries));
    }

    public static final class Result {
        public final int status;
        public final String abi;
        public final String failedLibrary;
        public final String error;
        public final List<String> loadedLibraries;
        public final boolean complete;

        private Result(int status, String abi, String failedLibrary, String error,
                       List<String> loadedLibraries, boolean complete) {
            this.status = status;
            this.abi = abi;
            this.failedLibrary = failedLibrary;
            this.error = error;
            this.loadedLibraries = Collections.unmodifiableList(loadedLibraries);
            this.complete = complete;
        }

        public boolean isSuccess() {
            return status == STATUS_OK;
        }
    }
}

package com.eka.sjlauncher.engine.sjhe.host;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * Read-only validation boundary for the packaged Horizon Android ELF.
 * A READY result means the file header matches an Android ABI; it does not
 * mean the dynamic linker can load it or that JNI symbols are present.
 */
public final class SJHENativeLibraryProbe {
    public enum Status {
        READY,
        LIBRARY_MISSING,
        ABI_UNSUPPORTED,
        INVALID_ELF,
        ABI_MISMATCH,
        IO_ERROR
    }

    public static final class Result {
        private final Status status;
        private final File library;
        private final String abi;
        private final String detail;

        private Result(Status status, File library, String abi, String detail) {
            this.status = status;
            this.library = library;
            this.abi = abi;
            this.detail = detail;
        }

        public Status getStatus() { return status; }
        public File getLibrary() { return library; }
        public String getAbi() { return abi; }
        public String getDetail() { return detail; }
        public boolean isReady() { return status == Status.READY; }
    }

    private static final class AbiSpec {
        final int elfClass;
        final int machine;
        AbiSpec(int elfClass, int machine) {
            this.elfClass = elfClass;
            this.machine = machine;
        }
    }

    public Result inspect(File nativeLibraryDirectory, String libraryName,
                          String[] supportedAbis) {
        if (libraryName == null
                || !libraryName.matches("lib[A-Za-z0-9_.-]+\\.so")
                || libraryName.contains("..")) {
            throw new IllegalArgumentException("A plain native library filename is required.");
        }
        if (nativeLibraryDirectory == null || supportedAbis == null) {
            throw new IllegalArgumentException("Native directory and ABI list are required.");
        }

        File library = new File(nativeLibraryDirectory, libraryName);
        try {
            String parent = nativeLibraryDirectory.getCanonicalPath() + File.separator;
            if (!library.getCanonicalPath().startsWith(parent)) {
                throw new IllegalArgumentException("Native library path escapes its directory.");
            }
        } catch (IOException error) {
            return result(Status.IO_ERROR, library, "", "Unable to validate native library path.");
        }
        if (!library.isFile() || !library.canRead()) {
            return result(Status.LIBRARY_MISSING, library, "", "Native library is absent or unreadable.");
        }

        String matchedAbi = null;
        AbiSpec expected = null;
        for (String abi : supportedAbis) {
            AbiSpec candidate = specFor(abi);
            if (candidate != null) {
                matchedAbi = abi;
                expected = candidate;
                break;
            }
        }
        if (expected == null) {
            return result(Status.ABI_UNSUPPORTED, library, "",
                    "No supported Android ABI was supplied by the platform.");
        }

        byte[] header = new byte[20];
        try (FileInputStream input = new FileInputStream(library)) {
            int offset = 0;
            while (offset < header.length) {
                int count = input.read(header, offset, header.length - offset);
                if (count < 0) break;
                offset += count;
            }
            if (offset != header.length || (header[0] & 0xff) != 0x7f
                    || header[1] != 'E' || header[2] != 'L' || header[3] != 'F'
                    || (header[5] & 0xff) != 1 || (header[6] & 0xff) != 1) {
                return result(Status.INVALID_ELF, library, matchedAbi,
                        "File does not contain a valid little-endian ELF header.");
            }
            int elfClass = header[4] & 0xff;
            int elfType = (header[16] & 0xff) | ((header[17] & 0xff) << 8);
            int machine = (header[18] & 0xff) | ((header[19] & 0xff) << 8);
            if (elfType != 3) {
                return result(Status.INVALID_ELF, library, matchedAbi,
                        "Native library is not an ELF shared object.");
            }
            if (elfClass != expected.elfClass || machine != expected.machine) {
                return result(Status.ABI_MISMATCH, library, matchedAbi,
                        "ELF class or machine does not match " + matchedAbi + ".");
            }
            return result(Status.READY, library, matchedAbi,
                    "ELF header matches " + matchedAbi + "; dynamic loading is not verified.");
        } catch (IOException e) {
            return result(Status.IO_ERROR, library, matchedAbi,
                    "Unable to read native library header: " + e.getMessage());
        }
    }

    private static Result result(Status status, File file, String abi, String detail) {
        return new Result(status, file, abi, detail);
    }

    private static AbiSpec specFor(String abi) {
        if ("arm64-v8a".equals(abi)) return new AbiSpec(2, 183);
        if ("armeabi-v7a".equals(abi)) return new AbiSpec(1, 40);
        if ("x86".equals(abi)) return new AbiSpec(1, 3);
        if ("x86_64".equals(abi)) return new AbiSpec(2, 62);
        return null;
    }
}

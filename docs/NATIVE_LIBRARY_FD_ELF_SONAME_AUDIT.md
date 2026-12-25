# Native Library FD Lifecycle and ELF SONAME Patch Audit

**Branch:** backup  
**Audit date:** 2026-12-23  
**Scope:** app/src/main/jni/sjexec/driver_helper/nsbypass.c  
**Status:** Source hardening committed in backup (latest native fix: 32f1aa5fa436bf251c8a4b4a8d0ff72fb0411fa5); Android build and device verification remain pending.

## Findings fixed

### 1. ELF input validation

The previous SONAME patcher trusted ELF offsets, section indexes, section sizes, dynamic-entry sizes and string-table offsets read from the input file. Malformed or truncated input could therefore cause out-of-bounds reads or writes.

The patch now validates:

- Minimum ELF header size, ELF magic, little-endian encoding, ELF version and expected class for the compiling ABI.
- ELF header and section-header entry sizes, plus alignment of section-header and dynamic-entry tables before typed access.
- A non-empty section table whose complete range fits inside the input file.
- The dynamic section's linked section index, expected entry size, integral entry count and file range.
- The linked string table type, non-zero size and file range.
- The SONAME string offset and terminating NUL within the string table.
- Equal existing and replacement SONAME lengths before modifying the mapped bytes.

Extended section numbering is not accepted by this focused loader path; unsupported or malformed inputs fail closed.

### 2. File reading and arithmetic

- The source library is read in a loop, retrying interrupted reads and rejecting EOF/short input.
- Page alignment checks for power-of-two page size and size overflow before rounding.
- The rounded file size is checked against the signed file-offset range before truncation.
- The memfd_create syscall is compile-guarded so ABIs without __NR_memfd_create can use the fallback path.

### 3. FD and temporary-file lifecycle

- The original library FD is closed after the SONAME patch operation, including failure paths.
- The patched-library FD remains open for the complete synchronous android_dlopen_ext() call and is closed immediately after the call returns.
- The fallback temporary file is unlinked after the load attempt and on patch/load preparation failures.
- Fallback names use an atomic increment to avoid a data race in the process-local name counter.

The Android NDK documents ANDROID_DLEXT_USE_LIBRARY_FD as loading from the supplied library_fd. This implementation does not assume the linker takes ownership of the descriptor; it keeps the descriptor valid through the call and then closes its own descriptor.

## Remaining verification

- [ ] Compile SJExec with the configured Android NDK for arm64-v8a.
- [ ] Compile SJExec for armeabi-v7a, x86 and x86_64.
- [ ] Exercise the memfd path on Android.
- [ ] Exercise the fallback temporary-file path and verify no temporary file remains.
- [ ] Test valid system ELF libraries and reject malformed/truncated ELF fixtures.
- [ ] Run namespace loading and repeated load/unload scenarios on Android devices.

A source commit is not evidence that the native code compiles or that Android linker behavior has passed device testing.

## Public repository impact

This fix improves native input validation and resource cleanup, but it does not clear the repository for public visibility or binary redistribution. The blockers in PUBLIC_REPOSITORY_READINESS.md remain, especially third-party license/provenance mapping, full-history secrets review, successful CI/NDK builds and real-device renderer/runtime testing.

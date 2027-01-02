# SJHE Native Core — Module 01

## Status

The first native SJ Horizon Engine module is implemented as source and wired
into the Android CMake build:

- Target: `sjhe_core`
- Output: `libsjhe_core.so`
- Source: `app/src/main/jni/sjhe/core/src/sjhe_core.cpp`
- Public C ABI: `app/src/main/jni/sjhe/core/include/sjhe/core/sjhe_core.h`

This is an initial native foundation, not a gameplay engine. It does not
initialize Minecraft, create a window, load a renderer, or approve native
launches.

## Responsibilities in this first increment

1. Expose a small, stable C ABI for later SJHE modules.
2. Report the native API and core version.
3. Provide a thread-safe, repeatable core lifecycle:
   `UNINITIALIZED -> INITIALIZED -> SHUTDOWN`.
4. Return explicit status codes and static status descriptions.
5. Keep the core independent of the future host, runtime, renderer,
   platform, execution, resource, and compatibility modules.

## ABI contract

The exported API is declared in `sjhe_core.h`. ABI version 1 is independent
of the product version (0.1.0). The header uses C-compatible types and
`extern "C"` linkage so that future C and C++ modules can consume it without
depending on C++ standard-library ABI details.

Callers must initialize `sjhe_core_info.struct_size` to
`sizeof(sjhe_core_info)` before calling `sjhe_core_get_info`.

## Build integration

CMake defines a shared target named `sjhe_core`, which produces
`libsjhe_core.so`. It is compiled with C++17, warnings enabled, and hidden
default symbol visibility; only declarations marked with `SJHE_CORE_API`
are intended to be exported.

The existing Android ABI allowlist remains unchanged:
`arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.

## Deliberate boundaries

- No JNI entry points are added in this core module.
- No Java `System.loadLibrary` call is added yet.
- No existing `sjlaunch`, `sjruntime`, `sjexec`, or renderer target is
  renamed or removed.
- No future module is linked to the core until its dependency contract is
  defined.
- The core lifecycle is infrastructure only; it is not evidence that native
  gameplay or Horizon compatibility works.

## Verification still required

The source and CMake wiring must be built with the Android NDK for all
supported ABIs. Then inspect each ELF's class, machine, exported symbols,
SONAME, and dynamic dependency closure, and verify the packaged APK entries.
No build, ELF inspection, APK packaging audit, or device load test is claimed
by this source change.

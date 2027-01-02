# SJHE Native Test Suite

## Scope

The host-native test harness exercises the public C ABI contracts of all eight
SJHE modules without loading Android JNI or requiring a physical device.

It covers:

- Core ABI version, metadata and lifecycle validation.
- Host ABI metadata and core lifecycle coordination.
- Renderer automatic selection, strict unsupported requests and lifecycle.
- Platform capability validation and borrowed-window state transitions.
- Execution render-spec validation and round-trip behavior.
- Resource identifier/path validation and registry operations.
- Compatibility exact-version resolution for 26.3, 26.4 and 26.4.1.
- Runtime selection through the compatibility bridge and lifecycle ordering.
- Module 11 coordinator startup ordering, selected renderer state and reverse-order shutdown.

## Build and run

From the repository root on a host with CMake and Ninja:

```sh
cmake -S tests/native -B build/sjhe-native-tests -G Ninja -DCMAKE_BUILD_TYPE=Debug
cmake --build build/sjhe-native-tests --parallel 2
ctest --test-dir build/sjhe-native-tests --output-on-failure
```

The test harness compiles the SJHE module implementation sources directly into
one host executable. This keeps module state shared during cross-module tests.
A small test-only SJExec stub supplies the existing execution adapter's external
symbols; it does not replace or modify production SJExec.

## Boundaries

- These are host-native contract tests, not Android ABI builds.
- They do not validate JNI registration, Android linker behavior, APK packaging,
  GPU probing, EGL/Vulkan context creation, game process attachment, or gameplay.
- The test-only affinity stub is intentionally a no-op.
- Compatibility entries are descriptors, not functional Minecraft adapters.
- Passing this suite does not enable native game launch.

The Android NDK four-ABI build and ELF audit remain a separate CI job.

## Android instrumentation coverage

`SJHEHostInstrumentedTest` also contains Android-side checks for the complete
native library load plan, coordinator JNI registration and unsupported-version
failure rollback, followed by host JNI lifecycle validation. These tests must
run on a compatible emulator/device; source presence is not a test result.

# SJHE Native Host — Module 02

## Status

The first native host foundation is implemented as a shared C ABI module:

- CMake target: `sjhe_host`
- Output: `libsjhe_host.so`
- Public header: `app/src/main/jni/sjhe/host/include/sjhe/host/sjhe_host.h`
- Implementation: `app/src/main/jni/sjhe/host/src/sjhe_host.cpp`
- Required dependency: `sjhe_core`

## Responsibilities implemented

1. Expose a versioned C-compatible host API.
2. Report host ABI version and the core ABI version.
3. Coordinate host initialization with `sjhe_core`.
4. Coordinate host shutdown with `sjhe_core`.
5. Provide a thread-safe host lifecycle state and stable status strings.
6. Build as a separate shared object linked against `sjhe_core`.

## Lifecycle contract

The current host lifecycle is:

```text
UNINITIALIZED --initialize--> INITIALIZED --shutdown--> SHUTDOWN
                                  ^                         |
                                  |------ initialize -------|
```

- Repeated initialize while initialized returns success.
- Shutdown before first initialization returns invalid state.
- Repeated shutdown after shutdown returns success.
- Core initialization/shutdown failures are surfaced as `CORE_ERROR`.
- The host mutex serializes host lifecycle operations.

The host currently owns the call order, not the process-wide Android lifecycle.
It does not create threads, windows, EGL/Vulkan objects, or game instances.

## JNI boundary

The Java facade is com.eka.sjlauncher.engine.sjhe.host.SJHEHost. The native
adapter is sjhe/host/src/sjhe_host_jni.cpp and is compiled into libsjhe_host.so.

Implemented JNI contract:
1. Java explicitly loads sjhe_core before sjhe_host.
2. Load failures are caught and retained as a diagnostic string; they do not
   escape from a static initializer or crash launcher startup.
3. JNI_OnLoad registers five static native methods against the exact Java
   class name and fails library loading if registration fails.
4. Java exposes explicit initialize, shutdown, state and ABI-version methods.
5. Shutdown does not load libraries as a side effect.
6. No Activity, Application startup hook or game-launch path invokes this
   facade in this increment.
7. R8/ProGuard keeps the registered Java class and its native methods.

The facade's return values are the native host status/state integers documented
by the C ABI. STATUS_LIBRARY_NOT_LOADED is a Java-only sentinel and is not a
native status value.

## Dependency boundary

- `sjhe_host` links to `sjhe_core`.
- `sjhe_core` does not depend on host.
- Host does not link to the existing `sjlaunch`, `sjruntime`, `sjexec`,
  `sjrenderer`, or GLFW targets in this increment.
- Existing launcher targets and Java launch flow remain unchanged.
- No existing native target is renamed or removed.

## Build and verification

The CI workflow now requests `sjhe_host` for the four supported Android ABIs
and audits its ELF header, SONAME and exported C ABI symbols alongside core
and renderer. The workflow configuration itself has not been treated as proof
of a successful build.

Still required:
- Confirm the GitHub Actions run result for the host commit.
- Verify ELF machine/class for the host library for each ABI.
- Inspect its dynamic dependency closure, including `libsjhe_core.so`.
- Verify APK packaging and load order.
- Add native lifecycle tests.
- Run the four-ABI CI workflow and inspect its result.
- Verify APK packaging and load the JNI facade on an Android device.

No Android build, native test, APK packaging test, or device load test is
claimed by this source change. Native launch remains disabled.

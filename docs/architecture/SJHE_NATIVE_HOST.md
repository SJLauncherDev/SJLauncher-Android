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

This increment deliberately establishes the native host C ABI first. It does
not yet export Java `native` methods, register JNI methods, or add
`JNI_OnLoad`. The Java package/class and lifecycle ownership must be defined
before adding JNI symbols; otherwise the native module could expose an
unreferenced or conflicting Java entry point.

The next JNI increment should:
1. Add a Java-side host facade in the existing application package.
2. Define explicit load/init/shutdown/error behavior.
3. Load the host library only after its packaged dependency is available.
4. Call the host C ABI through a small JNI adapter.
5. Keep JNI exceptions and native status conversion explicit.
6. Avoid loading the host from UI code or enabling game launch as a side effect.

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
- Add the Java/JNI facade and device-level load test.

No Android build, native test, APK packaging test, or device load test is
claimed by this source change. Native launch remains disabled.

# SJHE Android Runtime Loader & Native Library Dependency Manager

## Scope

`SJHELibraryLoader` is an explicit Java-side coordinator for loading the
SJHE shared libraries packaged in the Android application. It uses
`System.loadLibrary()`, allowing Android's class loader and linker namespace
to resolve native dependencies. It does not use raw `dlopen()`.

Loading a shared library is not the same as initializing its engine module.
This loader does not initialize the runtime, create graphics contexts, launch
Minecraft, or change launcher startup behavior.

## Dependency order

The ordered load plan follows the current CMake target link relationships:

1. `sjexec` — existing execution dependency required by `sjhe_exec`.
2. `sjhe_core` — shared core required by host and runtime.
3. `sjhe_compat` — compatibility descriptor service required by runtime.
4. `sjhe_host` — JNI host; its `JNI_OnLoad` registers the host facade.
5. `sjhe_runtime`
6. `sjhe_renderer`
7. `sjhe_platform`
8. `sjhe_exec`
9. `sjhe_resource`

Android system libraries and C++ runtime dependencies are resolved by the
Android linker from each ELF object's `DT_NEEDED` entries; they are not
duplicated in the Java load list.

## ABI selection

The loader checks `Build.SUPPORTED_ABIS` against the four configured targets:
`arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`. It also checks the
process bitness with `Process.is64Bit()` to avoid selecting a 32-bit ABI for a
64-bit process or vice versa. The actual packaged ABI and ELF machine must
still be verified by the APK packaging audit.

## State and failure behavior

- Calls are synchronized and safe to repeat from multiple Java threads.
- Successfully loaded libraries are recorded in load order.
- A failed load returns the library name and a concise error description.
- Android does not support unloading an individual library loaded by
  `System.loadLibrary()`; after a partial failure, a later call can continue
  with libraries not yet loaded.
- A successful load does not call any module initialization or shutdown API.
- `loadHost()` preserves the existing host-only entry point and loads only
  `sjhe_core` followed by `sjhe_host`.

## Usage

Full explicit load:

```java
SJHELibraryLoader.Result result = SJHELibraryLoader.loadAll();
if (!result.isSuccess()) {
    // Report result.failedLibrary and result.error.
    return;
}
// Libraries are loaded; engine modules are not initialized.
```

Host-only use remains available through `SJHEHost.load()`.

## Validation boundaries

The Android instrumentation test checks the host JNI boundary and host
lifecycle. It does not yet exercise every library in `loadAll()` on a device.
The four-ABI CI build and ELF audit are static build/package checks, not proof
of runtime linker success on every Android device. Device/emulator validation
of the complete load plan remains required.

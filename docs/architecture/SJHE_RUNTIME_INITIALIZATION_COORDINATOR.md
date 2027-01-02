# SJHE Runtime Initialization Coordinator

## Purpose

Module 11 adds one explicit startup/shutdown coordinator across the existing
SJHE native modules. Java calls the coordinator through methods registered by
`libsjhe_host.so`; the native coordinator owns the ordered lifecycle and
rollback. It does not replace the launcher startup path and is not called
automatically.

## Startup order

1. **Host/Core** — `sjhe_host_initialize()`; the host initializes the core.
2. **Runtime/Compatibility** — resolve the exact game version and initialize
   runtime integration. Only the registered versions 26.3, 26.4 and 26.4.1
   are accepted by the current compatibility descriptor table.
3. **Platform** — validate and store the caller-supplied Android capability
   snapshot. This is not a hardware probe and does not create an EGL surface.
4. **Renderer** — choose a backend from the supplied capability snapshot and
   prepare the selector state. This does not create a GPU device/context or
   submit frames.
5. **Execution** — validate and apply the render specification through the
   existing SJExec adapter.

The resource registry has no initialize/shutdown lifecycle API in Module 07.
It is therefore not falsely represented as an initialized stage here.

## Shutdown and rollback

Shutdown runs in reverse dependency order:

1. Release renderer preparation state.
2. Shut down platform state.
3. Shut down runtime integration.
4. Shut down host, which shuts down core.

If any startup stage fails, the coordinator attempts reverse-order rollback
for every stage already started. A rollback failure returns
`SJHE_COORDINATOR_ROLLBACK_ERROR` and leaves the coordinator in FAILED state.
The coordinator does not attempt to unload shared libraries; Android does not
provide safe per-library unloading for `System.loadLibrary()`.

The SJExec render specification has no reset/shutdown API. Its last configured
values remain in the existing SJExec global state; a later coordinator start
can replace them. No execution worker is started by this module.

## Java entry point

`SJHERuntimeCoordinator.start(Config)` first loads the host library through
`SJHELibraryLoader`, then invokes the native coordinator. The caller must
provide an exact supported game version and a capability snapshot obtained
from real platform checks. Do not set Vulkan, GLES, EGL, compatibility or
native-window flags based only on device model assumptions.

The requested backend constants are:
- 0 — AUTO
- 1 — Vulkan
- 2 — OpenGL ES
- 3 — Compatibility

Example (illustrative values only; replace them with measured capabilities):

```java
SJHERuntimeCoordinator.Config config = new SJHERuntimeCoordinator.Config(
    "26.4.1", androidApiLevel,
    vulkanAvailable, vulkanApiVersion,
    openGlesAvailable, openGlesMajor, openGlesMinor,
    eglAvailable, nativeWindowAvailable,
    0, compatibilityAvailable,
    false, 0, displayWidth, displayHeight, refreshRate
);
int status = SJHERuntimeCoordinator.start(config);
if (status != SJHERuntimeCoordinator.STATUS_OK) {
    // Report the status; the coordinator has attempted rollback.
    return;
}
// Later, on explicit owner shutdown:
SJHERuntimeCoordinator.shutdown();
```

## State/status contract

Coordinator states:
- STOPPED (0)
- STARTING (1)
- RUNNING (2)
- STOPPING (3)
- FAILED (4)

Statuses:
- OK (0)
- INVALID_ARGUMENT (1)
- INVALID_STATE (2)
- RUNTIME_ERROR (3)
- PLATFORM_ERROR (4)
- RENDERER_ERROR (5)
- EXEC_ERROR (6)
- ROLLBACK_ERROR (7)

Repeated start while RUNNING is idempotent. Start is rejected while a
transition is in progress. Shutdown while STOPPED is idempotent.

## Validation boundaries

Host-native tests cover successful startup, selected backend, module states
and reverse-order shutdown. Android instrumentation coverage checks JNI
registration and a deliberately unsupported-version startup to exercise
failure rollback. These tests are source changes until CI/device execution
confirms their results.

This module does not:
- probe actual GPU/driver capabilities;
- attach/acquire/release an Android native window;
- create EGL/Vulkan contexts or render frames;
- start a Minecraft JVM, process or game session;
- initialize a resource file/archive loader;
- enable native launch in the launcher UI.

Those remain separate implementation and validation tasks.

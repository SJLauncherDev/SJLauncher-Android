# SJHE Platform Interface — Module 05

## Scope
`libsjhe_platform.so` provides a C ABI for validated platform capability
snapshots and borrowed native-window lifecycle tracking. It is not yet a
hardware-probing or graphics implementation.

## Capability ownership
The Android host/platform adapter must obtain capability values from supported
Android APIs and pass the snapshot to SJHE. This module validates and stores
the values; it does not call EGL, Vulkan, GLES or Android window APIs.
Boolean fields accept only 0 or 1. Version fields must be zero when their
capability is unavailable. Available OpenGL ES requires a non-zero major version.

## Window ownership
`sjhe_platform_attach_window` accepts a non-zero borrowed token only when
native_window_available is true. SJHE does not acquire, release, retain or
dereference it. The host must keep the underlying window alive until detach
or shutdown. This does not create EGLSurface, VkSurfaceKHR, swapchain or context.

## Lifecycle
- initialize stores a validated snapshot and enters READY.
- update_info updates capabilities only while READY.
- attach_window enters SURFACE_ATTACHED.
- detach_window clears the borrowed token and returns to READY.
- shutdown clears state and enters SHUTDOWN.
- Invalid transitions return explicit status codes.
Calls are serialized with an internal mutex; no Android callbacks or UI threads
are owned by this module.

## ABI and remaining work
SJHE_PLATFORM_ABI_VERSION is 1. Remaining work: real Android API/GPU probes,
EGL/Vulkan handle adapters, native-window reference management, input
integration, instrumentation tests and four-ABI device/emulator validation.

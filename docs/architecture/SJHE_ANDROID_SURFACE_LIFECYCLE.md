# SJHE Android Surface & Native Window Lifecycle

## Scope

Module 14 adds an explicit JNI bridge from a real Android `Surface` to the
existing SJHE platform window attachment API. It does not create a Surface,
start SJHE, change launcher UI, or connect an existing game rendering path.

## Ownership contract

- The Android Surface owner remains responsible for its Java Surface lifecycle.
- Call `SJHESurfaceBridge.attachSurface(surface)` only after the coordinator
  has started with `nativeWindowAvailable=true` and while the Surface is valid.
- JNI obtains an owned native reference with `ANativeWindow_fromSurface()`.
- SJHE platform receives the native pointer as a borrowed token only.
- The JNI host retains the acquired reference and releases it exactly once with
  `ANativeWindow_release()` when detached.
- Call `detachSurface()` from the owner's surface-destroyed callback before
  the Java Surface is destroyed.
- Coordinator shutdown releases an attached reference before shutting down the
  platform module. A second attach is rejected; detach without an attachment
  is rejected.

## Status and limitations

The bridge is opt-in and is not wired into the launch activity or any existing
Surface callback because the current repository audit did not establish a
single authoritative SJHE Surface owner. The manifest contains a legacy
NativeActivity registration, which must not be silently repurposed.

The bridge does not create EGL surfaces/contexts, Vulkan surfaces/swapchains,
or render frames. It does not establish GPU synchronization or renderer
readiness. The caller must not destroy the Surface until detach has completed.

## Required follow-up validation

1. Identify the actual SJHE rendering Surface owner and its create/change/destroy
   callbacks.
2. Wire attach/detach only at that owner, preserving all existing UI and launch
   flows.
3. Add lifecycle instrumentation using a real test Surface (for example a
   SurfaceTexture-backed Surface) and verify repeated create/destroy cycles.
4. Run Android Gradle compilation, native ABI CI, and device/emulator tests.
5. Add size-change propagation only when the renderer's resize contract exists.

## Validation status

Source changes are committed. Android Gradle compilation, native CI, and
instrumentation tests have not yet been run for this module. This bridge is not
evidence of a working renderer or Minecraft gameplay.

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

The bridge and `SJHESurfaceHolderCallback` are opt-in. The callback adapter
handles `surfaceCreated`, `surfaceChanged`, and `surfaceDestroyed`; it retries
attachment on the first size callback if the coordinator was not yet running
when the Surface was created. Call `attachCurrentSurface()` explicitly if the
coordinator starts after the last Surface callback.

The adapter is not registered by the launcher automatically. The manifest's
`SJHorizonNativeActivity` is a legacy NativeActivity configured for
`horizon_android` / `starling_on_create`; it is not an SJHE Surface owner and
must not be silently repurposed. No existing launch activity or UI was changed.

Surface width and height are recorded in the platform module through
`sjhe_platform_update_surface_size()` and can be read through
`sjhe_platform_get_surface_size()`. These are lifecycle metadata only; no
renderer resize or GPU resource recreation is performed.

The bridge does not create EGL surfaces/contexts, Vulkan surfaces/swapchains,
or render frames. It does not establish GPU synchronization or renderer
readiness. The caller must not destroy the Surface until detach has completed.

## Required follow-up validation

1. Introduce an SJHE-owned rendering view/activity before registering the
   callback adapter; do not attach it to the legacy Starling NativeActivity.
2. Add lifecycle instrumentation using a real test Surface (for example a
   SurfaceTexture-backed Surface) and verify repeated create/destroy cycles.
3. Define the renderer resize contract before forwarding dimensions to EGL or
   Vulkan resource recreation.
4. Run Android Gradle compilation, native ABI CI, and device/emulator tests.

## Validation status

Source changes are committed. Android Gradle compilation, native CI, and
instrumentation tests have not yet been run for this module. This bridge is not
evidence of a working renderer or Minecraft gameplay.

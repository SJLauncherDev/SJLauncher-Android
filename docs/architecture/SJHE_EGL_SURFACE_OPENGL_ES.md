# SJHE EGL Surface & OpenGL ES Context Integration

## Scope

Module 16 adds an opt-in EGL implementation inside the existing
`libsjhe_renderer.so` boundary. It creates an EGL display connection, selects
an EGL window configuration, creates an OpenGL ES 2 or 3 context, and creates
an EGL window surface from the borrowed `ANativeWindow` retained by the JNI
host. It does not add a ninth shared library.

## Ownership and ordering

- JNI remains the owner of the acquired `ANativeWindow` reference.
- `sjhe_egl_create()` borrows the pointer; it never acquires or releases it.
- EGL owns its display connection, context, and EGLSurface.
- EGL resources must be destroyed before JNI calls `ANativeWindow_release()`.
- If the context was made current on a render thread, that same thread must call
  `SJHESurfaceBridge.clearEglCurrent()` before another thread detaches the
  Surface. A failed unbind prevents detach and native-window release.
- Call `makeEglCurrent()` before GLES work and `swapEglBuffers()` after the
  frame. The API does not issue GL draw calls or create a render loop.
- Surface resize calls update platform metadata and query the EGL surface size.

## Backend behavior

EGL context creation is attempted only when SJHE selected the OpenGL ES
renderer. Vulkan and Compatibility selections do not create an EGL context.
The selected GLES major version is capped at 3; versions below 3 request GLES 2.
A configuration/context/surface failure rolls back the platform window
attachment and releases the acquired native-window reference.

## Error handling

The API distinguishes invalid arguments/state, unsupported host-native use,
display initialization, config, context, surface, and context-lost failures.
Context loss is reported; automatic context recreation is deliberately not
performed. The caller must stop rendering, clear current state where possible,
detach/recreate the Android Surface, and explicitly retry initialization.

## Concurrency and limitations

All EGL API calls are serialized by an internal mutex. EGL current-context
state is thread-local; therefore the thread that called `makeEglCurrent()`
must call `clearEglCurrent()` before a different thread destroys the surface.
The caller must coordinate render-thread shutdown before Surface destruction.
Do not run this path concurrently with GLFW or another owner of the same
Android Surface.

The implementation does not set a viewport, perform GL rendering, manage GPU
resources, implement frame pacing, or provide a Vulkan surface/swapchain.
There is still no SJHE-owned rendering Activity/View registered in the existing
launcher UI. The optional SurfaceHolder adapter is not wired into the legacy
Starling NativeActivity or existing launcher UI.

## Validation status

Host-native contract tests cover the non-Android unsupported boundary and
argument validation. Android EGL creation, context binding, swap, resize,
context-loss recovery, and teardown still require Android build and real-device
or emulator instrumentation. No working GLES renderer or Minecraft gameplay
is claimed by this module.

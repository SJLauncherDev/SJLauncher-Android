# SJHE OpenGL ES Render Pipeline & Frame Lifecycle

## Scope

Module 17 adds a minimal GLES frame lifecycle to the opt-in EGL path in
`libsjhe_renderer.so`. It provides an explicit begin/end frame contract:
make the EGL context current, query the actual EGL window-surface dimensions,
set the GLES viewport, clear the color buffer, and swap the EGL buffers.

## API

- `sjhe_egl_begin_frame(r, g, b, a)`: validates normalized color components,
  makes the EGL context current on the calling thread, queries surface size,
  sets `glViewport(0, 0, width, height)`, and clears
  `GL_COLOR_BUFFER_BIT`.
- `sjhe_egl_end_frame()`: swaps the EGL window buffers and closes the frame.
- Java callers use `SJHESurfaceBridge.beginEglFrame()` and
  `SJHESurfaceBridge.endEglFrame()`.

The older explicit make-current / clear-current operations remain available
for controlled setup and teardown. Do not call end-frame without a successful
begin-frame. Do not detach the Surface while a frame is active.

## Frame sequence

1. Initialize the SJHE coordinator with OpenGL ES selected.
2. Attach a valid Android Surface.
3. On the dedicated render thread, call `beginEglFrame()`.
4. Issue application-owned GLES draw calls on that same thread.
5. Call `endEglFrame()` to present the frame.
6. Stop the render thread before detaching the Surface or shutting down SJHE.

The API currently clears the color buffer before application draw calls. It
does not impose a clear color; callers supply RGBA values in the inclusive
range 0 to 1. The viewport uses the actual EGL surface dimensions queried for
the frame, not merely the requested metadata dimensions.

## State and errors

Only one frame may be open at a time. Invalid color values are rejected.
Calling begin/end without a valid EGL context/surface returns an invalid-state
or EGL failure status. Context loss and swap failures are reported to the
caller; automatic recovery and render-thread recreation are not implemented.

## Boundaries

This is a minimal frame lifecycle, not a complete Minecraft renderer. It does
not create shaders, programs, vertex/index buffers, textures, FBOs, render
passes, depth/stencil attachments, lighting, chunk meshes, UI composition,
frame pacing, or a continuous render loop. It does not change the existing
GLFW/legacy renderer path or wire a render Surface into launcher UI.

## Validation

Host-native tests validate unsupported-platform behavior and invalid color
arguments. Android GLES calls, viewport dimensions, buffer swaps, Surface
recreation, context-loss handling, and visual output require Android build and
real-device/emulator instrumentation. No visual or gameplay success is claimed
until those tests are executed.

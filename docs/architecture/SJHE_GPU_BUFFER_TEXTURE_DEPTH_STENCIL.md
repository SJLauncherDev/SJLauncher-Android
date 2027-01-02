# SJHE GPU Buffer, Texture, Depth & Stencil Foundation

Modules 24–26 extend the existing OpenGL ES renderer in `libsjhe_renderer.so`.
They do not introduce another shared library.

## Module 24 — Mesh Buffer Upload & GPU Memory Management

- Existing `sjhe_gles_create_buffer` creates a tracked array or element buffer from caller-provided bytes.
- `sjhe_gles_update_buffer` updates a validated byte range with `glBufferSubData`.
- `sjhe_gles_get_buffer_size` reports the tracked allocation size.
- `sjhe_gles_get_memory_stats` reports tracked buffer count, buffer bytes and texture count.
- Accounting is an estimate of bytes requested through this API, not a driver-reported physical GPU-memory measurement.
- Buffer updates require the owning EGL context to be current and a frame to be open. Buffer size queries and aggregate stats are metadata queries and do not require a frame.

## Module 25 — Texture Upload & Management

- Existing `sjhe_gles_create_texture_rgba` uploads RGBA8 pixels (or allocates storage when the pixel pointer is null).
- `sjhe_gles_update_texture_rgba` replaces the complete image of a tracked texture using RGBA/unsigned-byte data.
- Texture IDs must belong to the active SJHE EGL context.
- Dimensions and byte-size arithmetic are validated before GL calls.
- Mipmap generation, compressed formats, partial-region uploads, sampler objects and context-loss restoration are not implemented in this module.

## Module 26 — Depth & Stencil Pipeline

- EGL config selection requests a 24-bit depth buffer and 8-bit stencil buffer.
- `sjhe_gles_set_depth_state` controls depth testing, depth writes and comparison function.
- `sjhe_gles_set_stencil_state` controls stencil testing, comparison, masks and the three stencil operations.
- `sjhe_gles_clear_depth_stencil` clears either or both buffers.
- State calls require an open frame and the owning context current.
- A requested EGL config is not proof that every device provides the requested attachment sizes; device-level EGL validation remains required.

## Validation boundaries

Host-native tests validate argument and unsupported-platform contracts. They do not execute GLES calls. Android NDK builds, four-ABI CI, device EGL configuration, texture/buffer uploads and visual depth/stencil tests must be observed in CI or on a real device before these modules are considered runtime-validated.

## Deferred work

- GPU allocation failure recovery and budget enforcement.
- Buffer orphaning/ring buffers and asynchronous upload.
- Texture formats, mipmaps, atlases and partial updates.
- Depth precision policy, depth-only passes, stencil masks for actual scene effects.
- Context-loss resource recreation and renderer integration with Minecraft world data.

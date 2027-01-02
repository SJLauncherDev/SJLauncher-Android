# SJHE GLES Shader & GPU Resource Management

## Scope

Module 18 extends the opt-in OpenGL ES backend inside `libsjhe_renderer.so`.
It adds a small resource manager for shader objects, linked programs, vertex /
index buffers, and RGBA8 2D textures. It does not add another shared library.

## Public API

- `sjhe_gles_create_shader`: compiles vertex or fragment source and returns a
  tracked shader ID.
- `sjhe_gles_create_program`: links two tracked shader IDs and returns a
  tracked program ID.
- `sjhe_gles_create_buffer`: uploads bytes to an array or element buffer using
  static, dynamic, or stream usage.
- `sjhe_gles_create_texture_rgba`: uploads RGBA pixel data to a 2D texture,
  using linear filtering and clamp-to-edge wrapping.
- `sjhe_gles_delete_resource`: deletes one tracked object by resource type.
- `sjhe_gles_release_all_resources`: deletes all tracked programs, shaders,
  buffers, and textures.

Java access is exposed through `SJHESurfaceBridge`. Resource creation and
deletion must occur on the render thread while the owning EGL context is
current. IDs are native GLES object names and are valid only for that context.

## Ownership and cleanup

The manager tracks objects created through its API. It does not take ownership
of caller byte arrays or shader strings after each upload/compile call.
Programs are deleted before shaders during bulk cleanup. Explicit deletion
rejects unknown IDs and unsupported resource types.

Call `releaseAllGlesResources()` while the context is current, then unbind and
detach the surface. Context teardown clears the manager's bookkeeping because
the context-owned GL objects cease to exist with that context. A context-loss
recovery path must recreate shaders, programs, buffers, and textures from
application-owned source/data; the manager does not retain source assets.

## Validation and constraints

Input validation rejects null/empty shader data, invalid shader types, invalid
buffer targets/usages, invalid dimensions, and texture byte-count overflow.
Host-native contract tests cover unsupported-platform and invalid-input paths.
They do not execute GLES driver calls.

Shader compile/link failures currently return a generic initialization failure;
detailed driver info logs and structured diagnostics are not yet exposed.
The manager does not implement VAOs, framebuffer objects, renderbuffers,
samplers, mipmap generation, compressed textures, uniform reflection, shader
caching, asynchronous uploads, GPU fences, memory budgeting, or automatic
resource recreation.

## Integration boundary

This API is an opt-in GLES resource foundation. It is not yet connected to a
Minecraft scene graph, chunk renderer, texture atlas, lighting pipeline, or
existing GLFW renderer. Do not use the same EGL context concurrently from
multiple threads. The calling render thread must coordinate all GL operations
and cleanup.

Android NDK builds and real-device/emulator tests are still required to verify
driver-specific shader compilation, object creation/deletion, context loss,
and visual output. No gameplay rendering is claimed.

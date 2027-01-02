# SJHE GLES Geometry & Draw Command Pipeline

## Scope

Module 19 adds explicit geometry binding and draw submission to the existing
OpenGL ES backend in `libsjhe_renderer.so`. It is a low-level GLES2-compatible
command layer, not a Minecraft renderer or scene system.

## Frame contract

Geometry commands must be issued on the EGL context-owning render thread after
`sjhe_egl_begin_frame()` and before `sjhe_egl_end_frame()`. The caller must
create and upload resources through Module 18 first.

Recommended order:

1. Create vertex and optional index buffers.
2. Create and link vertex/fragment shaders into a tracked program.
3. Begin a frame.
4. Bind the program with `sjhe_gles_use_program()`.
5. Bind an array buffer and configure vertex attributes.
6. Optionally bind an element buffer and texture.
7. Submit `draw_arrays` or `draw_elements`.
8. End the frame to present.

## Geometry API

- `sjhe_gles_use_program(program_id)`: use a program created by SJHE.
- `sjhe_gles_bind_array_buffer(buffer_id)`: bind a tracked array buffer;
  ID zero unbinds it.
- `sjhe_gles_bind_element_buffer(buffer_id)`: bind a tracked index buffer;
  ID zero unbinds it.
- `sjhe_gles_set_vertex_attribute(location, components, data_type,
  normalized, stride_bytes, offset_bytes)`: configure and enable one vertex
  attribute from the currently bound tracked array buffer.
- `sjhe_gles_draw_arrays(mode, first_vertex, vertex_count)`: submit a
  non-indexed draw.
- `sjhe_gles_draw_elements(mode, index_count, index_type, index_offset)`:
  submit an indexed draw. An SJHE-tracked element buffer must be bound;
  `index_offset` is a byte offset into that buffer.
- `sjhe_gles_bind_texture_2d(texture_id, texture_unit)`: bind a tracked 2D
  texture to a device-supported texture unit; ID zero unbinds it.

Accepted primitive modes are points, lines, line strip/loop, triangles,
triangle strip, and triangle fan. Vertex component counts are 1–4. Vertex
scalar types are signed/unsigned byte, signed/unsigned short, and float.
Index types are unsigned byte and unsigned short, as supported by GLES 2.

## Validation

The API checks frame/context state, tracked program and buffer IDs, primitive
modes, counts, attribute component/type ranges, stride bounds, tracked vertex/index buffer byte ranges, and texture
unit limits. GLES driver errors are returned as a generic initialization
failure. Driver-specific validation and shader diagnostics remain future work.

Host-native tests cover invalid arguments and unsupported-platform behavior;
they do not execute an actual GLES driver. Android NDK compilation and
instrumented device/emulator tests are required to validate real draw calls.

## Limitations

This module does not yet provide VAOs (not core GLES2), vertex-layout objects,
automatic attribute-location discovery, uniform setters, material management,
framebuffers, render targets, depth/stencil configuration, batching, sorting,
draw-call statistics, GPU fences, or GPU memory budgeting. It does not render
Minecraft terrain, entities, UI, lighting, or texture atlases.

All GLES operations and cleanup must be serialized by the render thread.
Do not concurrently use the same EGL context from multiple threads or allow
another renderer to mutate its GL state behind this manager.

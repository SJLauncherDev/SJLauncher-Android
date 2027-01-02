# Module 23 — SJHE Mesh & Vertex Processing Foundation

## Scope
Adds CPU-side mesh descriptor validation and GLES vertex/index-buffer submission helpers to the existing `libsjhe_renderer.so`. No new shared library or UI changes.

## Vertex layout
Supports interleaved attributes with 1–4 components and scalar types float32, signed/unsigned 8-bit and signed/unsigned 16-bit. Validation checks stride bounds, component counts, normalization flags, attribute-location uniqueness, and offset arithmetic.

## Mesh descriptor
A mesh view references caller-owned vertex memory, 16-bit index memory, and an attribute array. Validation checks non-empty data, descriptor size, total vertex byte-size overflow, every index against vertex count, and every attribute against the vertex stride. The caller retains ownership; no memory is copied or freed.

## GLES submission
`sjhe_mesh_bind_vertex_layout` binds an existing tracked array buffer and configures its attributes. `sjhe_mesh_draw_indexed` binds an existing tracked element buffer and issues a 16-bit indexed draw. Both require the caller's active SJHE EGL context and open frame. Buffer creation/upload remains through Module 18 APIs.

## Validation boundary
Host-native tests cover descriptor validity, invalid layouts, duplicate locations, index bounds, and the non-Android GLES unsupported contract. Actual GPU upload/draw behavior still requires Android NDK and device testing.

## Not included
No mesh file decoder, OBJ/GLTF importer, automatic GPU upload, dynamic streaming allocator, skeletal animation, batching, frustum culling, chunk meshing, or Minecraft world rendering.

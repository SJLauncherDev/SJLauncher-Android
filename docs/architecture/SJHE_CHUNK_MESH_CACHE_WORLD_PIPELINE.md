# SJHE Modules 36–38 — Chunk Mesh, Cache, World Pipeline

## Module 36: Chunk Mesh Builder
- Accepts a caller-supplied 16×16×16 occupancy byte array (x-fastest; nonzero means solid).
- Emits exposed axis-aligned voxel faces as local-space XYZ positions and 16-bit triangle indices.
- Performs a sizing pass before writing, so callers can allocate exact output buffers.
- Does not decode Minecraft palettes, block states, fluids, transparency, UVs, texture atlases, biome tint, or lighting.
- The caller owns all output buffers and subsequent GPU upload.

## Module 37: CPU Chunk Mesh Cache
- Bounded to 256 entries, keyed by section key; revision is checked during copy.
- Stores CPU position/index arrays, not GPU handles.
- Replacing a key atomically replaces its stored revision and data under a mutex.
- Caller must invalidate or replace entries when source section data changes.

## Module 38: World Render Pipeline
- Builds a frustum from the supplied OpenGL clip-space view-projection matrix.
- Submits visible registered chunk sections to the existing render queue and drains it through the caller's callback.
- Caller must own the active EGL/GLES frame/context and call on the render thread.
- Callback remains responsible for resolving mesh/material/program IDs to actual GPU resources and issuing draw commands.
- A culling/queue failure can leave earlier packets queued; callers should clear or explicitly manage the queue before retrying.

## Validation
A host-native test target covers single-voxel geometry, adjacent-voxel face removal, cache copy/revision/invalidation, and pipeline callback execution. Tests are authored here; passing status requires a CI run or local execution.

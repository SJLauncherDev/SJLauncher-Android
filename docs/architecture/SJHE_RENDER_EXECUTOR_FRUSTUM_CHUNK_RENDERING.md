# SJHE Modules 33–35

## Module 33 — Render Command Executor
Adds a synchronous queue-drain executor with a caller-supplied packet callback. The callback runs on the calling thread, intended to be the render thread with the EGL context and frame already active. The executor deliberately does not guess how opaque mesh/material IDs map to GPU buffers or material descriptors; the callback owns that mapping and performs GLES calls. A callback failure stops draining after the failed packet has been removed from the queue.

## Module 34 — Frustum Culling
Extracts six normalized planes from an OpenGL column-major view-projection matrix and tests axis-aligned bounding boxes using the positive-vertex method. Invalid/non-finite inputs are rejected. This is conservative frustum visibility only; no occlusion, portal, distance or hierarchical culling.

## Module 35 — Chunk Rendering Foundation
Stores up to 512 caller-provided chunk-section descriptors, each with a stable key, AABB, opaque mesh/material/program IDs and model matrix. Visible sections are copied under the registry lock and submitted to the shared render queue after releasing the lock. Chunk mesh generation, terrain/biome/light data, atlas management, GPU upload, rebuild scheduling and Minecraft version decoding are not implemented here. Queue submission may partially succeed if the queue fills; the returned visible count reports packets submitted before failure.

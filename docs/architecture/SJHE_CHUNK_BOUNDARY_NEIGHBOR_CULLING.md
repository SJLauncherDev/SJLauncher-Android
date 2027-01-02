# SJHE Module 40 — Chunk Boundary Neighbor Culling

- Adds `sjhe_chunk_mesh_build_greedy_with_neighbors()` while preserving `sjhe_chunk_mesh_build_greedy()`.
- The optional neighbor descriptor supplies six 16×16 byte masks: negative/positive X, Y, and Z. Nonzero means the adjacent section's boundary voxel is solid.
- Masks are face-oriented and indexed as `u + 16*v`, using the same per-face U/V basis as the greedy mesher. This avoids ambiguous axis remapping.
- A boundary face is suppressed only when the corresponding neighbor mask cell is solid. Missing mask pointers mean the neighbor is treated as empty.
- The sizing pass and output pass use the same visibility rules; caller-owned buffers and existing capacity limits remain unchanged.
- Tests cover all six directions, empty-neighbor behavior, and the legacy API.
- This remains occupancy-only opaque voxel meshing; Minecraft block-state, fluid, transparency, lighting, UV, atlas, and neighbor data acquisition are outside this module.

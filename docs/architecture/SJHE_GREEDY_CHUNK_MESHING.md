# SJHE Module 39 — Greedy Chunk Meshing

- Adds the greedy mesh builder while preserving the baseline per-face builder.
- For each of six face directions and each of 17 boundary planes, builds a 16×16 visibility mask.
- Merges adjacent coplanar exposed faces into rectangles and emits four XYZ vertices plus six 16-bit indices per quad.
- The face basis is selected per direction to preserve outward triangle winding.
- A sizing pass runs before output writes; output buffers remain caller-owned.
- Occupancy-only opaque voxel meshing: no Minecraft block-state decoding, transparency, UVs, ambient occlusion, lighting, atlas materials, or cross-section neighbor data.
- Native test cases cover one voxel, two adjacent voxels, a full section, and a checkerboard worst-case pattern.

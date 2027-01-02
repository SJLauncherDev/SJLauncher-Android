# Module 21 — SJHE Transform & Lighting Foundation

## Scope
Adds CPU-side, renderer-independent transform math and a basic directional diffuse-light calculation to the existing `libsjhe_renderer.so`. No additional shared library is introduced.

## Matrix convention
All matrices are 4x4 OpenGL column-major arrays of 16 floats. Multiplication computes A × B. Perspective uses the conventional OpenGL clip-space depth range. The mat4 uniform API from Module 20 accepts the resulting matrix directly.

## Transform API
- Identity and matrix multiplication.
- Translation and scale matrices.
- Axis-angle rotation in radians; zero-length axis is rejected.
- Perspective projection with validated FOV, aspect, near and far planes.
- Look-at view matrix; degenerate view/up vectors are rejected.

## Lighting API
`sjhe_lighting_directional` normalizes the normal and light direction, computes max(dot(N,L),0), combines ambient + diffuse × factor, and clamps RGBA output to [0,1]. The light direction points from the surface toward the light. This is a simple Lambert diffuse foundation, not a complete lighting model.

## Validation
Native tests cover identity, composition, perspective validation, look-at degeneracy, axis normalization and directional lighting. Android rendering integration and device visual validation are not claimed.

## Not included
No scene graph, camera controller, per-vertex normals, specular/PBR, shadows, gamma-correct pipeline, Minecraft chunk lighting, entity lighting or material registry. The functions are native C ABI; Java/JNI wrappers are not part of this module.

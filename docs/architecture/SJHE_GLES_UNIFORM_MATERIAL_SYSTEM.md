# Module 20 — SJHE GLES Uniform & Material System

Adds program-specific uniform lookup, integer/float/vector/matrix uniform writes, and a compact material binding call.

## API
- Uniform lookup by name on a tracked linked program.
- Integer and scalar float setters.
- vec2, vec3, vec4 setters.
- One column-major mat4 setter (transpose=false).
- Material binding for an optional RGBA color uniform and optional 2D sampler/texture unit.

## Contract
All calls require an open GLES frame and the owning EGL context current on the calling thread. Uniform locations are program-specific and must be looked up again after program relink/recreation. Setters reject negative locations and non-finite float inputs. A material may use -1 for either optional uniform; a nonzero texture ID must be tracked by SJHE. Material binding requires the supplied program to be current.

## Limits
This does not add UBOs, shader reflection/cache, a material registry, PBR/lighting, texture atlases, or Minecraft-specific materials. Host-native tests cover argument contracts and unsupported-platform behavior only; Android GLES execution and device rendering remain unverified.

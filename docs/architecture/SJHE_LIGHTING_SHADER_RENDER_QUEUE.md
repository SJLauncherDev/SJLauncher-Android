# SJHE Modules 30–32 — Lighting, Shader Pipeline, Render Queue

## Module 30 — Lighting Pipeline
Adds a validated CPU point-light reference evaluator with range cutoff, constant/linear/quadratic attenuation, Lambert diffuse response, ambient contribution and clamped RGBA output. Existing directional lighting remains available. This is a foundational forward-lighting primitive, not a complete Minecraft lighting model, PBR, shadows, gamma-correct pipeline or chunk lighting.

## Module 31 — Shader Pipeline
Adds a source-pair build coordinator over the existing tracked GLES shader/program APIs. It validates inputs, creates vertex and fragment shaders, links a program, cleans temporary shader objects, and returns a short status diagnostic. Driver compiler/linker logs are not yet exposed by the underlying GLES API; diagnostic strings therefore describe the failing stage, not vendor logs. Requires a current SJHE EGL context on Android.

## Module 32 — Render Queue
Adds a mutex-protected bounded queue (256 packets). Submission validates IDs and finite model matrices. Pop orders packets deterministically by program ID, material ID, then submission sequence. Queue operations do not call GLES and can be used by producer threads; the render thread must pop and execute packets while its EGL context/frame is current. Mesh/material IDs are opaque references; lifetime validation and actual draw dispatch remain caller responsibilities.

All three modules compile into the existing `libsjhe_renderer.so`. Native tests cover CPU lighting, input validation, and queue ordering. Android GLES compilation and visual rendering still require Android/device validation.

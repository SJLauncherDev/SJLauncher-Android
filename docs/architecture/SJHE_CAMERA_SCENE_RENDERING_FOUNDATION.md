# Module 22 — SJHE Camera & Scene Rendering Foundation

## Scope
Adds CPU-side camera matrix construction, scene-object model transforms, and a small GLES draw-submission helper to the existing `libsjhe_renderer.so`. No additional shared library or launcher UI changes.

## Camera
`sjhe_camera_build_matrices` validates a version-sized camera descriptor and builds OpenGL column-major view, perspective projection, and projection × view matrices. Invalid projection values and degenerate look-at vectors are rejected. Output buffers are written only after all calculations succeed.

## Scene objects
`sjhe_scene_object_build_model` builds Translation × Rotation × Scale using Module 21 conventions. Rotation axis must be non-zero, and all supplied values must be finite.

## Draw submission
`sjhe_scene_draw_object` binds an existing tracked GLES program, uploads model and view-projection matrices plus an RGBA color, then issues an array draw. The caller must already have an open SJHE GLES frame, current EGL context, bound vertex data, and matching shader uniforms. It does not create geometry or buffers.

## Validation boundary
Host-native tests validate camera matrices, object transform composition, invalid/degenerate inputs, and the non-Android GLES unsupported contract. Actual Android shader execution, GPU output, frame pacing, depth testing, and device visual output require Android NDK/device testing.

## Not included
No scene graph hierarchy, mesh loader, camera input controller, depth-buffer configuration, culling, batching, chunk/entity renderer, texture/material registry, or Minecraft world rendering. This is a camera and draw-submission foundation only.

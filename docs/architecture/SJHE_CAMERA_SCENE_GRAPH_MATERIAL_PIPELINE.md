# SJHE Camera Controller, Scene Graph & Material Pipeline

Modules 27–29 extend the existing `libsjhe_renderer.so`. They are renderer foundations, not a Minecraft world renderer.

## Module 27 — Camera Controller

- `sjhe_camera_controller_init` derives orbit parameters from an existing camera.
- `sjhe_camera_controller_orbit` adjusts yaw and pitch; pitch is clamped to avoid a singular pole.
- `sjhe_camera_controller_zoom` adjusts orbit distance with finite minimum and maximum bounds.
- `sjhe_camera_controller_build_camera` produces a camera descriptor validated through the existing camera matrix builder.
- Angles are radians. The caller owns the controller state; there is no global active camera or input-system binding.

## Module 28 — Scene Graph

- Fixed-capacity, mutex-protected registry of 128 nodes.
- Nodes store local `sjhe_scene_object` transforms and optional parent IDs.
- Parent changes reject self-parenting, unknown IDs and ancestor cycles.
- World matrices are composed parent-first using the existing column-major transform API.
- Removing a node detaches its direct children as roots. Clearing removes all nodes.
- This is a transform hierarchy only: no renderable ownership, visibility, animation, culling, ECS, or automatic GPU submission.

## Module 29 — Material & Texture Pipeline

- `sjhe_material` stores a tracked shader program ID, optional color/sampler uniform locations, RGBA base color, and optional tracked texture ID/unit.
- Validation checks structure size, IDs, uniform locations, color range, and sampler/texture consistency.
- Binding selects the program, uploads base color, binds the texture and assigns the sampler unit.
- Shader compilation, texture upload, resource lifetime and context ownership remain with the existing GLES resource APIs.

## Validation

Host-native tests cover camera orbit/zoom math, scene graph hierarchy/cycle handling/removal, and material descriptor validation. GLES material binding is expected to report unsupported on host-native builds. No actual Android GLES execution or device rendering is performed by these tests.

Android four-ABI builds, camera input integration, GPU material binding and real scene rendering remain to be validated on CI/devices. These modules do not yet render Minecraft terrain, entities, UI, or chunks.

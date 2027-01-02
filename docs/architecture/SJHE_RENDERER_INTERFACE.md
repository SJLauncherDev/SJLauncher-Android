# SJHE Renderer Interface

## Scope
The renderer module defines a stable C ABI and deterministic backend selector.
It does not create graphics contexts, load drivers, compile shaders, submit
frames, or render Minecraft content.

## Backends
- Vulkan: selected only when a platform capability probe reports it available.
- OpenGL ES: selected only when a platform capability probe reports it available.
- Compatibility: integration slot for a separately implemented adapter; it is
  not a software renderer or emulator by itself.

## Selection contract
AUTO priority is Vulkan, OpenGL ES, then Compatibility. Explicit requests are
strict: if unavailable, selection returns UNSUPPORTED_BACKEND and does not
silently choose another. The caller supplies capabilities from real probes.
The selector does not infer support from ABI, GPU name, or version fields.

## Implementation boundary
This is interface and selection infrastructure only. Vulkan device creation,
EGL/GLES context management, swapchain/surface lifecycle, shader translation,
renderer bridges, synchronization, and device validation remain future work.
No external renderer implementation is copied or bundled.

## ABI
SJHE_RENDERER_ABI_VERSION is 1. Public functions are exported. Callers must
initialize struct_size before invoking the selector.

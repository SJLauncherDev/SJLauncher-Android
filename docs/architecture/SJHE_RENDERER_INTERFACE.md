# SJHE Renderer Interface — Module 04

## Scope

The renderer module exposes a stable C ABI for backend selection and a
thread-safe backend preparation/release lifecycle. It does not yet create
graphics contexts, load drivers, compile shaders, submit frames or render
Minecraft content.

## Backend contracts

- Vulkan: selectable only when an external platform capability probe reports it available.
- OpenGL ES: selectable only when an external platform capability probe reports it available.
- Compatibility: a slot for a separately implemented adapter; it is not a
  software renderer or emulator by itself.

Capability values are caller-supplied. The renderer does not infer support from
an ABI, GPU name or device profile and does not perform hardware probing itself.

## Selection

AUTO priority is Vulkan, OpenGL ES, then Compatibility. Explicit requests are
strict: if unavailable, selection returns UNSUPPORTED_BACKEND and does not
silently choose another backend.

## Lifecycle

1. The caller fills the capability structure using real platform probe results.
2. The caller invokes the selector.
3. The caller passes a successful selection to prepare_backend.
4. Repeating preparation for the same backend is safe.
5. Preparing a different backend while one is prepared returns INVALID_STATE.
6. release_backend clears the active selection and moves the state to RELEASED.
7. Releasing before any preparation returns INVALID_STATE.

The current "prepared" state records the selected backend only. It does not
mean a Vulkan device, EGL context, Android surface or compatibility renderer
has been created.

## ABI

SJHE_RENDERER_ABI_VERSION remains 1. Existing selection structures and
functions remain available; new lifecycle functions are additive. Public
functions are exported explicitly. Callers must initialize struct_size before
passing extensible structures.

## Remaining work

- Implement real Android GPU/driver capability probes in Module 05.
- Define platform-owned EGL/Vulkan handles and surface lifecycle.
- Implement actual Vulkan and OpenGL ES adapter operations.
- Define compatibility adapter behavior and validate it against real fixtures.
- Add native unit tests and four-ABI build/device validation.

No external renderer implementation is copied or bundled.

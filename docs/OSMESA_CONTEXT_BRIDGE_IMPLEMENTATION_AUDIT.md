# VirGL / Freedreno / Panfrost OSMesa Context Bridge Audit

Status: **Bridge not implemented; launch remains intentionally blocked**  
Target branch: `backup`  
Source baseline reviewed: `16acf9485238a611a0e427c4419f4488c8656ed5`

## 1. Executive result

The three renderer libraries are not launch-ready in SJ Launcher. The current code has renderer metadata and native-library presence checks, but it does not implement the OSMesa-to-EGL/GLFW context lifecycle required by the Minecraft/LWJGL rendering path.

This change does **not** claim to implement that bridge. It adds a regression guard so future edits cannot accidentally treat the existing OSMesa payload as a working renderer.

## 2. Source findings

### 2.1 Java preflight

`renderer/RendererLoader.java` rejects `VIRGL`, `FREEDRENO`, and `PANFROST` with status `-30` before native renderer activation. The required-library filename checks later in the method are therefore not evidence of readiness.

### 2.2 Native activation

`jni/renderer/RendererLoader.cpp` has an explicit grouped rejection for all three backends. It returns `-30` and explains that the OSMesa-to-EGL/context bridge is absent. This is the correct fail-closed behavior.

### 2.3 RendererBridge

`renderer/RendererBridge.java` and `jni/RendererBridge.cpp` expose renderer inspection, ABI, and GPU-hint diagnostics. They do not create or manage EGL/OSMesa contexts.

### 2.4 SJExec and GLFW integration

`sjexec/include/sjexec.h` exposes an EGL provider handle and render-spec fields. `sjexec.c` loads the selected EGL library and records GLES settings. The reviewed SJExec API does not expose the complete OSMesa lifecycle needed by these backends:

- OSMesa context creation and destruction;
- OSMesa framebuffer allocation / binding;
- EGL display, config, context, and window-surface coordination;
- make-current handoff between the OSMesa renderer and GLFW's Android surface;
- swap/present routing and resize handling;
- orderly teardown and repeated-launch behavior.

The current Java `prepareEglBackend` switch also has no VirGL/Freedreno/Panfrost provider mapping and throws for unregistered providers. The current launch flow therefore cannot truthfully claim these backends are connected to SJExec/GLFW.

## 3. Required bridge architecture

A correct port must adapt the upstream OSMesa bridge contract to SJ Launcher rather than copying Pojav/Zalith files blindly.

Required layers:

1. **Driver bootstrap** — per-backend Gallium environment and driver selection, with explicit validation of each backend's required libraries.
2. **OSMesa loader** — resolve the exact OSMesa exports from the pinned library for the current ABI; validate symbols before use.
3. **Context lifecycle** — create/destroy OSMesa contexts and manage framebuffer storage with checked dimensions, formats, and ownership.
4. **EGL/GLFW presentation** — connect the OSMesa output to the actual Android GLFW surface lifecycle; handle surface recreation, resize, swap, and teardown.
5. **VirGL transport** — configure and manage the vtest server/socket lifecycle, detect startup failure, and shut it down safely.
6. **SJExec integration** — add an explicit, versioned bridge API; do not overload the current EGL-only `prepareEgl` method with an implied OSMesa implementation.
7. **Launch integration** — select the bridge before JVM startup and ensure LWJGL's GL provider resolves to the bridge contract rather than simply loading an OSMesa library.
8. **Four-ABI build** — build or source-verify all bridge objects and dependencies for `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
9. **Provenance and licensing** — map every imported source and binary to its exact upstream revision, license, build recipe, and SHA-256.
10. **Validation** — test context creation, make-current, resize, swap/present, teardown, repeated launches, and real Minecraft/LWJGL frame presentation.

## 4. Backend-specific considerations

| Backend | Additional integration requirement | Current state |
|---|---|---|
| VirGL | vtest transport/server lifecycle plus OSMesa/EGL presentation | Blocked |
| Freedreno | Adreno-compatible Gallium/driver stack plus OSMesa/EGL presentation | Blocked |
| Panfrost | Compatible Mali Gallium stack plus OSMesa/EGL presentation | Blocked |

A renderer's GPU family label is not enough to establish driver compatibility. Android vendor driver, kernel interfaces, userspace Mesa build, Vulkan/EGL integration, and ABI must all match.

## 5. Safety regression check added

`tools/audit_osmesa_context_bridge_guard.py` checks that:

- Java preflight still rejects all three renderers;
- native activation still rejects all three renderers with `-30`;
- RendererBridge remains documented as diagnostics-only;
- the SJExec header does not silently claim the missing OSMesa lifecycle;
- Java EGL preparation still fails closed for unregistered providers.

This is a source-level regression check only. It does not prove the bridge works, inspect ELF symbols, verify dependency closure, or test frame presentation.

## 6. Readiness decision

- VirGL: **NOT IMPLEMENTED / BLOCKED**
- Freedreno: **NOT IMPLEMENTED / BLOCKED**
- Panfrost: **NOT IMPLEMENTED / BLOCKED**
- Java/native fail-closed protection: **present in source; CI regression guard added**
- Full context bridge, four-ABI binary validation, and device tests: **outstanding**

Do not enable these renderer choices as launch-ready until the complete bridge and the validation gates above are implemented and passed.

# OSMesa / Android Context Bridge Port Audit

**Status:** Source compatibility audit complete; bridge implementation not yet integrated.
**Target branch:** `backup` only.
**SJ Launcher base commit inspected:** `32aa569c8ba81d5b9001de876a209a5f9eb09814`.
**Selected upstream:** `AngelAuraMC/Amethyst-Android`, branch `v3_openjdk`, pinned commit `9423d6054115767b56de7ed0b83ed18fc1eba3c2`.
**GLFW submodule:** `MojoLauncher/glfw`, pinned commit `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.

## Important correction

The selected Amethyst implementation is **not an OSMesa-to-EGL context adapter**. It has two separate rendering paths:

- `ctxbridges/gl_bridge.c`: creates an EGL display, EGL config, EGL context and EGL window/pbuffer surfaces.
- `ctxbridges/osm_bridge.c`: creates an OSMesa context and renders into an `ANativeWindow_Buffer`; it locks/posts the Android native window directly. It does not create an EGL context for OSMesa.

The top-level `egl_bridge.c` selects the EGL path for renderer IDs beginning with `opengles`, and selects the OSMesa path for `vulkan_zink`. Therefore, describing the Amethyst OSMesa path as an EGL context bridge would be inaccurate.

## SJ compatibility findings

1. SJ's current `RendererBridge.cpp` exposes renderer diagnostics only; it does not own a rendering context or Android surface.
2. SJ's `RendererLoader.cpp` prepares renderer libraries and environment variables, but it does not create or swap OSMesa contexts.
3. SJ's GLFW submodule is MojoLauncher GLFW at the pinned commit above. Its EGL context code acquires the EGL provider through `mojoexec_acq_egl_handle()`.
4. The GLFW OSMesa implementation currently allocates a private memory buffer and its `swapBuffersOSMesa()` is a no-op. That default implementation does not present an OSMesa framebuffer to SJ's Android native window.
5. Amethyst's OSMesa bridge depends on its Pojav-specific global environment (`pojav_environ`), including `pojavWindow`, `mainWindowBundle`, and renderer lifecycle state. Those globals and callback contracts do not exist in SJExec and must not be copied as if they were compatible.
6. The Amethyst bridge also depends on its OSMesa dynamic loader and the actual `libOSMesa.so` implementation. Availability and dependency closure for all four SJ ABIs have not yet been proven.

## Required port design

- Keep the existing SJExec / Mojo GLFW architecture; do not import Amethyst's Pojav global state or its full launcher JNI layer.
- Add an SJ-owned OSMesa surface/context provider with explicit create, make-current, swap, resize/surface-replacement, detach, and destroy operations.
- Connect that provider to the Android GLFW context/window lifecycle so the framebuffer is presented to the current `ANativeWindow`; a standalone helper that GLFW never calls is not an integration.
- Preserve per-thread current-context state and native-window acquire/release ownership.
- Keep EGL and OSMesa paths separate. Do not pass an OSMesa context where an EGLContext is expected, or route OSMesa through `eglMakeCurrent`.
- Add runtime checks for the required OSMesa symbols and library dependencies before offering the backend.
- Keep VirGL, Freedreno, and Panfrost disabled until each selected Gallium driver, OSMesa ABI, dependency set, and actual Minecraft render path are verified independently.

## Licensing

The inspected Amethyst repository includes GNU LGPL version 3. Preserve the applicable license text and upstream attribution for any adapted source. Before distribution, verify the exact file-level license scope and provide the corresponding source/changes as required. Do not assume SJ Launcher's root GPL-3.0 notice replaces the upstream LGPL obligations.

## Verification gate

No bridge source was changed in this audit because the upstream OSMesa implementation is not a drop-in EGL adapter and its Pojav lifecycle contract does not match SJExec. The next implementation change must include:

- CMake integration for all four source ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
- Native-window lifecycle tests covering first surface, resize/replacement, background/foreground, and teardown.
- OSMesa symbol/dependency validation for each ABI.
- GitHub Actions native build success for each ABI.
- Device validation proving frames reach the Android surface before any backend is marked launch-ready.

## Source references

- Amethyst pinned source: https://github.com/AngelAuraMC/Amethyst-Android/tree/9423d6054115767b56de7ed0b83ed18fc1eba3c2/app_pojavlauncher/src/main/jni
- Amethyst OSMesa bridge: https://github.com/AngelAuraMC/Amethyst-Android/blob/9423d6054115767b56de7ed0b83ed18fc1eba3c2/app_pojavlauncher/src/main/jni/ctxbridges/osm_bridge.c
- Amethyst EGL bridge: https://github.com/AngelAuraMC/Amethyst-Android/blob/9423d6054115767b56de7ed0b83ed18fc1eba3c2/app_pojavlauncher/src/main/jni/ctxbridges/gl_bridge.c
- Amethyst bridge selection: https://github.com/AngelAuraMC/Amethyst-Android/blob/9423d6054115767b56de7ed0b83ed18fc1eba3c2/app_pojavlauncher/src/main/jni/egl_bridge.c
- Amethyst license: https://github.com/AngelAuraMC/Amethyst-Android/blob/9423d6054115767b56de7ed0b83ed18fc1eba3c2/LICENSE
- SJ renderer loader: https://github.com/SJLauncherDev/SJLauncher/blob/backup/app/src/main/jni/renderer/RendererLoader.cpp
- SJ native build: https://github.com/SJLauncherDev/SJLauncher/blob/backup/app/src/main/jni/CMakeLists.txt
- Mojo GLFW OSMesa implementation: https://github.com/MojoLauncher/glfw/blob/7a6c6ceb51f20cd0db84dec2914ac1a0237051f6/src/osmesa_context.c
- Mojo GLFW EGL implementation: https://github.com/MojoLauncher/glfw/blob/7a6c6ceb51f20cd0db84dec2914ac1a0237051f6/src/egl_context.c

## Follow-up repository and GLFW source inspection

Inspected again at SJ Launcher `backup` HEAD `70311ac27a269f1bec38c1b34bfad29a07052603` and the pinned Mojo GLFW submodule commit `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.

- The SJ repository tree has no tracked `libOSMesa.so`, `libOSMesa.so.6`, or `libOSMesa.so.8` under any ABI's `app/src/main/jniLibs` directory. The tracked `.so` files visible there are Git LFS pointer files; their actual binary payloads are not readable through the repository text endpoint.
- `app/build.gradle` has a pinned Zalith 2.9.3 APK extraction task that copies every non-SJ-owned `.so` from the universal APK into each ABI directory. This could provide OSMesa if that APK contains a compatible library, but the APK's ZIP entries and OSMesa payload have not yet been inspected. Therefore OSMesa availability remains **unverified**, not confirmed absent from the build output.
- Mojo GLFW's `src/osmesa_context.c` allocates a private RGBA heap buffer and passes it to `OSMesaMakeCurrent`. Its `swapBuffersOSMesa()` is explicitly a no-op. Supplying `libOSMesa` alone would therefore still not display frames on Android.
- The same GLFW source dynamically searches for `libOSMesa.so.8` and `libOSMesa.so.6` by default, and requires the OSMesa context, make-current, destroy, color/depth buffer and proc-address entry points. The optional `OSMesaCreateContextAttribs` symbol is not mandatory in its loader.
- The pinned Android window hook currently adjusts the native-window transform hint; it does not provide an OSMesa presentation path. A real port must connect the GLFW Android window lifecycle to a safely retained `ANativeWindow`, copy/present the OSMesa color buffer with correct format/stride handling, and handle surface replacement and teardown.

### Updated implementation gate

Do not add a speculative OSMesa provider or enable VirGL/Freedreno/Panfrost yet. First inspect the exact native-library entries in the checksum-pinned Zalith 2.9.3 APK (or obtain a separately licensed, reproducible OSMesa build for all four ABIs), then verify each library's exported symbols and transitive dependencies. Only after that should the GLFW Android OSMesa presentation path be implemented and compiled. No native source or renderer readiness flags were changed in this follow-up.


## GLFW Android OSMesa lifecycle inspection (2026-12-23)

Inspected the exact pinned Mojo GLFW source at `7a6c6ceb51f20cd0db84dec2914ac1a0237051f6`.

### Newly confirmed facts

- `src/CMakeLists.txt` always compiles `osmesa_context.c` into GLFW, and the Android backend compiles `android_window.c`. OSMesa is already part of the GLFW source build; this is not a missing-source-file problem.
- `_glfwCreateWindowAndroid()` already branches on `GLFW_OSMESA_CONTEXT_API`, calls `_glfwInitOSMesa()`, then `_glfwCreateContextOSMesa()`. The Android window creation path can create an OSMesa context when the required library is present.
- `src/osmesa_context.c` allocates a private RGBA heap buffer, calls `OSMesaMakeCurrent()`, and registers GLFW context callbacks. However, `swapBuffersOSMesa()` is an explicit no-op. The buffer is not copied to or posted through Android's current `ANativeWindow`.
- `src/android_window.c` owns Android surface lifecycle state and already has EGL surface handling. The OSMesa path does not use that EGL presentation code, and the inspected source has no OSMesa-to-ANativeWindow presentation callback.
- `src/android_platform.h` declares Android window/platform operations but has no OSMesa presentation API. A correct change must coordinate the OSMesa buffer with the native-window synchronization and surface replacement lifecycle already used by the Android backend.

### Corrected implementation plan

1. Do not create a second OSMesa context implementation in SJExec: GLFW already owns context creation and thread-current callbacks.
2. Extend the pinned GLFW Android OSMesa path so its swap callback safely obtains the current retained `ANativeWindow`, validates dimensions/stride/format, presents the OSMesa RGBA buffer, and releases the window on every exit path.
3. Handle surface absent/replaced, resize, background/foreground, and context teardown without accessing a stale native window. Avoid holding the Android surface lock during long GPU work.
4. Verify OSMesa buffer orientation and pixel format explicitly; do not assume RGBA byte order matches the Android window format.
5. Confirm the actual OSMesa library and required symbols/dependencies for each supported ABI before enabling the renderer in Java/native preflight.
6. Add focused native tests or a test harness for buffer conversion and lifecycle state, then build all four ABIs in CI. Only after an Android device renders a real frame should VirGL/Freedreno/Panfrost readiness be changed.

### Scope and status

This is a source-level audit update only. No GLFW submodule source, renderer enablement, runtime library, or native lifecycle code was modified. The pinned GLFW submodule remains unchanged, and VirGL/Freedreno/Panfrost must remain fail-closed.


## OSMesa payload and symbol audit automation (2026-12-23)

Added `tools/audit_osmesa_payload.py` and a CI step immediately after the pinned Zalith APK extraction task. The audit examines extracted `.so` files whose names contain `osmesa` for each supported ABI and records:

- Whether an OSMesa-named library was imported for the ABI.
- Whether GLFW's expected core OSMesa exports are present: create context, make current, destroy context, get color buffer, get depth buffer, and get proc address.
- The library's `DT_NEEDED` entries for follow-up dependency closure review.

The report is attached to the existing APK workflow artifact. It is deliberately non-blocking for the general APK build: a missing library or symbol is reported as **BLOCKED**, not silently treated as a successful renderer. The separate dependency-closure audit remains responsible for recursively resolving shared-library dependencies.

### Current verification status

- Source and workflow changes are committed to `backup`.
- The workflow has not yet been run for this commit, so no result is claimed for the actual Zalith APK payload.
- The script's symbol audit is not a context/presentation test. The GLFW Android OSMesa swap path remains a no-op until a native-window presentation implementation is added.
- VirGL, Freedreno, and Panfrost remain fail-closed. No renderer readiness flag was changed.


## APK soname discovery and release-safety follow-up (2026-12-23)

The Gradle importer selects only filenames ending exactly in .so, while the pinned GLFW loader also probes versioned names such as libOSMesa.so.8 and libOSMesa.so.6. The audit now inspects the checksum-pinned APK ZIP entries directly as well as extracted JNI files, and recognizes unversioned and versioned sonames. Versioned entries are inspected from a temporary directory and explicitly reported as not extracted by the current Gradle importer; they are not copied into jniLibs or treated as runtime-ready.

Unit tests cover versioned sonames, ABI matching, and rejection of unrelated libraries. This is a discovery/diagnostic change only: it does not rename libraries, alter runtime loading, or enable any renderer.

The APK workflow pre-release job is gated behind an explicit workflow_dispatch boolean input named publish_prerelease, defaulting to false. Ordinary pushes to backup can build and verify APKs but cannot automatically publish a release.

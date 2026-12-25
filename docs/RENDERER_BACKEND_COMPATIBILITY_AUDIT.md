# SJ Launcher Renderer Backend Compatibility Audit

Status: **Source-level audit; binary, build, and device verification pending**  
Target branch: `backup`

## 1. Scope

Reviewed `RendererManager.cpp`, `RendererLoader.cpp`, `RendererBridge.java`, `RendererBridge.cpp`, `NativeLaunchBridge.java`, and the native launch call site in `SJNativeLauncher.cpp`.

## 2. Backend findings

| Backend | Source activation | Key unresolved verification |
|---|---|---|
| GL4ES | Loads `libgl4es_114.so`; configures GLES2/GL4ES environment | Binary ABI, dependency closure, required GL symbols, real game rendering |
| Krypton Wrapper | Loads `libng_gl4es.so`; configures GLES3-compatible wrapper environment | Exact binary provenance, symbols/dependencies, GL profile compatibility and device rendering |
| MobileGlues | Loads `libmobileglues.so`; requires `MG_DIR_PATH`; configures MobileGlues EGL/GLES environment | Required data directory contents, dependency closure, exported EGL/GLES symbols, actual surface/context behavior |
| Kopper/Zink | Checks five named Mesa/shim files, loads Mesa EGL and GL shim, selects Zink | Vulkan loader/driver compatibility, Gallium driver availability, complete dependency closure and actual Vulkan-backed rendering |
| ANGLE | Loads `libEGL_angle.so` and `libGLESv2_angle.so`; selects Vulkan platform | Vulkan availability and fallback behavior, exported symbols/dependencies, actual EGL surface creation and rendering |
| VirGL / Freedreno / Panfrost | Explicitly fail closed with status -30 | OSMesa/Android presentation bridge, driver binaries, dependencies and end-to-end validation |
| Legacy software | Explicitly fails with status -31 | No bundled software GL backend established |

## 3. Cross-cutting findings

1. `RendererBridge.inspect()` only resolves a renderer identifier and logs metadata. It does not inspect binary files, dependencies, symbols, GPU capability, or context creation. A successful inspection must not be presented as renderer availability.
2. `SJNativeLauncher.cpp` calls `activateBackend()` before JVM creation when a renderer is supplied. Activation is therefore on the actual launch path, but its success currently means the configured libraries were found/loaded—not that GLFW created a working context or Minecraft rendered a frame.
3. GL4ES/Krypton and MobileGlues use different EGL/GLES environment arrangements. These values are process-wide and require regression testing when switching renderers in one process.
4. Kopper/Zink checks for `libEGL_mesa.so`, `libgallium_dri.so`, `libglxshim.so`, `libcutils.so`, and `libhardware.so` by filename. File presence alone does not prove that the correct Zink/Gallium driver or all dependencies are available.
5. ANGLE sets `ANGLE_DEFAULT_PLATFORM=vulkan`; no source-level proof was found here that the selected device has a working Vulkan implementation or that ANGLE can initialize its surface path.
6. Renderer handles are retained in process-global variables. Environment settings are reapplied on subsequent activation, but a loaded library handle does not prove a complete renderer reset or safe backend switching.
7. `RendererBridge.java` is explicitly a diagnostics bridge. It exposes inspect/ABI/GPU hint, not a renderer activation API. Actual activation is performed by the native launch route.

## 4. Readiness classification

- **Source activation present:** GL4ES, Krypton, MobileGlues, Kopper/Zink, ANGLE.
- **Source activation intentionally blocked:** VirGL, Freedreno, Panfrost.
- **Not established:** functional legacy software renderer.
- **Build verified:** none upgraded by this source audit.
- **Device verified:** none upgraded by this source audit.

## 5. Required next checks

1. From a clean build, enumerate the extracted native libraries for each ABI and record SHA-256, ELF class/machine, SONAME, and `DT_NEEDED`.
2. For each backend, define the required libraries and required exported symbols; validate them with NDK `llvm-readelf` and `llvm-nm`.
3. Verify Zink's actual Gallium driver selection and Vulkan loader/device path; do not infer it from `libgallium_dri.so` presence.
4. Verify ANGLE's Vulkan platform on supported devices and record a clear unsupported-device diagnostic.
5. Run Gradle/CMake builds for ARM64 and the other supported ABIs; inspect the final APK ZIP entries and compare binary hashes.
6. On real devices, record EGL display/config/context/surface creation, swap success, GL vendor/renderer/version strings, and a Minecraft frame for each backend.
7. Test repeated launches and renderer changes, including failure cleanup, to detect stale process-global handles/environment state.
8. Keep VirGL, Freedreno, and Panfrost disabled until the OSMesa Android presentation bridge and full rendering tests pass.

## 6. Conclusion

The repository has concrete native activation code for five primary renderer paths, but this is not proof that their binaries are compatible or that they render Minecraft successfully. The next safe step is binary/symbol/dependency validation followed by build and device tests. No renderer readiness status is upgraded by this audit.
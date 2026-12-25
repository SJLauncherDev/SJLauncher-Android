# Renderer Native Loading and EGL/OSMesa Lifecycle Audit

**Audit date:** 2026-12-23  
**Audited branch:** `backup`  
**Audited base commit:** `cbceefabd81c4c5a55a81e2c1f6b3f40bdd24c5c`  
**Scope:** Native renderer activation, LWJGL library routing, SJExec EGL provider setup, GLFW OSMesa context/presentation integration, repeated renderer activation, and public-repository readiness.

## Executive status

**NOT READY for a public release or a claim of complete renderer support.**

The source contains real renderer loading and an Android OSMesa presentation patch, but source inspection is not equivalent to a successful native build, runtime context test, or Minecraft rendering test. VirGL is deliberately rejected until its vtest server and host-EGL lifecycle exist. Freedreno and Panfrost remain platform-dependent and unverified.

## Source findings

### 1. Native renderer loading

- `renderer/RendererLoader.cpp` resolves renderer libraries beside `libsjlaunch.so`, checks file readability, configures renderer-specific environment variables, and uses `dlopen(RTLD_NOW | RTLD_GLOBAL)`.
- OSMesa activation validates the GLFW-required exports before publishing the provider handle.
- Renderer activation is serialized with `gRendererActivationMutex`.
- Renderer handles are retained for process lifetime. This avoids unloading a library while GLFW/LWJGL may still hold function pointers, but it means backend switching must not be treated as a full native teardown.
- `gActiveOsMesaHandle` is cleared at the beginning of each activation and set only after a valid OSMesa provider is loaded. A failed activation therefore does not leave a stale OSMesa provider selected.

### 2. LWJGL provider routing

- `SJNativeLauncher.cpp` routes `libGLSJ.so` to the active OSMesa provider when one has been selected; otherwise it routes through SJExec's EGL provider.
- Vulkan requests are routed through SJExec's Vulkan provider.
- This routing is process-global. A new renderer must not be activated while an earlier game still uses its context or native function pointers. The current source should be tested for sequential launch and shutdown before this is considered a supported lifecycle.

### 3. SJExec EGL lifecycle — source fix and native harness added

- EGL cache logic now lives in `sjexec/egl_provider_cache.c` with a small public-to-target header. The Android JNI wrapper supplies the provider-open callback, including namespace-bypass loading.
- Cache entries are keyed by exact path and namespace-bypass mode. The cache serializes lookup and load under one mutex, so concurrent requests cannot create duplicate loader references for the same key.
- The active handle is published only after successful acquisition. A failed provider load leaves the previous active handle selected.
- Provider handles are intentionally retained for process lifetime because LWJGL/GLFW may retain function pointers. No `dlclose` is issued by the cache.
- `tools/native_tests/test_egl_provider_cache.c` is a host-native C harness covering invalid paths, cache reuse, distinct paths, namespace-mode separation, failed-load rollback/retry, and concurrent repeated configuration.
- The GitHub Actions workflow compiles this harness with `-std=c11 -Wall -Wextra -Werror -pthread` and runs it before the Android build.
- **Still required:** successful CI execution, Android NDK compilation for all four ABIs, and device-level EGL/GLFW lifecycle tests. The host harness validates cache behavior, not Android linker namespaces or real EGL contexts.

### 4. OSMesa / GLFW Android surface lifecycle

- `SJPatchGlfwOSMesa.cmake` patches GLFW to select `GLFW_OSMESA_CONTEXT_API` when SJ sets `LIB_MESA_NAME`.
- The presenter acquires a temporary `ANativeWindow` reference while holding `nw_egl_mutex`, releases the mutex before locking/posting the buffer, and releases the temporary reference on both success and lock failure.
- Surface creation and destruction are patched to update the retained native-window pointer under `nw_egl_mutex`.
- Surface destruction marks the surface unavailable before waiting for in-flight surface use and releasing the retained window.
- The OSMesa swap callback copies the OSMesa RGBA buffer to Android's native window.
- **Not yet proven:** framebuffer orientation/format on physical devices, resize behavior, rapid surface recreation, concurrent swap/destroy behavior, and GLFW context teardown on Activity recreation. The CMake patch's exact source-replacement anchors also need to be exercised by a real configure/build.

### 5. VirGL, Freedreno and Panfrost

- VirGL is rejected in both Java and native activation because the vtest server worker, host EGL context, socket lifecycle and swap integration are incomplete.
- Freedreno and Panfrost use the OSMesa path but their actual driver/kernel/userspace compatibility is not established by checking a GPU name.
- A successful OSMesa `dlopen` or symbol check does not prove that a compatible Gallium device can be initialized or that Minecraft can render.

## Required verification before public release

1. Run the new host-native C EGL provider cache harness in CI and preserve its output.
2. Build the native GLFW patch for all four source-supported ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
3. Run renderer ELF dependency-closure checks against the final APK, not only source folders.
4. Test OSMesa context create/current/swap/destroy, window resize, Activity pause/resume, and surface recreation on supported devices.
5. Test repeated sequential launches with GL4ES, ANGLE, MobileGlues and OSMesa backends, confirming that no old renderer provider is selected accidentally.
6. Keep VirGL unavailable until its complete vtest + host-EGL lifecycle has implementation and tests.
7. Record device/GPU/Android version for every successful hardware renderer test. Do not infer universal support from one device.

## Public-repository preparation

The repository metadata currently reports the repository as **private** and its GitHub license field as **unset**. This audit does not change repository visibility.

Before making the repository public:

- Complete the third-party source, binary, runtime, JAR and asset license/source inventory.
- Preserve upstream notices and provide attribution for imported Zalith and renderer payloads.
- Add the approved root GPL-3.0 license only after the third-party inventory is complete; document components whose licenses differ or impose additional conditions.
- Complete the secrets scan and inspect Git history for credentials, signing material, tokens, and private endpoints.
- Review GitHub Actions permissions, release signing secrets, artifact exposure, and workflow trigger behavior.
- Publish a clear support matrix distinguishing implemented, experimental, unsupported and untested renderers.
- Do not claim the launcher or any renderer is production-ready until the required builds and device tests pass.

## Audit conclusion

The EGL provider cache has now been separated from JNI and has a host-native C regression harness, but CI/NDK and physical-device verification remain outstanding. The OSMesa bridge also remains unverified on-device. Keep the repository private and keep VirGL disabled until the remaining build, license and security checks are complete.

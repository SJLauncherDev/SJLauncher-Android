# Android OSMesa context bridge status

This change adds an Android presentation path for the OSMesa contexts used by
the Gallium Freedreno and Panfrost backends.

## Implemented source path

- The native renderer loader selects the ABI-specific OSMesa provider and
  validates the entry points required by the pinned GLFW OSMesa implementation,
  including `OSMesaCreateContextExt` (not merely `OSMesaCreateContext`) and
  `OSMesaGetDepthBuffer`.
- The selected absolute OSMesa path is exported as `LIB_MESA_NAME`.
- The pinned GLFW Android platform patch switches context creation to
  `GLFW_OSMESA_CONTEXT_API` when that provider is selected.
- GLFW's OSMesa loader prefers the selected provider path instead of only
  trying the generic `libOSMesa.so.8` / `libOSMesa.so.6` sonames.
- OSMesa's RGBA framebuffer is presented to the Android `ANativeWindow`.
  The presenter handles RGBA_8888, RGBX_8888 and RGB_565 buffers, row stride,
  scaling, and the OSMesa-to-Android vertical orientation difference.
- Native-window references are retained while a frame is presented, and
  surface create/destroy operations are serialized with that acquisition.
- The LWJGL `libGLSJ.so` hook routes to the selected OSMesa provider instead
  of incorrectly asking SJExec for an EGL handle.
- OSMesa backends no longer require an OpenGL ES version check; they use
  desktop OpenGL through OSMesa.

## VirGL remains intentionally blocked

VirGL is not just an OSMesa framebuffer copy. The Zalith implementation starts
`vtest_main` on a worker thread with a host EGL context and calls
`vtest_swap_buffers` for each frame. SJ's current bridge does not yet own
that server-thread, EGL-context, socket, and teardown lifecycle. The launcher
therefore reports VirGL as unavailable instead of pretending that loading
`libOSMesa_2121.so` is sufficient.

## Not yet proven

This is source-level integration only. No Android build, ABI link, symbol
inspection against the exact packaged APK, or device rendering test has run
for this change. Freedreno and Panfrost still depend on their actual Mesa
driver builds and the device's kernel/vendor graphics stack. A successful
`dlopen` or context creation is not proof that Minecraft renders correctly.

## Required verification after the source work

1. Configure CMake against the pinned GLFW gitlink and confirm the patch applies.
2. Compile all four ABIs: arm64-v8a, armeabi-v7a, x86, and x86_64.
3. Inspect each OSMesa library's exported symbols and DT_NEEDED closure.
4. Test surface resize, pause/resume, surface recreation, and teardown.
5. Run real Minecraft frame tests on a compatible Adreno device for Freedreno
   and a compatible Mali device for Panfrost.
6. Implement the separate VirGL vtest server lifecycle before enabling VirGL.

The APK payload audit now checks the exact GLFW-required context-creation symbol (`OSMesaCreateContextExt`). A generic `OSMesaCreateContext` export alone is insufficient for this GLFW build.

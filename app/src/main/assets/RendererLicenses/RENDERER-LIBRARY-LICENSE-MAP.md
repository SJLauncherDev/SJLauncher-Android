# Renderer native-library source and license map

This file is the conservative, file-by-file redistribution register for the
renderer `.so` names allowed by `app/build.gradle`.

## Source package used by the current build

- Immediate source: official Zalith Launcher 2.9.3 universal APK.
- Download URL: `https://github.com/ZalithLauncher/ZalithLauncher2/releases/download/2.9.3/ZalithLauncher-2.9.3.apk`
- Expected APK SHA-256: `f11724c0d23c81c24c358e8802d178e321b8ee961335058583134296dc01268b`
- Extracted ABI folders: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.
- Build task: `syncZalithRendererLibraries` in `app/build.gradle`.
- The Gradle task computes each extracted file's SHA-256 and writes the
  build-specific inventory to `ZALITH-RENDERER-SOURCE-MANIFEST.md`.

The APK checksum pins the container package only. It does **not** identify
the source commit, build flags, per-file source revision, or license of every
binary inside that APK.

## Per-library register

| Native library filename | Renderer / likely source family | License evidence currently present | Current clearance |
|---|---|---|---|
| `libgl4es_114.so` | GL4ES | `licenses/GL4ES-LICENSE.txt` contains the upstream MIT text. | **Conditional / not fully verified.** Exact binary version, source revision and per-file hash must be matched to the build inventory. |
| `libng_gl4es.so` | NG-GL4ES / Krypton integration | `licenses/KRYPTON-WRAPPER-LICENSE.txt` covers the identified wrapper source. | **Unverified.** The wrapper notice alone does not prove the binary has the same source or license. |
| `libmobileglues.so` | MobileGlues | `licenses/MOBILEGLUES-LICENSE.txt` contains LGPL-2.1. | **Conditional / not fully verified.** Match the binary to its exact source/version and satisfy LGPL source, relinking and notice obligations. |
| `libEGL_mesa.so` | Mesa EGL / Zalith Voxy Android fork | `licenses/MESA-LICENSE.txt`, `licenses/KOPPER-ZINK-LICENSE.txt`, and `licenses/KOPPER-ZINK-THIRD-PARTY-NOTICES.txt` are present. | **Unverified.** Mesa is file/component licensed; identify exact fork commit, patches and SPDX identifiers used to build this binary. Do not assume the base MIT text covers all code. |
| `libgallium_dri.so` | Mesa Gallium / Zalith Voxy Android fork | Same Mesa and Kopper/Zink notices as above. | **Unverified.** Map all included Gallium drivers and third-party code to their individual license notices and source revisions. |
| `libglxshim.so` | Android GLX compatibility shim | No definitive file-specific license/source mapping recorded. | **Unverified — not cleared for redistribution.** |
| `libcutils.so` | Android compatibility dependency / shim | No definitive file-specific license/source mapping recorded. | **Unverified — not cleared for redistribution.** |
| `libhardware.so` | Android hardware compatibility stub or dependency | The Kopper/Zink notice describes a hardware stub in its source package, but no verified binary-to-source hash mapping is recorded. | **Unverified.** Match the exact binary to the stub source and record its license and any Android/AOSP-derived notices. |
| `libEGL_angle.so` | ANGLE EGL | `licenses/ANGLE-LICENSE.txt` contains a BSD-style ANGLE license. | **Conditional / not fully verified.** Record exact ANGLE revision and include the third-party dependency notices for this build. |
| `libGLESv2_angle.so` | ANGLE GLES | Same ANGLE license file. | **Conditional / not fully verified.** Record exact ANGLE revision and include the third-party dependency notices for this build. |
| `libOSMesa_2121.so` | OSMesa / Mesa | Mesa base license and third-party notices are present. | **Unverified.** The filename suffix is not proof of a Mesa version; map the exact source tree, enabled drivers and per-file SPDX data. |
| `libOSMesa_2300d.so` | OSMesa / Mesa | Mesa base license and third-party notices are present. | **Unverified.** Map the exact source tree, enabled drivers and per-file SPDX data. |
| `libOSMesa_8.so` | OSMesa / Mesa | Mesa base license and third-party notices are present. | **Unverified.** Map the exact source tree, enabled drivers and per-file SPDX data. |
| `libshaderconv.so` | Shader conversion helper | No definitive file-specific license/source mapping recorded. | **Unverified — not cleared for redistribution.** |
| `libepoxy_0.so` | libepoxy GL dispatch dependency | No definitive binary-to-source mapping or complete notice recorded in this repository. | **Unverified — not cleared for redistribution.** |
| `libvirgl_test_server.so` | VirGL test server | No definitive file-specific license/source mapping recorded. | **Unverified — not cleared for redistribution.** Also note: the launcher currently disables VirGL activation; packaging this library does not make the backend usable. |
| `libvirglrenderer_1.so` | virglrenderer | No definitive binary-to-source mapping or complete notice recorded in this repository. | **Unverified — not cleared for redistribution.** Also note: the launcher currently disables VirGL activation. |
| `libvulkan_freedreno.so` | Mesa Freedreno / Turnip Vulkan driver | Mesa third-party notice is present, but the exact binary source and component license mapping is not. | **Unverified.** Map the precise Mesa/Freedreno source revision, included components and notices. |
| `libVkLayer_khronos_timeline_semaphore.so` | Khronos Vulkan layer | No exact upstream revision and file-specific license notice recorded. | **Unverified — not cleared for redistribution.** |

## Required build-time evidence

For every ABI and every extracted filename, the generated
`ZALITH-RENDERER-SOURCE-MANIFEST.md` must record:

1. Immediate APK URL, release tag and verified APK SHA-256.
2. ABI and exact native filename.
3. Extracted byte size and SHA-256 of the actual extracted ELF payload.
4. ELF machine / ABI verification.
5. A link to this file's license status row.
6. Exact upstream project, source commit/tag, build recipe and file-level
   SPDX/license identifier when established.
7. All bundled third-party notices and any required corresponding source.

The current Gradle task records items 1–3. Items 4–7 remain follow-up work;
do not mark a library cleared based only on the APK checksum or filename.

## Release rule

**No blanket renderer redistribution clearance is granted by this register.**
A license text for a project, wrapper, or upstream package is not proof that
every binary in the APK is covered by that license. Keep each row marked
unverified until the exact binary-to-source-to-license relationship and all
redistribution obligations are established. Preserve upstream copyright,
license, attribution, patent and warranty notices. For copyleft libraries,
provide the corresponding source and relinking materials where required.

This register is a technical provenance checklist, not legal advice.

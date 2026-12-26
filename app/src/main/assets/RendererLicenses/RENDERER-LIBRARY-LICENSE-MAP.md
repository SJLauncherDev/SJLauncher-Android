> [!CAUTION]
> **Public-distribution status: NOT CLEARED.** This register identifies candidate projects and available license texts; it does not establish that every extracted native library is covered by those licenses. The build currently obtains the payloads from the pinned Zalith Launcher 2.9.3 APK. The APK checksum proves only which APK was used, not the source revision or redistribution rights for each contained library. Do not publish or redistribute the extracted renderer binaries until every ABI/file is matched to its exact source, commit, applicable license and complete notices, and any corresponding-source/relinking obligations are met. Because these payloads are generated into the APK and may be present in tracked/generated repository data, public visibility must be reviewed separately from source-code licensing.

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
| `libng_gl4es.so` | NG-GL4ES / Krypton Wrapper | Upstream [BZLZHH/NG-GL4ES](https://github.com/BZLZHH/NG-GL4ES) identifies GL4ES, gl4es-114-extra and modified NG-GL4ES code as MIT. Its README also lists SPIRV-Cross (Apache-2.0), glslang (various licenses), cJSON (MIT), and code from MobileGlues (LGPL-2.1). `licenses/KRYPTON-WRAPPER-LICENSE.txt` contains the MIT text for the wrapper. | **Mixed-license dependency set; not blanket MIT.** Match the APK binary to an exact NG-GL4ES release/source commit and include the applicable SPIRV-Cross, glslang, cJSON and MobileGlues notices. The upstream README currently identifies release 0.4.5, but that does not establish the version inside Zalith 2.9.3. |
| `libmobileglues.so` | MobileGlues | Upstream [MobileGL-Dev/MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) identifies LGPL-2.1. `licenses/MOBILEGLUES-LICENSE.txt` contains the LGPL-2.1 text. Its README lists SPIRV-Cross (Apache-2.0), glslang (various licenses), cJSON (MIT), FidelityFX-FSR (MIT), Perfetto (Apache-2.0), xxHash (BSD-2-Clause), and flat_hash_map (BSL-1.0). | **Conditional / not fully verified.** Match the binary to its exact source/version and include all applicable third-party notices; satisfy LGPL source, relinking and notice obligations. |
| `libEGL_mesa.so` | Mesa EGL / Kopper Android fork | The bundled `licenses/KOPPER-ZINK-THIRD-PARTY-NOTICES.txt` explicitly attributes this library to the AngelAuraMC / Swung0x48 Mesa fork, branch `25.0-kopper-android`. The [LXK-98/zalith-voxy build guide](https://github.com/LXK-98/zalith-voxy/blob/master/docs/building.md) identifies the fork and its build output `src/egl/libEGL_mesa.so`; the guide says the build is not upstream Mesa. `licenses/MESA-LICENSE.txt` and the Kopper/Zink MIT-scope notice are present, but the latter applies only to listed original files in the plugin repository, not automatically to Mesa binaries. | **Source family and target build recipe corroborated; APK binary still unverified.** The exact Mesa fork URL/commit, extracted binary hash-to-build match, all patches and per-file SPDX identifiers/dependencies are not established. Do not treat generic Mesa MIT text as blanket coverage. |
| `libgallium_dri.so` | Mesa Gallium / Zink/Kopper driver | The bundled Kopper/Zink third-party notice explicitly names this library as built from the AngelAuraMC / Swung0x48 Mesa fork, branch `25.0-kopper-android`. The [LXK-98/zalith-voxy build guide](https://github.com/LXK-98/zalith-voxy/blob/master/docs/building.md) lists `src/gallium/targets/dri/libgallium_dri.so` as the build output, with `-Dgallium-drivers=zink`; it also records a local patch to `zink_screen.c`. | **Source family, intended Gallium driver and build recipe corroborated; APK binary still unverified.** Exact fork URL/commit, hash-to-build match, complete source-file SPDX set, patch provenance and linked third-party notices remain unverified. Do not infer a single MIT license for the whole binary. |
| `libglxshim.so` | GLX entry-point compatibility shim | [zalith-voxy architecture notes](https://github.com/LXK-98/zalith-voxy/blob/master/docs/architecture.md) describe the shim's GL entry-point role. No definitive file-specific license/source mapping for the APK payload is recorded. | **Unverified — not cleared for redistribution.** Identify the exact shim source, commit and license. |
| `libcutils.so` | Android compatibility dependency / shim | No definitive file-specific license/source mapping recorded. | **Unverified — not cleared for redistribution.** |
| `libhardware.so` | Android hardware compatibility stub | The [zalith-voxy LICENSE](https://github.com/LXK-98/zalith-voxy/blob/master/LICENSE) lists `patches/hardware_stub.c` within its MIT-scoped original work; the local Kopper/Zink notice also describes a hardware stub. | **Conditional / not fully verified.** Match the APK binary to that exact source file and commit, then confirm it is not an Android/AOSP-derived binary requiring additional notices. |
| `libEGL_angle.so` | ANGLE EGL | The existing `licenses/ANGLE-LICENSE.txt` matches the current official `google/angle` upstream `LICENSE` text (BSD-style, commonly identified as BSD-3-Clause). ANGLE's `DEPS` and Android build metadata show that the project has separately licensed third-party dependencies; the applicable set depends on the exact build configuration. | **License text verified; binary not cleared.** The Zalith APK payload has not been matched to an ANGLE source revision, build configuration or dependency manifest. Preserve the ANGLE copyright/license/disclaimer and identify every linked third-party component and its required notice before redistribution. |
| `libGLESv2_angle.so` | ANGLE GLES | Same ANGLE upstream license text and dependency caveat as `libEGL_angle.so`. | **License text verified; binary not cleared.** The exact source revision, build configuration, linked dependency set and corresponding notices for the Zalith APK payload remain unverified. |
| `libOSMesa_2121.so` | OSMesa / Mesa software rasterizer | `licenses/MESA-LICENSE.txt` supplies the generic MIT text already in the repository. Official Mesa guidance says the distribution contains components under different licenses, most Mesa code is MIT, and each source file's SPDX identifier plus `licenses/` directory must be checked. The current upstream `mesa/mesa` top-level `LICENSE` is Apache-2.0, but that current-branch file is not evidence for this unversioned APK payload and must not be applied to it without source mapping. | **Unverified — not cleared.** The `_2121` suffix does not prove a Mesa version. Identify the exact source revision, OSMesa implementation files, enabled drivers, patches, linked dependencies and per-file SPDX/notices for this binary. |
| `libOSMesa_2300d.so` | OSMesa / Mesa software rasterizer | Same Mesa licensing evidence as `libOSMesa_2121.so`: generic MIT text is present, while official Mesa guidance requires per-file SPDX review; current upstream top-level Apache-2.0 text cannot be presumed to cover this APK binary. | **Unverified — not cleared.** The `_2300d` suffix is not proof of a release/version. Map the exact binary hash to its source revision, OSMesa files, build options, drivers, patches and all linked third-party notices. |
| `libOSMesa_8.so` | OSMesa / Mesa software rasterizer | Same Mesa licensing evidence as the other OSMesa payloads: generic MIT text is present, but Mesa contains multiple component licenses and current upstream top-level Apache-2.0 text is not automatically applicable to this binary. | **Unverified — not cleared.** The `_8` suffix does not establish source version or license. Map the exact binary hash to the source tree, per-file SPDX identifiers, build options, enabled drivers, patches and transitive notices. |
| `libshaderconv.so` | Shader conversion helper | No definitive file-specific license/source mapping recorded. | **Unverified — not cleared for redistribution.** |
| `libepoxy_0.so` | libepoxy GL dispatch dependency | Upstream `anholt/libepoxy` `COPYING` identifies the project code as MIT and separately identifies generated Khronos XML-derived code under the Khronos permissive license. The exact upstream text is now bundled at `licenses/LIBEPOXY-COPYING.txt`. | **License texts added; binary still unverified.** Match the APK payload to an exact libepoxy source revision/build and inspect whether generated Khronos-derived portions are present; do not treat the project license alone as binary clearance. |
| `libvirgl_test_server.so` | VirGL vtest server (`vtest_server.c`) | `licenses/VIRGLRENDERER-COPYING.txt` contains the PojavLauncherTeam VirGL fork's MIT `COPYING`; the upstream `vtest_server.c` source header independently carries the MIT notice and Red Hat copyright. The reviewed fork's `meson.build` identifies virglrenderer 0.9.0, but this is not evidence of the version in Zalith's APK. | **License text added; binary/source mapping still unverified.** Confirm that the APK payload is built from this source lineage and preserve all Mesa-derived and other third-party notices. VirGL activation is currently disabled; packaging this library does not make the backend usable. |
| `libvirglrenderer_1.so` | virglrenderer shared library | `licenses/VIRGLRENDERER-COPYING.txt` contains the PojavLauncherTeam VirGL fork's MIT `COPYING`; its `meson.build` identifies virglrenderer 0.9.0 and MIT project metadata, while also noting the project is derived from Mesa in many parts. | **License text added; binary/source mapping still unverified.** The APK binary has not been matched to this fork, source commit, version, enabled components or per-file SPDX notices. Preserve Mesa-derived and other third-party notices. VirGL activation is currently disabled. |
| `libvulkan_freedreno.so` | Mesa Freedreno / Turnip Vulkan driver | `licenses/MESA-LICENSE.txt` provides the generic MIT license text already in the repository. Official Mesa licensing guidance says most Mesa code is MIT, but individual files can use other licenses and each source file's SPDX identifier must be checked. Freedreno/Turnip is identified as Mesa's Adreno driver family. | **License evidence recorded; binary mapping remains unverified.** The Zalith APK binary has not been matched to a Mesa commit, enabled components, patches or complete per-file SPDX/third-party notices. The generic MIT text must not be treated as blanket coverage. |
| `libVkLayer_khronos_timeline_semaphore.so` | Khronos Vulkan Extension Layer — `VK_LAYER_KHRONOS_timeline_semaphore` | `licenses/KHRONOS-VULKAN-EXTENSIONLAYER-APACHE-2.0.txt` contains the upstream Apache-2.0 text. The official `KhronosGroup/Vulkan-ExtensionLayer` README identifies this layer and `layers/timeline_semaphore.c`; that source file carries Intel Corporation's 2019 Apache-2.0 header. | **License evidence recorded; binary mapping remains unverified.** The Zalith APK `.so` has not been matched to an upstream commit/build or its full dependency set. |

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


## OSMesa license review notes

The official [Mesa license guide](https://docs.mesa3d.org/license.html) states that Mesa is composed of components with different copyrights and licenses: most code is MIT, but individual files may carry their own licenses, and source-file SPDX identifiers should be consulted. The current upstream [`mesa/mesa` top-level LICENSE](https://github.com/mesa/mesa/blob/main/LICENSE) is Apache-2.0; this is a current-branch reference only, not proof of the license of the older/unidentified source used to build the Zalith APK OSMesa libraries. The repository's generic `licenses/MESA-LICENSE.txt` remains available, but no additional license text is added for these three binaries until their exact source revision and file-level license set are established. Do not infer versions from `_2121`, `_2300d`, or `_8` filename suffixes.


## Mesa EGL / Gallium (Kopper Zink) review notes

The bundled `licenses/KOPPER-ZINK-THIRD-PARTY-NOTICES.txt` gives a more specific provenance lead than the generic Mesa row: it says `libEGL_mesa.so` and `libgallium_dri.so` are built from the AngelAuraMC / Swung0x48 Mesa fork, branch `25.0-kopper-android`, and notes a local `zink_screen.c` patch plus `$ORIGIN` RUNPATH modification. The [LXK-98/zalith-voxy README](https://github.com/LXK-98/zalith-voxy) describes the plugin and names both libraries; its [build guide](https://github.com/LXK-98/zalith-voxy/blob/master/docs/building.md) records the fork branch and exact Meson/Ninja output targets. This corroborates the claimed source family and build recipe, but does not identify the exact fork repository commit or prove that the native files in the Zalith 2.9.3 APK are byte-for-byte outputs of that build. Mesa licensing remains file-specific; retain the MIT notice where applicable and collect every source file's SPDX identifier and all third-party notices before clearing redistribution. No new license text is added in this batch because the applicable source revision and file-level license set remain unconfirmed.

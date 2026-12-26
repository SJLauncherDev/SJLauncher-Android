> [!CAUTION]
> **Repository-publication gate: NOT CLEARED.** This repository contains tracked third-party JAR, native-library and runtime archive payloads in addition to source code. Switching repository visibility to Public would expose those files immediately. A candidate upstream license or a pinned source APK/commit is not proof of redistribution permission. Renderer and JRE payloads remain blocked as documented in their file-by-file maps; keep the repository private until each payload is cleared or removed from public distribution and the remaining third-party inventory is resolved.

# Third-Party Licenses and Notices

SJ Launcher includes, integrates with, or may package components developed
by other projects. Those components are **not automatically relicensed**
under the repository's GPL-3.0 license. Each component remains subject to
its own license, notices, and redistribution conditions.

## Project license

- SJ Launcher project source: GNU General Public License v3.0
- Full license text: [LICENSE](LICENSE)

## Component inventory

The following is an initial tracking register, not a completed legal or
redistribution audit. Do not assume a component is cleared for
redistribution merely because it is listed here.

**Status label:** `License Verified` means the identified source component's license/notice text and stated source evidence have been checked and recorded. It does **not** mean an imported APK/JAR/`.so` binary has been matched to that source, nor does it grant redistribution clearance. Binary provenance, complete dependency notices, and any source/relink obligations remain separate checks.

| Component / project | Intended role | License / status |
|---|---|---|
| Zalith Launcher 2 | Launcher code and imported components/runtime source | Upstream GPL-3.0 license text is present at the repository root (`LICENSE`). Its GPLv3 §7 additional terms are now reproduced for compliance reference at `app/src/main/assets/licenses/ZALITH-LAUNCHER-2-ADDITIONAL-TERMS.md`, sourced from the [upstream English README](https://github.com/ZalithLauncher/ZalithLauncher2/blob/main/README_EN_US.md). Modified distributions must use a reasonably distinct name/version, must not use “ZalithLauncher”, “ZL”, or a confusingly similar name, must identify themselves as an “Unofficial Modified Version” on the startup screen or main interface, and must retain upstream copyright notices. The upstream User Agreement and Privacy Policy are proprietary and must not be bundled, copied, or imitated. The current Components and Runtime manifests record the immutable source commit `8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f`. This establishes the immediate import snapshot only; it does not prove that every imported JAR, native library, runtime archive, or other payload is covered by GPL-3.0. Preserve upstream notices and verify each file's own license and source obligations before redistribution. |
| Starling / Horizon Android Java integration | NativeActivity host, Android/JNI callbacks, storage, keyboard and input bridge | Vendored Java sources under `app/src/main/java/io/github/juanluci/starling/` (including `StarlingActivity.java`, `LauncherActivity.java`, `DiagnosticsActivity.java` and related classes) first appear in SJ's initial upload commit `763b6cf2cd109c7805f4ca823059578501ee480f` (2026-12-06). The imported `StarlingActivity.java` is modified and is not byte-identical to the current upstream file; the exact donor commit and per-file provenance are not recorded, so the applicable historical license is **unverified**. Current Starling's license says code already present at commit `97dd36553a67cbd7af3038603464f7725b9efaa0` remains under MIT, while later additions are under PolyForm Shield 1.0.0 with Starling Additional Terms 1.0. Do not apply the current license retroactively or assume the SJ copies qualify for MIT without matching them to the historical source. The tracked asset license folder contains a Horizon logo notice but no full MIT-Horizon text. Resolve source lineage and preserve the exact applicable license/NOTICE before redistribution. Separately, current Starling's Sunrise build uses `libsunrise_android.so`, while SJ's activity and manifest still request `libhorizon_android.so`; the native integration is therefore not yet Sunrise-compatible. [Starling source and license](https://github.com/starling-client/starling) · [Horizon Android source](https://github.com/GoyDevv/Horizon-Android). |
| Zalith Launcher 2 wardrobe PNG images (16 files) | Imported slim and wide Minecraft player-skin image assets under `app/src/main/assets/wardrobe/` | The upstream Zalith Launcher 2 README identifies the project code as GPL-3.0, but no separate asset-level license, copyright header, creator attribution or redistribution permission was found for the wardrobe PNG directory. The GPL project statement is not treated as proof that these individual images are GPL-3.0. The audit status is recorded in `app/src/main/assets/wardrobe/WARDROBE-ASSET-LICENSE-STATUS.md`. | **Pending — not License Verified; redistribution clearance is not established.** Confirm the image rightsholder and explicit license/permission before public release, or replace with independently created/clearly licensed assets. |
| Zalith renderer binary bundle (GL4ES, NG-GL4ES/Krypton, MobileGlues, Kopper/Zink/Mesa, ANGLE, OSMesa, VirGL, Freedreno and related native dependencies) | Native renderer libraries extracted into `app/src/main/jniLibs/<ABI>/` during Gradle build | **Immediate package source is pinned, per-file license clearance is not.** `app/build.gradle` downloads the official ZalithLauncher2 2.9.3 universal APK and verifies SHA-256 `f11724c0d23c81c24c358e8802d178e321b8ee961335058583134296dc01268b`. The tracked file-by-file register is `app/src/main/assets/RendererLicenses/RENDERER-LIBRARY-LICENSE-MAP.md`; it identifies the current license evidence and explicitly marks unresolved binary/source mappings as unverified. The generated `ZALITH-RENDERER-SOURCE-MANIFEST.md` records each extracted ABI, filename, size and SHA-256, and links to the license map. An APK checksum and extracted-file hash establish package/payload identity only; they do not prove each binary's source revision, license, or redistribution permission. Exact upstream commit/build recipe, file-level SPDX mapping and complete transitive notices remain release blockers. Do not redistribute any renderer library marked unverified. [Zalith 2.9.3 release](https://github.com/ZalithLauncher/ZalithLauncher2/releases/tag/2.9.3) · [Zalith source and component inventory](https://github.com/ZalithLauncher/ZalithLauncher2/blob/main/README_EN_US.md).
| GL4ES | OpenGL compatibility renderer | Upstream project identifies MIT licensing and the corresponding license text is present at `app/src/main/assets/licenses/GL4ES-LICENSE.txt`. The current native payload is imported from the pinned ZalithLauncher2 2.9.3 universal APK described above; exact GL4ES binary revision within that APK and its per-file SHA-256 are not yet independently mapped. |
| MobileGlues | Renderer | **LGPL-2.1 license text is present** at `app/src/main/assets/licenses/MOBILEGLUES-LICENSE.txt`. Exact binary/source mapping and applicable LGPL source/relink obligations remain to be verified. |
| Perfetto (optional MobileGlues profiling submodule) | Google Perfetto tracing SDK | MobileGlues commit `e341beb88fea57e9e4153d36efa0ba1333f77dc0` pins `3rdparty/perfetto` to `40b529923598b739b2892a536a7692eedbed5685`. CMake has `PROFILING OFF`; Perfetto static target creation and linking are guarded by `if (PROFILING)`, so it is not built in this reviewed default configuration. Apache-2.0 text is retained at `app/src/main/assets/licenses/PERFETTO-APACHE-2.0-LICENSE.txt` for source-tree completeness. | **Submodule and license verified; not a compiled dependency in this default build.** If profiling is enabled in another build, retain Apache-2.0 notice and re-audit its build integration. No evidence this component is in the Zalith APK `.so`. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| xxHash submodule (MobileGlues) | Stephan Brumme xxHash header library | `.gitmodules` points `MobileGlues-cpp/3rdparty/xxhash` to `stbrumme/xxhash`, commit `c2866db364b6ea3a11933e62235ddc166ba18565`. The exact pinned commit contains `LICENSE` (blob `bcfb5d47b342db4ee87034aae326cf428090fa41`), MIT, Copyright 2018 Stephan Brumme; text is bundled at `app/src/main/assets/licenses/STBRUMME-XXHASH-MIT-LICENSE.txt`. CMake only adds the folder as an include directory; no xxHash source is listed in the target's source list and direct API use was not established. | **Pinned license verified; active use/compiled inclusion not established.** Preserve MIT notice for the submodule source. APK binary provenance remains unverified. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| Khronos SPIR-V CMake metadata (active glslang dependency) | Khronos Group SPIR-V CMake source metadata | The active pinned glslang submodule `f5f664dee8146676b04a332a7233959fc3ce9681` contains `SPIRV/CMakeLists.txt` with a Khronos Group BSD-3-Clause notice, Copyright 2020; MobileGlues adds `3rdparty/glslang`, so this CMake metadata participates in the active build. The local copy `MobileGlues-cpp/include/SPIRV/CMakeLists.txt` carries the same notice. Exact notice is preserved at `app/src/main/assets/licenses/KHRONOS-SPIRV-BSD-3-CLAUSE.txt`. | **Active build metadata and license notice verified.** Preserve the BSD-3-Clause notice in distribution notices; final `.so` build provenance still needs verification. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| SPIR-V C interface helper (active glslang dependency) | Viktor Latypov SPIR-V C interface implementation | The pinned active glslang submodule `f5f664dee8146676b04a332a7233959fc3ce9681` contains `SPIRV/CInterface/spirv_c_interface.cpp` with BSD-2-Clause, Copyright 2019 Viktor Latypov. Its `SPIRV/CMakeLists.txt` lists this file in `SPIRV_SOURCES`; MobileGlues top-level CMake adds `3rdparty/glslang`. The same source is also vendored at `MobileGlues-cpp/include/SPIRV/CInterface/spirv_c_interface.cpp`. Exact notice is preserved at `app/src/main/assets/licenses/SPIRV-C-INTERFACE-BSD-2-CLAUSE.txt`. | **Active source and build inclusion verified for the reviewed configuration.** Preserve the BSD-2-Clause notice in binary notices. The final renderer `.so` still needs exact build provenance mapping. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| flat_hash_map (MobileGlues submodule) | Malte Skarupke flat hash map header library, MobileGL-Dev fork | MobileGlues pins `include/ska` to `MobileGL-Dev/flat_hash_map` commit `21c1cec95abee1beef827e4a7c95f692875d9594`; `FSR1.cpp` includes `<ska/flat_hash_map.hpp>`. Exact Boost Software License 1.0 text is bundled at `app/src/main/assets/licenses/FLAT-HASH-MAP-BOOST-1.0-LICENSE.txt`. | **Pinned source and license recorded; APK binary remains unverified.** Preserve Boost-1.0 notice; match the packaged `libmobileglues.so` to the source build before redistribution. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| khash.h (vendored MobileGlues header) | Attractive Chaos khash hash-table header | Present at `MobileGlues-cpp/include/khash.h` in MobileGlues commit `e341beb88fea57e9e4153d36efa0ba1333f77dc0`; header carries MIT notice, Copyright 2008, 2009, 2011 Attractive Chaos. Exact notice added at `app/src/main/assets/licenses/KHASH-MIT-LICENSE.txt`. Current `includes.h` comments that khash was an older alternative; no active use/compilation established. | **Vendored header notice added; not identified as a linked dependency.** Preserve the header's MIT notice if distributing the source tree. Do not infer that khash is part of the packaged `.so`. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| Khronos Vulkan headers (vendored MobileGlues headers) | Khronos Vulkan API header set | `MobileGlues-cpp/include/vulkan/vulkan_core.h`, `vulkan.h`, and `vk_platform.h` carry Khronos copyright and `SPDX-License-Identifier: Apache-2.0 OR MIT`. Apache-2.0 text is already present in `app/src/main/assets/licenses/JNA-APACHE-2.0.txt`; Khronos MIT text added at `app/src/main/assets/licenses/KHRONOS-HEADERS-MIT-LICENSE.txt`. | **Header SPDX and notice recorded; active target use not established.** Preserve both license alternatives and Khronos copyright; do not claim headers are linked into `libmobileglues.so` without build evidence. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| Khronos OpenGL Registry headers (vendored MobileGlues headers) | Khronos generated OpenGL API headers | `MobileGlues-cpp/gl/glcorearb.h` and `glext.h` carry Khronos Group Copyright 2013-2020 and `SPDX-License-Identifier: MIT`; license text added at `app/src/main/assets/licenses/KHRONOS-HEADERS-MIT-LICENSE.txt`. | **Header SPDX and notice recorded; active target use not established.** Preserve Khronos copyright and MIT terms; no APK binary mapping established. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| Khronos khrplatform.h (vendored MobileGlues header) | Khronos platform-specific types and definitions | `khrplatform.h` carries Khronos Group Copyright 2008-2018 and a distinct permissive license notice in the header. Exact notice text added at `app/src/main/assets/licenses/KHRONOS-KHRPLATFORM-LICENSE.txt`. | **Header notice preserved; active target use not established.** Retain the original Khronos notice; do not relabel it as Apache-2.0 or generic MIT. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| Mesa gl.h (vendored MobileGlues header) | Mesa OpenGL API header | `MobileGlues-cpp/gl/gl.h` carries Brian Paul Copyright 1999-2006 and VMware Copyright 2009, with MIT permission text. Existing `app/src/main/assets/licenses/KOPPER-ZINK-THIRD-PARTY-NOTICES.txt` includes the Mesa MIT notice; preserve the exact file-level copyright attribution. | **MIT header notice identified; active target use not established.** Keep Brian Paul and VMware attributions; no APK binary mapping established. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| FidelityFX FSR shader code (embedded in MobileGlues) | AMD FidelityFX FSR1 shader portability / EASU / RCAS GLSL source embedded in `FSRShaderSource.h` | MobileGlues commit `e341beb88fea57e9e4153d36efa0ba1333f77dc0` includes `MobileGlues-cpp/gl/FSR1/FSRShaderSource.h`; `FSR1.cpp` is compiled into the shared target. The shader source carries AMD Copyright 2021 MIT notice and a separate Michal Drobot 2014 MIT attribution for Float Approximations concepts. AMD's upstream `license.txt` and the Drobot MIT attribution/permission are preserved in `app/src/main/assets/licenses/FIDELITYFX-FSR-MIT-LICENSE.txt`. The surrounding MobileGlues FSR1 implementation files carry MobileGL-Dev LGPL-2.1-only headers; retain that license separately. | **Source and notices identified; APK binary remains unverified.** No proof that Zalith APK `libmobileglues.so` was built from this MobileGlues commit. Match ELF hash/build source before claiming redistribution clearance; preserve both MIT attributions plus MobileGlues LGPL-2.1-only and all other linked dependency notices. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| cJSON (vendored MobileGlues source) | JSON parser compiled into `libmobileglues.so` | MobileGlues commit `e341beb88fea57e9e4153d36efa0ba1333f77dc0` contains `MobileGlues-cpp/config/cJSON.c` and `cJSON.h`; its CMake explicitly compiles `config/cJSON.c` into the shared library. Both files carry `Copyright (c) 2009-2017 Dave Gamble and cJSON contributors` and the MIT notice. The upstream cJSON MIT license text is bundled at `app/src/main/assets/licenses/CJSON-MIT-LICENSE.txt`. The vendored snapshot does not identify a cJSON release or standalone upstream commit; do not guess a version. | **MIT source notice recorded; APK binary remains unverified.** No proof that Zalith APK `libmobileglues.so` was built from this MobileGlues commit. Match the ELF hash and source/build revision before claiming binary provenance; preserve the MIT notice alongside MobileGlues LGPL-2.1 obligations and other third-party notices. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| SPIRV-Cross (statically linked dependency of MobileGlues) | Khronos SPIR-V cross-compiler C API / GLSL backend, linked into `libmobileglues.so` in reviewed MobileGlues source | MobileGlues commit `e341beb88fea57e9e4153d36efa0ba1333f77dc0` pins KhronosGroup/SPIRV-Cross commit `a0fba56c34a6700f1724bf9b751da5b488a3775c` (CMake version 0.68.0). Top-level CMake enables static build, C API and GLSL; disables HLSL, MSL, C++ API, reflection, util and CLI. Upstream CMake compiles `spirv_cross.cpp`, `spirv_parser.cpp`, `spirv_cfg.cpp`, `spirv_cross_c.cpp`, and `spirv_glsl.cpp` into static core/GLSL/C API targets linked into MobileGlues. Active source headers use `SPDX-License-Identifier: Apache-2.0 OR MIT`; exact Apache-2.0 text is bundled at `app/src/main/assets/licenses/SPIRV-CROSS-APACHE-2.0.txt` (valid upstream license option). | **Pinned source, enabled build features and license option verified.** Preserve Apache-2.0 notice (or comply with MIT option) and MobileGlues LGPL-2.1 obligations. Final Zalith APK `libmobileglues.so` still not matched to this source build; no standalone `libspirv-cross-c-shared.so` is established. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| glslang (statically linked dependency of MobileGlues; also listed by NG-GL4ES) | Khronos GLSL front-end and SPIR-V code generation | MobileGlues commit `e341beb88fea57e9e4153d36efa0ba1333f77dc0` pins KhronosGroup/glslang commit `f5f664dee8146676b04a332a7233959fc3ce9681`, adds the submodule and links `glslang::glslang` into `libmobileglues.so`. Reviewed Android settings disable HLSL, external dependencies, CLI binaries and SPIRV-Tools optimization. The exact upstream `LICENSE.txt` is bundled at `app/src/main/assets/licenses/GLSLANG-VARIOUS-LICENSES.txt`. File-level audit of active CMake sources found: (1) `glslang/CInterface/glslang_c_interface.cpp` is in `GLSLANG_SOURCES` and carries BSD-2-Clause, Copyright 2019 Viktor Latypov; the existing exact BSD-2-Clause notice at `app/src/main/assets/licenses/SPIRV-C-INTERFACE-BSD-2-CLAUSE.txt` covers the same license terms and Viktor notice. (2) `MachineIndependent/glslang_tab.cpp` is in `MACHINEINDEPENDENT_SOURCES`; it is generated by GNU Bison 3.8.2 and carries GPL-3.0 with Bison Exception 2.2, already reproduced in `GLSLANG-VARIOUS-LICENSES.txt`. (3) Active SPIR-V sources carry Khronos/LunarG/Google/Arm/AMD BSD-style notices; the existing glslang license bundle includes the relevant BSD-3-Clause terms. (4) `SPIRV/GLSL.std.450.h` and the active `GLSL.ext.*` headers carry Khronos permissive MIT-style notices; the bundle includes the Khronos MIT text. The active preprocessor source set also includes `MachineIndependent/preprocessor/Pp.cpp`, `PpAtom.cpp`, `PpContext.cpp`, `PpScanner.cpp`, `PpTokens.cpp` and associated headers. Khronos' file-level licensing metadata identifies these preprocessor files with NVIDIA Corporation's `AML-glslang` additional terms; upstream `LICENSE.txt` explicitly says the preprocessor carries the core glslang licenses plus the NVIDIA terms. The full NVIDIA notice is already present in the bundled `GLSLANG-VARIOUS-LICENSES.txt` under its preprocessor section, so no duplicate license file is needed. Preserve that complete notice alongside the BSD-3-Clause and other applicable core notices. HLSL-only sources and disabled optional dependencies are excluded from this reviewed Android configuration. | **Pinned source, active source inclusion and relevant notice families verified.** Preserve BSD-2-Clause, BSD-3-Clause, Khronos MIT, and GPL-3.0 WITH Bison-exception-2.2 notices as applicable. Final Zalith APK renderer `.so` still needs exact source/build provenance mapping; this audit does not establish the binary's lineage. **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| ANGLE (`libEGL_angle.so`, `libGLESv2_angle.so`) | Graphics translation layer | The existing `app/src/main/assets/licenses/ANGLE-LICENSE.txt` matches the current official `google/angle` upstream `LICENSE` text (BSD-style, commonly identified as BSD-3-Clause). ANGLE's upstream `DEPS` and Android build metadata demonstrate that third-party dependencies have separate license/notice files; the precise dependency set depends on the build configuration. The Zalith APK binaries have not been matched to an ANGLE revision or dependency manifest, so preserve the ANGLE notice and do not treat the project license alone as binary redistribution clearance. |
| RANGLE | ANGLE packaging / automation | `RANGLE-LICENSE.txt` states MIT applies to packaging/automation only; it does **not** replace ANGLE's own BSD-style license or third-party notices. |
| Kopper / Zink / Mesa and Android compatibility libraries | Mesa EGL/Gallium/Zink renderer and associated Android shims | `KOPPER-ZINK-LICENSE.txt` identifies MIT scope only for specified original files in the LXK-98/zalith-voxy plugin repository; it excludes the Zalith-derived GPL-3.0-or-later patch and Minecraft screenshots and does not relicense Mesa. `KOPPER-ZINK-THIRD-PARTY-NOTICES.txt` attributes `libEGL_mesa.so` and `libgallium_dri.so` to the AngelAuraMC / Swung0x48 Mesa fork, branch `25.0-kopper-android`. The [launcher-internals investigation](https://github.com/LXK-98/zalith-voxy/blob/8137ad5638771aee8bb9fde0650f842fd892ecd7/docs/launcher-internals.md) identifies `libglxshim.so` and `libcutils.so` as contents of the Zalith `kopper-zink-release.aar` (`org.angelauramc.mesa_zink_kopper`) and says the AAR contains Mesa 23.0.4 libraries; `libcutils.so` is described as copied from that AAR, but its underlying source/license is not identified. The upstream [LICENSE](https://github.com/LXK-98/zalith-voxy/blob/master/LICENSE) explicitly places `patches/hardware_stub.c` in its MIT-scoped original work, and the third-party notice says `libhardware.so` is built from that stub, not Mesa code. These findings improve immediate provenance, but exact AAR/stub build hashes, file-level SPDX/license mapping and correspondence to the Zalith APK binaries remain unverified. Do not treat any of these native binaries as cleared for redistribution. |
| MobileGlues shader conversion helper (`libshaderconv.so`) | Modified GlslOptimizerV2 shader optimizer/converter | The [MobileGlues-Fixed third-party list](https://github.com/Witch-Launcher/MobileGlues-Fixed/blob/main/README.md) identifies GlslOptimizerV2 by aiekick as Apache-2.0. Its exact upstream license is bundled at `app/src/main/assets/licenses/GLSLOPTIMIZERV2-APACHE-2.0.txt`. The [upstream GlslOptimizerV2 README](https://github.com/aiekick/GlslOptimizerV2) says the project is based on Mesa3D and `glsl-optimizer`, and lists other dependencies. MobileGlues V1.3.3 release notes state that the modified GlslOptimizerV2-based `libshaderconv` was removed in favor of glslang + SPIRV-Cross. | **Component-level Apache-2.0 evidence added; binary not cleared.** Exact packaged `.so` version/hash and source integration are unverified; Mesa and `glsl-optimizer` derived code plus the actual linked dependency/notice set must be audited separately. Do not apply Apache-2.0 to the entire binary without source-level proof. |
| Mesa / OSMesa / Freedreno / Turnip | Mesa graphics stack, OSMesa software rasterizer and Adreno Vulkan driver | `app/src/main/assets/licenses/MESA-LICENSE.txt` provides generic MIT license text. Official Mesa guidance says the distribution contains components with different licenses, most code is MIT, and individual source-file SPDX identifiers plus the `licenses/` directory govern. The current upstream `mesa/mesa` top-level `LICENSE` is Apache-2.0, but this current-branch notice cannot be presumed to cover the unversioned Zalith APK payloads. The three OSMesa binaries (`libOSMesa_2121.so`, `libOSMesa_2300d.so`, `libOSMesa_8.so`) and `libvulkan_freedreno.so` are not mapped to exact Mesa commits, enabled components, per-file SPDX data or complete notices; no blanket MIT/Apache clearance is claimed. [Mesa license guidance](https://docs.mesa3d.org/license.html) · [Mesa current top-level LICENSE](https://github.com/mesa/mesa/blob/main/LICENSE) · [Freedreno/Turnip overview](https://docs.mesa3d.org/drivers/freedreno.html). |
| VirGL renderer / vtest server | Virtual OpenGL renderer and test transport server | `app/src/main/assets/licenses/VIRGLRENDERER-COPYING.txt` now contains the MIT `COPYING` text from the PojavLauncherTeam/virglrenderer fork. Its `vtest/vtest_server.c` header confirms MIT notice and Red Hat copyright; the fork's Meson metadata declares virglrenderer 0.9.0 and MIT project licensing while noting Mesa-derived code. This is license-text evidence only: the two Zalith APK `.so` binaries are not yet mapped to that source revision/version, and Mesa-derived/per-file third-party notices still need review. Keep both native binaries **unverified and not cleared for redistribution**. VirGL activation remains disabled in SJ Launcher. [Virglrenderer source mirror](https://github.com/PojavLauncherTeam/virglrenderer). |
| Khronos Vulkan Extension Layer — timeline semaphore | `libVkLayer_khronos_timeline_semaphore.so` | `app/src/main/assets/licenses/KHRONOS-VULKAN-EXTENSIONLAYER-APACHE-2.0.txt` contains the upstream Apache-2.0 text. The official `KhronosGroup/Vulkan-ExtensionLayer` README maps `VK_LAYER_KHRONOS_timeline_semaphore` to `layers/timeline_semaphore.c`, whose source header carries Intel Corporation's 2019 Apache-2.0 notice. The binary in the Zalith APK is not yet matched to an upstream source commit/build or complete dependency set; keep binary redistribution unverified. [Upstream source](https://github.com/KhronosGroup/Vulkan-ExtensionLayer). |
| Krypton Wrapper | Renderer integration | **MIT license text is present** at `app/src/main/assets/licenses/KRYPTON-WRAPPER-LICENSE.txt`. Exact upstream revision and binary mapping remain to be verified. |
| Mojo AWT / Forge installer | Installer integration | `forge_installer/UPSTREAM_NOTICE.md` identifies MojoLauncher and LGPL-3.0 for the adapted installer flow. Both GPL-3.0 and LGPL-3.0 Mojo AWT license texts are present under renderer notices; exact file-to-license scope must be reconciled before redistribution. |
| Zalith Launcher 2 imported components | Launcher components / runtime payloads | GPL-3.0 upstream license text is bundled. Component and runtime manifests contain file hashes, but record the exact imported upstream commit and map each JAR/native/runtime archive to its own license before release. |
| Fold Craft Launcher (FCL) default controller layout | Original FCL touch-control preset copied to `app/src/main/assets/Controls/FCL_controls.json` from `FCL/src/main/assets/controllers/00000000.json` at upstream `FCL-Team/FoldCraftLauncher` `main` (reviewed HEAD `b39b64cbad0b07b91aad204378d80b35c1014edc`). The source JSON identifies controller `Default`, version `1.2.1`, controller schema version `21`, author `Tungsten`; it defines FCL-specific button styles, direction styles, view groups and press/long-press/click/double-click key events. The upstream repository root license is GPL-3.0, matching the full project license already present at SJ's root `LICENSE`. Preserve FCL attribution and GPL-3.0 terms. This is a standalone FCL-format preset only; it is not a Zalith/Mojo layout and requires an FCL-specific parser/runtime adapter before it can be used by SJ controls. Source file Git blob `9a91118cd6e904b3e80c6df0dc1624b80e158cd1`; copied file is intended to remain byte-identical. | **Source and license evidence recorded; runtime compatibility/integration not yet implemented.** |
| Zalith Log4j configuration files | Logging configuration for Java 8-era and newer Minecraft runtime versions | `app/src/main/assets/Components/log4j-1.12.xml` and `log4j-1.7.xml` are byte-identical to the corresponding files at `ZalithLauncher/src/main/assets/components/` in the imported upstream source commit `8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f`. The upstream Git blob IDs match the SJ Launcher asset blob IDs exactly (`0e496541cd83e74bfa391fe62a4bd0d61a519f6d` and `b91f17ee9af71c9c47ca2f360ae5dd5e0a4aedde`). These are configuration XML files, not Log4j library binaries; no separate third-party library license was identified for the files themselves. Preserve the upstream project GPL-3.0 license and notices when distributing the imported project files. [Upstream 1.12 configuration](https://github.com/SJLauncherDev/ZalithLauncher2/blob/8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f/ZalithLauncher/src/main/assets/components/log4j-1.12.xml) · [Upstream 1.7 configuration](https://github.com/SJLauncherDev/ZalithLauncher2/blob/8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f/ZalithLauncher/src/main/assets/components/log4j-1.7.xml). |
| LWJGL | Java native/game library | Upstream LWJGL 3.3.3 and 3.4.1 tags both contain the same BSD-3-Clause license text; the full upstream notice is now bundled at `app/src/main/assets/licenses/LWJGL-LICENSE.txt`. The Components manifest lists modules from both versions. Exact module-JAR artifact/checksum mapping remains pending, and merged/modified modules must be checked for separately licensed code and notices; this entry does not cover unrelated native libraries. Source/license: [LWJGL 3.3.3 LICENSE](https://github.com/LWJGL/lwjgl3/blob/3.3.3/LICENSE.md) · [LWJGL 3.4.1 LICENSE](https://github.com/LWJGL/lwjgl3/blob/3.4.1/LICENSE.md). **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| JNA (Java Native Access) | JNI bridge used by the runtime | Upstream JNA 5.19.1 `LICENSE` declares `Apache-2.0 OR LGPL-2.1-or-later`; SJ selects Apache-2.0 and bundles the upstream license statement plus full Apache 2.0 text at `app/src/main/assets/licenses/JNA-LICENSE.txt` and `JNA-APACHE-2.0.txt`. The Runtime license map lists all 28 `libjnidispatch.so` payloads across versions 5.13.0–5.19.1 and four Android ABIs. Exact binary-to-release/source mapping remains unverified; 5.17.0, 5.18.0 and 5.19.1 hashes are identical per ABI. Do not treat version-directory labels as proof of distinct builds. [JNA source](https://github.com/java-native-access/jna) · [JNA 5.19.1 LICENSE](https://github.com/java-native-access/jna/blob/5.19.1/LICENSE). |
| Caciocavallo (Java 8-era) | AWT / Java2D compatibility | Upstream `PojavLauncherTeam/caciocavallo` `LICENSE` identifies GPL-2.0 with its included Classpath Exception (the exception text is part of the same upstream license file). The exact upstream license is bundled at `app/src/main/assets/licenses/CACIOCAVALLO-GPL-2.0-ONLY-WITH-CLASSPATH-EXCEPTION.txt`. The Components manifest lists `cacio-androidnw-1.10-SNAPSHOT.jar` and `cacio-shared-1.10-SNAPSHOT.jar`; exact source commit/build mapping and per-JAR integrity checks remain pending. `ResConfHack.jar` is tracked separately below. [Upstream source and LICENSE](https://github.com/PojavLauncherTeam/caciocavallo). **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| HMCLTransformerDiscoveryService | Minecraft transformer discovery service bundled from the HMCL upstream component tree. HMCL's upstream repository provides a GPL-3.0 `LICENSE`, and the same full GPL-3.0 text is already present as the SJ Launcher root `LICENSE`; no duplicate license file is needed. The imported JAR is `app/src/main/assets/Components/launcher/HMCLTransformerDiscoveryService-1.0.jar` (2,243 bytes; imported Git blob `3ea51be50926e0b72ac87e7c8e73086edbbd6f04`). The upstream source module is `minecraft/libraries/HMCLTransformerDiscoveryService`; exact source revision/build-to-JAR identity and any bundled dependency scope still need verification. Do not treat the license match alone as binary provenance clearance. [HMCL source module](https://github.com/HMCL-dev/HMCL/tree/main/minecraft/libraries/HMCLTransformerDiscoveryService) · [HMCL GPL-3.0 license](https://github.com/HMCL-dev/HMCL/blob/main/LICENSE). |
| MioLibPatcher | Java agent that patches Minecraft/mod bytecode for Android compatibility | Upstream source is `AngelAuraMC/MioLibPatcher` (fork of `ShirosakiMio/MioLibPatcher`). Its current public repository has no `LICENSE` file and GitHub reports no detected repository license. Its README and Gradle build script say the output is a fat JAR and the build embeds runtime dependencies; the build declares `org.javassist:javassist:3.29.2-GA`. Javassist 3.29.2-GA is offered under MPL-1.1, LGPL-2.1-or-later, or Apache-2.0, but that does not license MioLibPatcher's own code. SJ's imported file is `app/src/main/assets/Components/launcher/MioLibPatcher.jar` (manifest SHA-256 `657eb9c42edb014ec85648406a100a903e34eff45e834d4eb42e72c59ab3f55d`). Exact upstream source revision/build-to-JAR identity and embedded dependency contents are not verified. **Unverified; not cleared for redistribution.** [Upstream source](https://github.com/AngelAuraMC/MioLibPatcher) · [build script](https://github.com/AngelAuraMC/MioLibPatcher/blob/main/build.gradle.kts) · [Javassist 3.29.2-GA license metadata](https://central.sonatype.com/artifact/org.javassist/javassist/3.29.2-GA) · [Javassist license terms](https://github.com/jboss-javassist/javassist/blob/rel_3_29_2_ga/License.html). |
| MioLaunchWrapper | Java main-class wrapper that captures and prints launch exceptions | Upstream source is `ShirosakiMio/MioLaunchWrapper`; its repository contains `Wrapper.java` and a Java 8 Gradle build, but no `LICENSE` file and GitHub reports no detected repository license. The build declares no external dependencies. SJ's imported file is `app/src/main/assets/Components/launcher/MioLaunchWrapper.jar` (manifest SHA-256 `2e1ac0888fb31535e472dad3737fc3d143e27d1cdc282f136cac27cd10823201`). The source repository's latest inspected commit is `4760589767a0d8afb43b985edfa0442a3946f05d`; the exact commit used to produce the SJ JAR and byte-for-byte source/build match are not established. **Unverified; no license text may be inferred from the parent launcher. Not cleared for redistribution.** [Upstream source](https://github.com/ShirosakiMio/MioLaunchWrapper). |
| Javassist 3.29.2-GA (MioLibPatcher dependency) | Bytecode manipulation library embedded by the MioLibPatcher fat-JAR build | The upstream 3.29.2-GA Maven POM declares a choice of MPL-1.1, LGPL-2.1-or-later, or Apache-2.0. This is a license option for Javassist only; it does not cover MioLibPatcher's own source. MioLibPatcher's build script declares this exact dependency and packages runtime dependencies into its output JAR, but SJ's imported JAR has not yet been inspected to confirm the embedded Javassist classes/version and notices. Preserve the selected license text and dependency notices once the embedded artifact is verified; do not treat this dependency's license as clearance for the whole MioLibPatcher JAR. [Javassist 3.29.2-GA POM/license metadata](https://central.sonatype.com/artifact/org.javassist/javassist/3.29.2-GA) · [Official Javassist license terms](https://github.com/jboss-javassist/javassist/blob/rel_3_29_2_ga/License.html). |
| Caciocavallo 17 | AWT / Java2D compatibility for newer Java | Upstream `PojavLauncherTeam/caciocavallo17` `LICENSE` has the same GPL-2.0 plus Classpath Exception text as the Java 8-era Caciocavallo repository. The exact upstream license text is bundled at `app/src/main/assets/licenses/CACIOCAVALLO-GPL-2.0-ONLY-WITH-CLASSPATH-EXCEPTION.txt`. The Components manifest lists `cacio-agent.jar`, `cacio-shared-1.19.1-SNAPSHOT.jar` and `cacio-tta-1.19.1-SNAPSHOT.jar`; exact source commit/build mapping and per-JAR integrity checks remain pending. [Upstream source and LICENSE](https://github.com/PojavLauncherTeam/caciocavallo17). **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| authlib-injector | External Yggdrasil authentication via Java agent | **AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception.** Upstream README states that unaltered binary bundling without static/dynamic linking, or loading it as a Java Agent, is covered by the exception. SJ's JAR is byte-identical to the file at the current ZalithLauncher2 `main` tree (Git blob `eeda97c2afac93cbec44c8a7ffe3016232148b2e`; SHA-256 in the Components manifest: `9c7f4343e6c82034958ffb48c14a2cb0c85928be7283103ce17da00c6d5a7b10`). Zalith history includes an explicit 1.2.7 update and a later `bump auth_libs version` commit; the exact version embedded in this imported JAR still needs verification. Preserve the full AGPL-with-exception text and verify the launcher uses the binary under the exception's conditions. [Upstream project/license](https://github.com/yushijinhun/authlib-injector) · [license terms](https://github.com/yushijinhun/authlib-injector/blob/develop/AGPLv3-with-authlib-injector-exception.txt). **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| nide8auth | External Nide8 authentication integration | **Unverified license and version.** SJ's JAR is byte-identical to the current ZalithLauncher2 `main` asset (Git blob `5d8afca88c648f92943d8fc9128731a25fd387e6`; SHA-256 in the Components manifest: `4ebfebc5b35acc489cef5ca4dc62659f58b94d01b5c2c14a41aef898a4b28dc4`). HMCL-PE also bundles a differently sized/different-blob `nide8auth.jar`, so that older copy cannot establish this file's version or license. Identify the original Nide8Auth project, exact release/source commit, license text and redistribution terms before release. |
| ResConfHack | Resolver compatibility helper used with Caciocavallo | **Upstream binary provenance is confirmed:** SJ's `app/src/main/assets/Components/caciocavallo/ResConfHack.jar` is byte-identical at the Git object level to the PojavLauncher asset (Git blob `1564aa64de2090601332050f5db59479d287290e`; SHA-256 in the Components manifest: `9b9e0df90d3555dfbe12b01f5fe0ec4f68ae116a35bc1d0c5a1ba327dd6e2d26`). PojavLauncher added the JAR in commit `38c8bc6d5b0af8bed01be5ab2e2dcb16eefd34b6` (author ArtDev; commit message “Add the ResConfHack to fix server resolving”) and modified it in `dc479a2f03a6409cd9caeda058b450d61c096b75` (resolver changes). The PojavLauncher repository `LICENSE` at that revision is **GNU GPL-3.0**, not LGPL-3.0; the previous inventory label was incorrect and is corrected here. The same GPL-3.0 text is already available as the SJ root `LICENSE`; no duplicate license file is needed. Pojav's release notes describe the helper's resolver behavior, but the upstream commits add/modify only the compiled JAR and do not provide its corresponding Java source in the repository tree. Exact source code, build recipe and whether the JAR contains additional third-party code remain unverified. **Not cleared for redistribution pending corresponding source and binary composition review.** [PojavLauncher GPL-3.0 license](https://github.com/PojavLauncherTeam/PojavLauncher/blob/dc479a2f03a6409cd9caeda058b450d61c096b75/LICENSE) · [initial JAR addition](https://github.com/PojavLauncherTeam/PojavLauncher/commit/38c8bc6d5b0af8bed01be5ab2e2dcb16eefd34b6) · [JAR modification](https://github.com/PojavLauncherTeam/PojavLauncher/commit/dc479a2f03a6409cd9caeda058b450d61c096b75) · [Pojav resolver release notes](https://github.com/PojavLauncherTeam/PojavLauncher/releases). |
| Java runtimes (Internal-8 / 17 / 21 / 25) | Bundled OpenJDK-compatible runtime archives | Runtime packaging metadata identifies [FCL-Team/Android-OpenJDK-Build](https://github.com/FCL-Team/Android-OpenJDK-Build) as the Android OpenJDK build/packaging project. Expected license: **GPL-2.0-only WITH Classpath-exception-2.0**; full GPL-2.0-only and Classpath Exception texts are now bundled at `app/src/main/assets/licenses/OPENJDK-GPL-2.0-ONLY.txt` and `CLASSPATH-EXCEPTION-2.0.txt`. The file-by-file map `app/src/main/assets/licenses/RUNTIME-LICENSE-MAP.md` covers all 19 JRE archives and marks them **not cleared** pending extraction of each archive's `release` metadata (`SOURCE=`), embedded `legal/` notices, exact OpenJDK source commit, and corresponding source/build scripts. The immediate imported Zalith snapshot is pinned to `8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f`; JRE 25 `25.0.6` was updated in Zalith commit `45fbac80b158802a249428f0585b9b3a8cdc27c4`. Local SHA-256 manifests are integrity baselines, not independent upstream authenticity proofs. Do not redistribute JRE archives until the GPL source obligations and exact binary provenance are satisfied. |
| Gradle Wrapper JAR | Build bootstrapper that downloads and starts the configured Gradle distribution | The repository's `gradle/wrapper/gradle-wrapper.properties` points to `gradle-8.13-bin.zip`. Gradle's upstream repository `LICENSE` is Apache-2.0; its full text is already bundled at `app/src/main/assets/licenses/JNA-APACHE-2.0.txt` and its Git blob matches the upstream Gradle `LICENSE` blob exactly (`f433b1a53f5b830a205fd2df78e2b34974656c7b`), so no duplicate license file is needed. The tracked wrapper binary is `gradle/wrapper/gradle-wrapper.jar` (Git blob `f3d88b1c2faf2fc91d853cd5d4242b5547257070`). Gradle's documentation identifies this JAR as the Wrapper code used to download the distribution. **Apache-2.0 license identified; exact wrapper-JAR checksum/source-build match against the Gradle 8.13 release and embedded-content audit remain pending.** Do not treat the configured distribution version alone as proof that the checked-in wrapper JAR is the matching official binary. [Gradle LICENSE](https://github.com/gradle/gradle/blob/master/LICENSE) · [Gradle Wrapper documentation](https://docs.gradle.org/current/userguide/wrapper_plugin.html) · [Wrapper verification guidance](https://docs.gradle.org/current/userguide/securing_build_tool.html). **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| libepoxy (`libepoxy_0.so`) | OpenGL function pointer dispatch dependency in renderer payload | Upstream `anholt/libepoxy` `COPYING` identifies the project code as MIT and separately identifies generated Khronos XML-derived code under the Khronos permissive license. Exact upstream text is bundled at `app/src/main/assets/licenses/LIBEPOXY-COPYING.txt`. The extracted Zalith APK binary's exact source revision, build and generated-code composition are not verified. **License texts identified; binary not cleared for redistribution.** [Upstream COPYING](https://github.com/anholt/libepoxy/blob/master/COPYING). **License Verified — source/notice evidence only; binary provenance and redistribution clearance are separate.** |
| Other JAR, AAR, and native shared-library files | Dependencies and packaged payloads | **Not yet fully inventoried.** The current tree contains 38 JAR files and 45 shared objects; match each file's SHA-256 to its source, version, license, notices, and redistribution conditions. |


## Starling v0.9.1 Sunrise compatibility audit

The exact Starling release tag reviewed for the Sunrise integration is
`v0.9.1`, resolving to upstream commit
`8eb271b31629aa7941618596b70ca93fc576fcb5`. This is distinct from the
moving `sync-sunrise-1` branch; integration decisions must use the release
tag or another explicitly pinned commit, not an unpinned branch.

The v0.9.1 Android package uses the native library name
`libsunrise_android.so`: its Android manifest declares
`android.app.lib_name=sunrise_android`, and its
`StarlingActivity.java` calls
`System.loadLibrary("sunrise_android")`. SJ's current manifest,
`StarlingActivity.java`, and `DiagnosticsActivity.java` still refer to
`horizon_android`. Renaming a file alone is not a compatibility fix; the
Android entry point, JNI exports, runtime behavior, and library dependencies
must all match.

The v0.9.1 native source exports
`StarlingActivity.nativeDocumentResult(int,int,String)` in addition to
the shared `onStorage`, `onImeHeight`, `onSafeInsets`, and
`onPointerCaptureLost` callbacks, and exports callbacks for
`TextMirror` and `DiagnosticsActivity.makeReport`. SJ's current
`StarlingActivity.java` does not declare or call
`nativeDocumentResult`; its diagnostics class still loads
`horizon_android`. The current Java files therefore are not a drop-in
match for the v0.9.1 Sunrise JNI contract. Compare the exact pinned source
before adapting the activity, file-picker flow, and diagnostics.

Sunrise v0.9.1 initializes its own `SUNRISE_HOME` and
`SUNRISE_PRIVATE` directories in its Android startup path and uses
`STARLING_GAME_LIBRARY` for its selected native game build. SJ currently
sets legacy `IRONBRIDGE_HORIZON_*` and `HORIZON_*` variables. Sunrise
contains compatibility handling for older Horizon directory names, but
that does not establish that SJ's custom environment-variable contract is
supported. A deliberate adapter and storage/profile mapping are required.

Finally, the current SJ `app/src/main/jniLibs/<ABI>/` entries for
`libhorizon_android.so`, `libstarling_java.so`,
`libstarling_javac.so`, `libsj_horizon_installer.so`, and
`libc++_shared.so` are Git LFS pointer text files (roughly 129–134
bytes), not verified ELF payloads. This applies to the tracked ABI folders
and is not evidence that a working Sunrise library is packaged. Do not
rename or copy these pointers as native libraries. Obtain/build the actual
v0.9.1-compatible native payloads, verify ELF machine and exported symbols
for each ABI, and inspect the final APK before claiming integration.

This audit is source-level only. No Sunrise native binary was built or
loaded, no APK was inspected, and no device test was performed. The
PolyForm Shield 1.0.0 and Starling Additional Terms clearance remains a
separate release blocker; this technical audit does not grant permission
to copy, modify, build, or redistribute the v0.9.1 code or binaries.

## License files currently present

The source tree currently contains the following relevant notices and license
texts:

- `app/src/main/assets/licenses/ANGLE-LICENSE.txt`
- `app/src/main/assets/licenses/GL4ES-LICENSE.txt`
- `app/src/main/assets/licenses/KOPPER-ZINK-LICENSE.txt`
- `app/src/main/assets/licenses/KOPPER-ZINK-THIRD-PARTY-NOTICES.txt`
- `app/src/main/assets/licenses/KRYPTON-WRAPPER-LICENSE.txt`
- `app/src/main/assets/licenses/MESA-LICENSE.txt`
- `app/src/main/assets/licenses/MOBILEGLUES-LICENSE.txt`
- `app/src/main/assets/licenses/RANGLE-LICENSE.txt`
- `app/src/main/assets/licenses/LICENSE-mojoawt-GPL-3.0.txt`
- `app/src/main/assets/licenses/LICENSE-mojoawt-LGPL-3.0.txt`
- `app/src/main/assets/licenses/AUTHLIB-INJECTOR-AGPL-3.0-WITH-EXCEPTION.txt`
- `app/src/main/assets/licenses/JNA-LICENSE.txt`
- `app/src/main/assets/licenses/JNA-APACHE-2.0.txt`
- `app/src/main/assets/licenses/OPENJDK-GPL-2.0-ONLY.txt`
- `app/src/main/assets/licenses/CLASSPATH-EXCEPTION-2.0.txt`
- `app/src/main/assets/licenses/RUNTIME-LICENSE-MAP.md`
- `app/src/main/assets/RendererLicenses/RENDERER-LIBRARY-LICENSE-MAP.md`

The license-text list now includes the standard GPL-2.0-only text used by
Caciocavallo, the expected OpenJDK GPL-2.0-only + Classpath Exception texts,
and the JNA dual-license statement with SJ's selected Apache-2.0 text.
The full upstream AGPLv3 text with the AUTHLIB-INJECTOR exception is now
bundled at `app/src/main/assets/licenses/AUTHLIB-INJECTOR-AGPL-3.0-WITH-EXCEPTION.txt`.
This adds the required license text but does **not** clear the JAR for redistribution:
verify the exact JAR version/provenance and confirm the launcher loads it only in a
manner covered by the exception (including the Java Agent condition). The nide8auth
license is still unknown, and the ResConfHack source/license mapping remains incomplete.
- `forge_installer/UPSTREAM_NOTICE.md`
- `app/src/main/assets/Components/UPSTREAM-LICENSE-GPL-3.0.txt`

A license file's presence is not proof that it covers every binary in the APK.
The exact binary-to-source-to-license mapping remains a release blocker.

## Git LFS and binary hash interpretation

Some native-library paths in `app/src/main/jniLibs/` are stored as Git LFS
pointers. A SHA-256 hash of the small pointer text is **not** the hash of the
native library payload. The inventory helper now detects pointer files and
records the LFS object's declared SHA-256 and byte size, marking the row
`GIT_LFS_PAYLOAD_NOT_MATERIALIZED`. That status identifies the expected
payload digest but does not prove that the object is available, valid ELF,
or correctly licensed. Run the inventory with LFS objects materialized to
inspect the actual binary and embedded notices.

## Reproducible binary inventory

Run the repository inventory helper from the project root:

```bash
bash tools/audit-third-party-assets.sh
```

It writes `build/reports/third-party-asset-inventory.tsv` with file paths,
SHA-256 hashes, and possible embedded license/NOTICE filenames for bundled
archives. It does not determine which license governs a binary, validate
source correspondence, or grant redistribution permission. Every
`BINARY_SOURCE_AND_LICENSE_MAPPING_REQUIRED` and
`NOTICE_CANDIDATE_VERIFY_SCOPE` entry still requires manual review.

At the reviewed tree snapshot, the repository contains 38 JAR files, 45
shared objects, and 21 archive files. Counts can change as components are
updated; regenerate the report against the exact release commit.

## Required audit fields

Before publishing or redistributing a release, record for every bundled
third-party item:

1. Component name and exact version.
2. Upstream source URL and immutable revision or release identifier.
3. File names and SHA-256 checksums for packaged binaries.
4. Exact license identifier and a copy of the applicable license text.
5. Required copyright, attribution, and NOTICE files.
6. Whether modifications were made and where corresponding source is
   available, when required by the license.
7. Any redistribution restrictions, patent terms, or additional notices.

## Notices and source

Do not remove upstream copyright headers, license files, attribution,
or warranty disclaimers. Where a license requires corresponding source
or installation information, provide it in the manner required by that
license.

Unknown or unverified entries must remain marked as unverified until
checked against the actual files and upstream release. This document
does not grant permission to redistribute any third-party component.

## Reporting corrections

If you identify a missing, incorrect, or outdated license entry, open an
issue or contact the repository maintainers privately with the component
name and a link to its authoritative upstream license.


## Starling v0.9.1 / Sunrise license eligibility audit

The exact upstream Starling tag reviewed is `v0.9.1`
(commit `8eb271b31629aa7941618596b70ca93fc576fcb5`). Its
`LICENSE` combines PolyForm Shield 1.0.0 with Sunrise Additional Terms
1.0. The companion `LICENSING.md` is explanatory only; the license text
controls if they differ. The following is a source-level compliance
assessment, not legal advice.

### Scope and provenance

- The v0.9.1 license excludes code already present at Horizon/ari-fork
  commit `de8b4e2526df9d7f611515b78123a26a3914176f`; that earlier code
  retains its prior MIT or third-party license.
- Sunrise additions after that commit are under PolyForm Shield 1.0.0
  plus Sunrise Additional Terms 1.0, except later imported code listed
  in `LICENSES/IMPORTS`, which retains its own license.
- Therefore, do not label the whole Starling tree as MIT or assume every
  file is under the same license. File-level provenance is required.

### Free-fork permission: mandatory conditions

Sunrise Additional Terms section 3 creates a narrow permission to make a
competing fork or port only while **all** of these conditions remain true:

1. **Public source:** every part of the fork that is Sunrise software or
   based on it, including changes, must be offered under the same
   PolyForm Shield + Sunrise Additional Terms. Complete source for each
   released build must be public, free, and available without sign-up
   starting on that build's release day.
2. **Free distribution and operation:** the fork, builds, updates, and
   features must cost nothing. Downloads cannot be gated by ads, sign-ups,
   or payment. The fork and its offer/download page cannot advertise,
   sell, or unlock paid items: no ads, sponsor placements, shops, paid
   cosmetics, pay-to-win, tiers, or early access. The group must not take
   payment for the fork or anything in it, and must not sell or trade
   users' data.
3. **Donations only in the permitted form:** a plain link or button is
   allowed only if it never interrupts, gates anything, or gives donors
   in-product benefits.
4. **Whole-product rule:** the free/no-ad/no-payment rules also apply to
   everything the group ships the fork in or with, and to the group's
   client, launcher, or installer that installs, starts, or updates it.
   The terms define group attribution broadly, including fork branding,
   publishing account/organization, signing key, or controlled domain.
   A launcher wrapper does not avoid this condition.
5. **Own identity and attribution:** the fork must say it is based on
   Sunrise and link to `https://github.com/sunrise-org/sunrise`.
   It must not use Sunrise's logo or icon as its own, or Sunrise sign-in,
   update, telemetry, or signing services unless Sunrise's published
   policy permits that use. If the product name contains "Sunrise", it
   must also say "unofficial" beside the name on the download/store page
   and title/about screen.

The Additional Terms section 4 also requires recipients to receive the
Sunrise software under these same terms; packaging it inside a product
that has another project license does not relicense the Sunrise portion.
The upstream license includes a `Required Notice:` line and a
`Licensor Line of Business:` line; preserve both exactly with the
license when distributing covered code.

### SJ Launcher status against those conditions

| Requirement | Current assessment |
|---|---|
| Public complete source | **Not met at present:** SJLauncher repository is private. The user's public-readiness work does not itself change repository visibility. |
| No paid features, ads, sponsors, or gated downloads | **Not verified:** must be confirmed for SJ Launcher, its download page, installer, and every product shipped with the fork before any distribution. |
| No sale/trade of user data | **Not verified:** privacy audit remains incomplete; do not claim compliance until data flows and policies are checked. |
| Public source from each release day | **Not met for a release made while source remains private.** |
| Sunrise attribution/link and separate identity | **Not implemented/verified in SJ UI or release materials.** |
| No Sunrise logo/services | **Not verified.** |
| Required notice and same terms downstream | **Not yet bundled for a Sunrise integration.** |

Because the license explicitly identifies Sunrise's line of business as a
Minecraft-compatible game client, server, and launcher, SJ Launcher must
not assume that using Sunrise as a separate native launch path avoids the
competition restriction. The safe reading is that a competing launcher
must satisfy every Free Fork condition or obtain separate written
permission from the relevant rights holders. A public repository alone
would not be sufficient.

### Decision

**BLOCKED — do not copy, modify, build, bundle, or redistribute Sunrise
v0.9.1 additions or binaries in SJ Launcher yet.** The Free Fork route
could be evaluated again only after the repository and every released
build's complete source are public, the whole-product no-monetization and
privacy conditions are verified, attribution/identity requirements are
implemented, and all required license notices are preserved. The
alternative is written permission covering SJ Launcher and its intended
distribution model from the appropriate copyright holders/contributors.

This assessment does not establish that the current SJLauncher project
qualifies for the Free Fork exception, and it does not alter repository
visibility, project licensing, or any third-party code.


### DroidBridge touch-controls JSON

| Asset | Upstream source | License evidence | Status |
|---|---|---|---|
| `app/src/main/assets/Controls/DroidBridge_controls.json` | `DNAMobileApplications/DroidBridgeLauncherOfficialGplay`, `app/src/main/assets/touch_controls/droidbridge_default.json`, blob `0861019844b56a952534c4e6d5026b1d38f175cc`; `DroidBridgeTouchControls` v7 | No applicable repository license or asset-specific permission verified in the inspected source tree. See `app/src/main/assets/Controls/DroidBridge_controls.LICENSE-STATUS.md`. | **PENDING — NOT LICENSE VERIFIED; redistribution clearance not established.** |


### Battly Mobile Modern Controls

| Asset | Upstream source | License evidence | Status |
|---|---|---|---|
| `app/src/main/assets/Controls/Battly_modern_controls.json` | `BattlyLauncher/BattlyMobile2`, `app_pojavlauncher/src/main/assets/default_new.json`, branch `v3_openjdk`, revision `4061eb664fa9d96974711596a0adad5272bbc000`, blob `bcc0d5fa308ce9edec8b43d511ba434b5d774ada` | Battly repository LICENSE and GitHub metadata identify LGPL-3.0. Exact LGPL-3.0 text already exists at `app/src/main/assets/licenses/LICENSE-mojoawt-LGPL-3.0.txt`. | **Source and license identified; copied JSON integrity verified. Parser/adapter integration and runtime selection remain pending.** |

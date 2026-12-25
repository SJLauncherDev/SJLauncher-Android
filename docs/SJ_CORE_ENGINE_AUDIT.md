# SJ Launcher Core Engine Audit

Branch: `backup`  
Scope: Android Minecraft Java launcher runtime and launch pipeline.  
Rule: a module is not marked working merely because a Java/C++ class exists. Build and device validation are separate gates.

## Reference launchers

These projects are reference implementations, not code that should be copied wholesale:

- Android: PojavLauncher, Zalith Launcher 2, Amethyst Launcher, Fold Craft Launcher (FCL), Mojo Launcher, Boardwalk, DroidBridge Launcher, Hyper Launcher, CSX Launcher, Horizon Launcher, Starling Launcher, and Pojav-based custom launchers.
- PC/cross-platform: Prism Launcher, MultiMC, HMCL, ATLauncher, GDLauncher, Modrinth App, CurseForge Launcher, Technic Launcher, and Legacy Launcher.

Reference rule:
- Android runtime/JNI/GLFW/EGL behavior should be compared primarily with Pojav/Zalith/FCL/Mojo and other Android launchers.
- Instance/version/mod-loader concepts can be compared with Prism/MultiMC/HMCL and the other desktop launchers.
- Desktop launchers are not direct Android runtime/JNI implementations.

## Core module status

Status vocabulary:
- **Integrated**: active app flow calls the module.
- **Partial**: some functionality is connected, but parity or required bridge work is missing.
- **Unverified**: code exists but build/device behavior has not been demonstrated.
- **Blocked**: known missing implementation prevents the feature from being launch-ready.

| Core module | Current evidence on backup | Status |
|---|---|---|
| Java Runtime Engine | JavaRuntimeManager, SJRuntimeBootstrap, RuntimeArchiveInstaller; runtime resolution exposed by SJHybridCore; shared runtime archive extraction is serialized to prevent concurrent requests colliding on `.installing` / `.backup` paths | Integrated / device unverified |
| JVM Launch Engine | SJLaunchEngine builds/validates launch config and calls NativeLaunchBridge; native library path assembly is ordered/deduplicated; native launcher rejects reuse of a loaded libjvm from a different runtime path | Integrated / device unverified |
| JNI Native Engine | NativeLaunchBridge loads libsjlaunch; SJNativeLauncher.cpp owns native JVM creation and tracks the loaded libjvm path, clearing it only after successful VM destruction | Integrated / device unverified |
| Classpath Engine | MinecraftClasspathBuilder resolves metadata libraries and client JAR | Integrated / unverified |
| Library Manager | MinecraftLibraryDownloader serializes installs, uses unique partial files, validates SHA-1 metadata and atomically replaces verified artifacts; Core download facade | Integrated / unverified |
| Version Manager | MinecraftVersionManager and MinecraftVersionMetadataResolver; launch config now resolves inherited parent metadata before reading mainClass, libraries and arguments | Integrated / unverified |
| Instance Manager | MinecraftInstanceStore and MinecraftInstancePaths; selected game directory routed through Core | Integrated / unverified |
| Mod Loader Engine | SJModLoaderModule dispatches installers and persists Fabric/Quilt profiles | Partial |
| Forge Installer Engine | ForgeLikeInstaller and forge_installer module; Forge-family installation and base-Minecraft preparation are serialized; base metadata validates assetIndex.id and is atomically persisted | Integrated / unverified |
| NeoForge Engine | ForgeLikeInstaller / NeoForge installer agent path | Integrated / unverified |
| Fabric Engine | FabricInstallActivity uses Core base preparation and atomic profile persistence; request IDs reject stale game/loader version responses; network metadata remains in activity | Partial |
| Quilt Engine | QuiltInstallActivity uses Core base preparation and atomic profile persistence; request IDs reject stale loader version responses; network metadata remains in activity | Partial |
| OptiFine Installer Engine | Existing OptiFine install path delegated through Core | Integrated / unverified |
| Renderer Engine | RendererManager/RendererLoader plus C++ renderer activation | Partial |
| OpenGL / EGL Engine | GLFW Android backend, SJExec EGL provider, GL4ES/Krypton/MobileGlues/Zink/ANGLE activation code | Partial / device unverified |
| Vulkan Engine | SJExec Vulkan handle and LWJGL dlopen routing; Zink/ANGLE select Vulkan paths | Partial / device unverified |
| Input / GLFW Engine | SJ controls overlay dispatches normalized key/mouse events through Core to GLFW; joystick pointer ownership is released when its owning finger lifts, preventing an unrelated screen touch from taking over | Partial; full Mojo editor/gamepad parity pending |
| Game Process Manager | Java launch entry is synchronized across renderer/EGL preparation and JNI startup; native JVM launch also has a process-wide mutex; Forge-family installer workflows are serialized around shared marker files; no separate verified process supervisor/restart lifecycle | Partial |
| Crash / Log Manager | SJLogCapture and ShareLogActivity capture launcher/native logs; session shutdown is idempotent under concurrent stop requests | Integrated / device unverified |

## Renderer readiness

| Backend | Current gate |
|---|---|
| GL4ES | Native library check and native activation path present |
| Krypton Wrapper | Native library check and native activation path present |
| MobileGlues | Native library and MG_DIR_PATH required; activation path present |
| Kopper Zink | Mesa bundle checks and Zink activation path present; Vulkan device required |
| ANGLE | ANGLE EGL/GLES libraries and Vulkan required; activation path present |
| VirGLRenderer | Blocked: OSMesa-to-EGL/context bridge is not implemented; loader intentionally rejects it |
| Freedreno | Blocked: OSMesa-to-EGL/context bridge is not implemented; loader intentionally rejects it |
| Panfrost | Blocked: OSMesa-to-EGL/context bridge is not implemented; loader intentionally rejects it |
| Legacy Software | Blocked: no bundled software OpenGL backend |

Do not report a renderer as working based only on packaged .so files. It must pass library loading, EGL/Vulkan context creation, GLFW surface creation, and a real Minecraft launch on device.

## Rust engine

`sj-rust-engine` is currently a standalone Rust crate with runtime/classpath/library/renderer/launch planning code. Its Cargo manifest has no Android JNI integration, no Android ABI build wiring, and no verified bridge from Java. It is **not** the active Android launch engine. Keep the Java -> JNI -> SJNativeLauncher path authoritative until a real Rust JNI implementation is built and tested.

## Mojo Controls boundary

The current SJ overlay uses the SJ controls implementation and routes live GLFW key/mouse events through SJHybridCore. This does not yet establish full Mojo Controls parity. Editor screens, resource/layout persistence, import/export, resize/delete handles, touch controls, joystick, gamepad mapping, and gameplay behavior need separate parity checks.

## Required validation gates

1. Static source/API audit: method signatures, imports, JNI names, file paths, and call sites.
2. Android ARM64 Gradle compile: no build success may be claimed before this passes.
3. Native CMake/NDK link: all JNI/native targets must compile and link.
4. APK packaging audit: required ARM64 .so files and runtime assets must be present.
5. Device tests on Android: runtime discovery, Java 8/17/21/25 selection, classpath, vanilla launch, each mod loader, each renderer, input, and crash-log capture.
6. Regression check: preserve `main`; work only on `backup`.

## Current verification limitation

At the time of this audit, the source was inspected on `backup`, but no Android Gradle build, native NDK build, APK packaging check, or device launch test was run. Therefore all runtime claims remain unverified until those gates pass.

## 7. Canonical 53-module readiness matrix

This matrix maps the approved target plan to the current inspected source
state. "Partial" means some related code exists but the target responsibility
is not fully owned or verified. "Not integrated" means no active, verified
implementation was established in this source audit. None of these statuses
means device-tested.

| # | Target module | Current source status |
|---:|---|---|
| 1 | Java Runtime Engine | Integrated / device unverified |
| 2 | JVM Launch Engine | Integrated / device unverified |
| 3 | Java Process Manager | Partial; synchronized launch entry exists, but no full process supervisor lifecycle |
| 4 | JVM Arguments Engine | Integrated / unverified; builders and launch assembly exist |
| 5 | Classpath Engine | Integrated / unverified |
| 6 | Java Environment Manager | Partial; runtime/environment setup exists, needs consolidated ownership and tests |
| 7 | JNI Native Engine | Integrated / device unverified |
| 8 | Native Library Manager | Partial; validation and load paths exist, needs centralized lifecycle/coverage |
| 9 | Native Runtime Loader | Partial; runtime/JVM loading exists, full compatibility matrix unverified |
| 10 | Android Surface Manager | Partial; Android surface/EGL paths exist, lifecycle needs device validation |
| 11 | Native Process Bridge | Partial; JNI launch bridge exists, no complete supervisor contract |
| 12 | Rust Engine Configuration | Partial; standalone Rust config module |
| 13 | Rust Launch Validation | Partial; standalone validation exists, not called from Android launch |
| 14 | Rust Launch Planning | Partial; standalone launch planning exists, not Android-integrated |
| 15 | Rust Library Validation | Partial; standalone library checks exist, not Android-integrated |
| 16 | Version Manager | Integrated / unverified |
| 17 | Instance Manager | Integrated / unverified |
| 18 | Library Manager | Integrated / unverified |
| 19 | Asset Manager | Integrated / unverified |
| 20 | Download Manager | Partial; version/library downloads exist, no single unified manager |
| 21 | Game Directory Manager | Integrated / unverified |
| 22 | Game Process Manager | Partial; launch is serialized, process supervision/recovery is not complete |
| 23 | Forge Engine | Integrated / unverified |
| 24 | NeoForge Engine | Integrated / unverified |
| 25 | Fabric Engine | Partial; stale-request protection and profile persistence are integrated |
| 26 | Quilt Engine | Partial; stale-request protection and profile persistence are integrated |
| 27 | OptiFine Installer | Integrated / unverified |
| 28 | Cleanroom Engine | Not integrated / requires implementation and compatibility research |
| 29 | Modpack Engine | Not integrated as a unified engine |
| 30 | Renderer Manager | Partial; manager/loader and backend adapters exist |
| 31 | OpenGL Engine | Partial / device unverified |
| 32 | EGL Engine | Partial / device unverified |
| 33 | Vulkan Engine | Partial / device unverified |
| 34 | GL4ES Backend | Activation path present / device unverified |
| 35 | MobileGlues Backend | Activation path present / device unverified |
| 36 | Zink / Kopper Backend | Activation path present; Vulkan device required / unverified |
| 37 | ANGLE Backend | Activation path present; Vulkan device required / unverified |
| 38 | VirGL Backend | Blocked; required OSMesa-to-EGL/context bridge missing |
| 39 | Freedreno Backend | Blocked; required OSMesa-to-EGL/context bridge missing |
| 40 | Panfrost Backend | Blocked; required OSMesa-to-EGL/context bridge missing |
| 41 | GLFW Engine | Partial; existing SJ GLFW path retained |
| 42 | Touch Input Engine | Partial; current overlay input works at source level, parity/device tests pending |
| 43 | Gamepad Engine | Partial; mappings exist, complete Mojo parity/device tests pending |
| 44 | Keyboard / Mouse Engine | Partial; SJ input adapter routes events, full regression tests pending |
| 45 | OpenAL Audio Engine | Not established as an SJ-owned integrated module in this audit |
| 46 | Account Manager | Partial; account screens/storage exist, unified Core ownership not established |
| 47 | Authentication Engine | Integrated / unverified; Microsoft, Ely.by and offline flows exist |
| 48 | Controls Manager | Partial; Core adapter exists, full Mojo editor and gamepad parity pending |
| 49 | Crash Handler | Partial; diagnostics/log capture exist, unified crash classification/recovery needs work |
| 50 | Log Manager | Integrated / device unverified |
| 51 | Configuration Manager | Partial; configuration is spread across existing managers/preferences |
| 52 | Update Manager | Not established as an integrated module in this audit |
| 53 | Resource Pack Manager | Not established as an integrated module in this audit |

### 7.1 Priority gaps

1. **Java/native lifecycle:** define one Java process lifecycle and one native
   launch boundary; retain `SJNativeLauncher.cpp` and
   `SJNativeRuntime.cpp`.
2. **Rust integration:** specify stable request/result/error DTOs and ownership.
   The Rust crate remains planning/validation-only until Android ABI build,
   JNI bridge, and parity tests pass.
3. **Platform and renderer:** formalize Android Surface/EGL/Vulkan ownership;
   keep blocked backends disabled until their context bridge is implemented.
4. **Game management:** consolidate download orchestration and add unified
   modpack/resource-pack ownership without duplicating instance/version code.
5. **Mod loaders:** preserve working Forge/NeoForge/OptiFine paths; finish
   Fabric/Quilt metadata ownership and research Cleanroom compatibility.
6. **Input/audio:** complete Mojo editor and gamepad mapping through SJ GLFW;
   define and validate OpenAL lifecycle separately.
7. **Services:** consolidate account/configuration ownership and implement
   update and resource-pack managers only after their contracts are defined.

### 7.2 Acceptance rule

A module moves to **Integrated** only after its active call path and source
contract are verified. It moves to **Build verified** only after ARM64 Gradle
and required CMake/NDK targets pass. It moves to **Device verified** only after
real device tests for its responsibility pass. A folder, class, downloaded
binary, or documentation entry alone never satisfies these gates.


## 8. Integration contract implementation update (2026-12-21)

The Java/Rust/C++ ownership and version-1 request/result contract is now
specified in `docs/SJ_ENGINE_INTEGRATION_CONTRACT.md`. The Rust crate now
contains `src/contract.rs` with versioned launch request/report types,
stable validation error codes, a side-effect-free filesystem validator, and
initial unit tests. The module is exported from `src/lib.rs`.

This is a **Rust source-level contract implementation only**. No Android JNI/FFI
adapter exists yet; Java remains the final validator and the only launch
coordinator. The Rust module has not been cargo-tested in this task, and no
Gradle/CMake build, APK packaging, or ARM64 device test was run. Keep Rust
readiness at **Partial / standalone** until those verification gates pass.


## 9. Phase 2 source update (2026-12-21)

Added Java-side `SJLaunchContractSnapshot` and
`SJLaunchContractAdapter`, exposed through
`SJHybridCore.createLaunchContractSnapshot(...)`. The adapter builds an
immutable contract-v1 snapshot from the existing `SJLaunchEngine.Config`,
resolves Java/JVM paths through `JavaRuntimeManager`, preserves classpath
ordering, and uses the canonical renderer IDs defined by SJ. Sensitive account
fields and launch arguments are excluded.

This remains a **snapshot-only adapter**: it does not call Rust or alter the
launch path. Rust tests, Java compilation, Gradle/NDK builds, APK packaging,
and ARM64 device tests were not run in this environment. Rust readiness stays
**Partial / standalone** and the Android adapter is **source-added / unverified**.


## 10. Phase 3 — Rust contract tests (2026-12-21)

Expanded `sj-rust-engine/src/contract.rs` to cover valid snapshots, invalid
contract versions and request IDs, missing runtime/JVM/game/natives/classpath,
empty classpath/version, canonical renderer IDs, stable error codes, request
immutability, classpath order, and read-only behavior. Added
`.github/workflows/rust-contract.yml` to run all Rust crate targets on pushes
and pull requests to `backup`.

GitHub Actions result for commit `a5799db49c041a0e435b158655c05aebf6ffca50`:
**21 tests passed, 0 failed**. This includes 14 contract tests and 7 existing
crate tests. Rust source and test execution are verified on the GitHub-hosted
Linux runner.

The Android Java adapter still only creates a snapshot. No Rust shared library,
Android JNI/FFI transport, on-device shadow validation, Java compilation,
Android Gradle build, APK packaging, or ARM64 device launch test is established
by this phase. Rust↔Android integration remains **not integrated**; Java stays
the authoritative launch validator and launch path.


## 11. Phase 4 — Rust/Android FFI groundwork (2026-12-21)

Implemented:
- Rust C ABI v1 in `sj-rust-engine/src/ffi.rs`, exported from the crate as
  both rlib and cdylib.
- C-compatible request header at
  `app/src/main/jni/rust/sj_contract_ffi.h`.
- JNI bridge at `app/src/main/jni/SJContractBridge.cpp`, compiled into the
  existing `sjlaunch` target without replacing its nativeLaunch entry point.
- Java opt-in shadow API on `NativeLaunchBridge` and `SJHybridCore`.
- Optional Gradle packaging hook for the ARM64 Rust shared library.
- Dedicated ARM64 cross-build workflow using Android NDK 29.0.14206865.

Verification recorded for the Android ARM64 workflow:
- Rust host tests: **24 passed, 0 failed**.
- Rust Android ARM64 cdylib cross-build: passed.
- ELF verification: AArch64 / Android API 26 shared object.
- Android NDK CMake configure and `sjlaunch` target compile, including `SJContractBridge.cpp`: passed.
- Gradle APK attempt: blocked before compilation by the existing GLFW submodule AGP 8.11.1 vs root AGP 8.12.0 conflict. Not modified as an unrelated project configuration issue.
- GitHub Actions artifact upload: blocked by repository storage quota; no downloadable artifact was created.
- Device shadow-validation test: not run.

The shadow validator is not called by the Minecraft launch path. If the Rust
library is absent, Java reports the shadow validator as unavailable and the
existing Java -> NativeLaunchBridge -> SJNativeLauncher path remains active.
Rust validation masks are diagnostic only and cannot veto launch.

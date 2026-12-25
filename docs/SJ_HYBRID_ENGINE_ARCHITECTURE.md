# SJ Hybrid Core Engine Architecture

Status: architecture baseline for incremental implementation.
Target branch: `backup`. The `main` branch is not part of this work.

## 1. Design rule

SJ Hybrid Core is one coordinated launcher, not several complete launchers merged
together. Reference projects contribute compatible implementations or design
patterns behind SJ-owned interfaces. There must be one authoritative Minecraft
launch pipeline and one native JVM entry point.

## 2. Existing implementation found on backup

### Android / Java
- `SJLaunchEngine`: renderer identifiers, launch configuration validation and
  launch-related helpers.
- `MinecraftLaunchConfig`, `MinecraftArgsBuilder`,
  `MinecraftLaunchArgumentsBuilder`, `MinecraftJvmArgsBuilder`,
  `MinecraftClasspathBuilder`: launch data and argument construction.
- `MinecraftVersionManager`, `MinecraftVersionMetadataResolver`,
  `MinecraftLibraryDownloader`, `MinecraftInstanceStore`,
  `MinecraftInstancePaths`: version, library and instance responsibilities.
- `JavaRuntimeManager`, `SJRuntimeBootstrap`, `SJRuntimeInstaller`:
  runtime selection and installation.
- `NativeLaunchBridge`: Java-to-native launch boundary.
- `renderer/RendererManager` and renderer bridge classes: renderer selection.

### Native C++
- `SJNativeLauncher.cpp`: native JVM/game launch library source.
- `SJNativeRuntime.cpp`: runtime support.
- `RendererBridge.cpp` and `renderer/`: native renderer support.
- CMake currently builds `sjlaunch`, `sjruntime`, `sjexec`, and supporting
  renderer/AWT targets. GLFW is included from the repository's pinned submodule.

### Rust
- `sj-rust-engine` is a separate Rust crate.
- Existing modules include classpath, config, engine, error, launch, libraries,
  renderer and runtime.
- Current Rust `SJEngine` validates paths and creates a launch plan. The
  inspected code does not establish that Rust currently invokes the Android
  JVM/native launch path. Treat Rust as validation/planning support until a
  verified bridge is implemented.

### Mojo Controls
- Mojo source is being ported under `mojo-controls/`.
- The intended gameplay route is Mojo control logic -> SJ input adapter ->
  existing SJ GLFW bridge.
- Do not load Mojo's `libmojort` bridge or initialize its native runtime.
- Do not replace the existing SJ launch path while Controls integration is
  incomplete.

## 3. Target module boundaries

| Module | Responsibility | Reference |
| --- | --- | --- |
| Core API | Owns module contracts, lifecycle, events and launch orchestration | SJ |
| Launch | Validates and executes one Minecraft launch request | Pojav / Zalith study |
| Runtime | Finds, validates and selects packaged Java runtimes | Pojav / Zalith study |
| Version | Resolves Minecraft version metadata | HMCL study |
| Libraries | Resolves/downloads required libraries and natives | Prism / MultiMC study |
| Instances | Stores isolated instance configuration and game directories | Prism / MultiMC |
| Mod loaders | Installs and resolves Fabric, Forge, NeoForge, Quilt and OptiFine | HMCL / upstream installers |
| Renderer | Selects and loads a supported Android graphics backend | SJ native renderer |
| Input | Maps touch, keyboard, mouse and controller input to SJ GLFW | Mojo Controls |
| Platform | Android lifecycle, storage, surfaces and JNI boundary | SJ |

## 3.1 Implemented module adapters on `backup`

- `core/modloader/SJModLoaderModule` owns loader-screen dispatch for Fabric,
  Forge, NeoForge, OptiFine and Quilt. Forge and NeoForge installation calls
  are delegated to the existing isolated `ForgeLikeInstaller`; OptiFine is
  delegated with its resolved download URL. Loader metadata parsing remains
  in the existing loader-specific screens.
- `core/controls/SJMojoControlsModule` owns the gameplay overlay lifecycle
  exposed to Core and forwards synthetic keyboard, mouse and scroll events
  through `Controls.CallbackBridge` to SJ's GLFW backend. It does not load
  Mojo's native bridge.
- `SJHybridCore` exposes both adapters. Forge, NeoForge and OptiFine install
  call sites now use the Core facade. `LaunchActivity` creates, reloads and
  enables/disables its in-game controls overlay through the Core facade.
- The isolated `mojo-controls/` reference source tree is **not yet a complete
  app source set**. The active in-game overlay remains SJ's overlay, but its
  key and mouse event dispatch now passes through `SJHybridCore` and the
  `SJMojoControlsModule` GLFW adapter. Full Mojo editor/activity/resource
  integration and parity tests remain pending.

## 3.2 Active workflow routing added

- `LaunchActivity` resolves the selected game directory through Core, resolves
  local inherited profile metadata through the Version module when recovering
  a base version, validates the installed base-version directory layout through
  the Instance module, and uses the returned library path for library downloads.
- Fabric and Quilt now delegate vanilla preparation and loader profile
  validation/persistence/instance registration to `SJHybridCore` ->
  `SJModLoaderModule`. Their metadata API retrieval remains in their existing
  screens.
- Forge, NeoForge and OptiFine install operations delegate through the same
  Core facade to the existing isolated installer.
- The in-game SJ overlay's synthetic GLFW key/mouse events now pass through
  `SJHybridCore` -> `SJMojoControlsModule` -> SJ GLFW. This is an input routing
  integration, not a claim that the full Mojo editor port is complete.

## 3.3 Still not runtime-integrated / verified

- `sj-rust-engine` remains a standalone Rust planning/validation crate. It is
  not compiled into the Android APK and has no verified JNI bridge to the
  Java/native launch path. Do not enable it as an alternate launcher until an
  Android NDK build, ABI/link setup, JNI ownership contract and parity tests exist.
- Full Mojo Controls editor screens, all resources, import/export flows and
  gameplay control parity are not yet wired into the Android app.
- No Android Gradle build or on-device test has yet verified these latest
  commits. Module routing is code-integrated but build/runtime status remains
  unverified.

## 4. Required data flow

1. UI selects an instance and account.
2. Core creates an immutable launch request.
3. Version and library modules resolve metadata, classpath and natives.
4. Runtime module validates the selected Java runtime.
5. Preflight validates paths, arguments, architecture and renderer availability.
6. Launch module creates the final JVM/game arguments.
7. `NativeLaunchBridge` calls the existing `sjlaunch` JNI entry point.
8. Renderer and input adapters connect the game surface to SJ native services.
9. Core reports structured progress, result and diagnostics to the UI.

Mojo Controls is an input subsystem; it must not become a second JVM launcher.

## 5. Integration constraints

- Keep `main` untouched; implement on `backup`.
- Preserve current working launch behavior until the replacement path is
  compiled and tested.
- Keep the current ARM64 ABI configuration unless explicitly changed.
- Do not add Rust JNI/UniFFI or another bridge until the actual Android build
  and ownership boundary are designed and tested.
- Keep renderer selection separate from JVM launch orchestration.
- Keep account tokens out of logs and Rust/native diagnostic strings.
- Respect each upstream project's license and retain required notices.

## 6. Implementation sequence

1. Audit the existing Java launch path and Rust crate against this document.
2. Define SJ-owned request/result/event contracts without duplicating launch
   responsibilities.
3. Route the current launch path through the Core facade without changing its
   behavior.
4. Add module adapters incrementally: runtime, version/libraries, instances,
   mod loaders, renderer and input.
5. Integrate Mojo Controls through the SJ GLFW adapter.
6. Add unit tests, Android build checks and device launch/input tests.
7. Only after parity is demonstrated, consider retiring duplicate legacy paths.

## 7. Completion criteria

The Hybrid Core is not complete merely because folders or interfaces exist.
Completion requires one reproducible launch path, correct runtime/library
resolution, working renderer selection, Mojo controls input through SJ GLFW,
and successful Android device tests across representative Minecraft versions.

## 8. Canonical source and module plan (2026-12-21)

This section records the approved SJ Hybrid Core scope. Reference projects are
research sources for compatible designs; they are not independent engines to
merge wholesale. SJ-owned interfaces remain authoritative.

### 8.1 Reference-source responsibilities

| Reference | Study / reuse boundary |
|---|---|
| PojavLauncher | Java runtime management, JVM launch, JNI, native loading, classpath |
| Zalith Launcher 2 | Pojav-derived launch workflow, runtime and component packaging |
| Amethyst | Android native backend, runtime, renderer and input integration |
| Fold Craft Launcher (FCL) | HMCL-derived version/mod-loader design and Android backend |
| Mojo Launcher | Controls editor/UI, touch mapping, gamepad and GLFW input concepts |
| Boardwalk | Legacy Java compatibility reference |
| DroidBridge | Native bridge, Android surface and renderer integration |
| Hyper | Native rendering and graphics backend design |
| CSX | Launcher architecture and native integration research |
| Horizon | Native graphics, EGL and input architecture |
| Starling | CMake, native library build and renderer integration |
| Pojav-based custom launchers | Targeted launch, compatibility and native performance improvements |
| Prism Launcher | Instances, modpacks, versions and libraries |
| MultiMC | Instance isolation, launch configuration and libraries |
| HMCL | Version/download management and mod-loader installers |
| ATLauncher | Modpack install/configuration |
| GDLauncher | Modpack and instance management |
| Modrinth App | Mods, resource packs and modpacks |
| CurseForge Launcher | Modpack import/export and installation |
| Technic Launcher | Modpack management and installation |
| Legacy Launcher | Legacy version compatibility and launch configuration |

### 8.2 Target modules

The following 53 modules define the target scope. A module name in this list is
a responsibility boundary, not proof that its implementation is complete.

**A. Java Core**
1. Java Runtime Engine
2. JVM Launch Engine
3. Java Process Manager
4. JVM Arguments Engine
5. Classpath Engine
6. Java Environment Manager

**B. Native Core**
7. JNI Native Engine
8. Native Library Manager
9. Native Runtime Loader
10. Android Surface Manager
11. Native Process Bridge

**C. Rust Core**
12. Engine Configuration
13. Launch Validation
14. Launch Planning
15. Library Validation

**D. Game Management**
16. Version Manager
17. Instance Manager
18. Library Manager
19. Asset Manager
20. Download Manager
21. Game Directory Manager
22. Game Process Manager

**E. Mod Loader Core**
23. Forge Engine
24. NeoForge Engine
25. Fabric Engine
26. Quilt Engine
27. OptiFine Installer
28. Cleanroom Engine
29. Modpack Engine

**F. Graphics Core**
30. Renderer Manager
31. OpenGL Engine
32. EGL Engine
33. Vulkan Engine
34. GL4ES Backend
35. MobileGlues Backend
36. Zink / Kopper Backend
37. ANGLE Backend
38. VirGL Backend
39. Freedreno Backend
40. Panfrost Backend

**G. Input and Audio Core**
41. GLFW Engine
42. Touch Input Engine
43. Gamepad Engine
44. Keyboard / Mouse Engine
45. OpenAL Audio Engine

**H. Launcher Services**
46. Account Manager
47. Authentication Engine
48. Controls Manager
49. Crash Handler
50. Log Manager
51. Configuration Manager
52. Update Manager
53. Resource Pack Manager

### 8.3 Non-negotiable integration rules

1. Pojav is the primary Android Java launch reference; Amethyst and FCL
   inform Android backend design.
2. Prism, MultiMC and HMCL inform game/instance/version/library management.
3. Mojo informs Controls UI and input mapping only. Keep SJ's existing GLFW
   bridge; do not load or initialize Mojo's `mojort` native bridge.
4. Starling and Horizon inform CMake/native/renderer architecture.
5. Keep `SJNativeLauncher.cpp` and `SJNativeRuntime.cpp`.
6. Extend the existing `sj-rust-engine`; do not create a competing Rust engine.
7. Keep Java Core, Rust Core and C++ Native Core behind explicit, versioned
   contracts. Rust must not become a second JVM launcher.
8. Package only compatible Components and Runtime payloads. Pin upstream
   revisions, verify hashes, preserve licenses/notices and avoid bundling an
   entire reference launcher.
9. Avoid duplicate Java classes, XML resources, JNI entry points and launch
   controllers.
10. Preserve the current working launch path until the replacement path passes
    build, packaging and device regression gates.

### 8.4 Required ownership and execution flow

- Java Core owns Android lifecycle, runtime selection, launch request creation,
  JVM argument assembly and the authoritative launch orchestration.
- Rust Core owns deterministic configuration validation, launch planning and
  library validation. It returns structured results; it does not create a JVM.
- C++ Native Core owns JNI entry, native library/runtime loading, JVM creation
  and native platform/renderer bridges.
- Android Backend owns storage, Activity/surface lifecycle, permissions and
  platform-specific input routing.
- Game Management and Mod Loader modules own version/instance/library/asset
  state and loader installation workflows.
- Renderer Core owns backend capability checks, loading and EGL/Vulkan context
  lifecycle, separate from JVM argument construction.
- Input/Audio owns SJ GLFW input and audio integration. Mojo UI must adapt to
  these SJ-owned interfaces.

Canonical flow:
`UI -> SJHybridCore -> Java Core -> Rust validation/planning contract ->
Java launch plan -> NativeLaunchBridge -> SJNativeLauncher.cpp ->
SJNativeRuntime.cpp / renderer / GLFW`.

The Rust contract is a target boundary, not a claim of current Android JNI
integration. Keep the existing Java-to-native path authoritative until a Rust
Android bridge is separately built and validated.

### 8.5 Implementation order

1. Freeze interfaces and audit existing call sites against the 53-module map.
2. Complete Java Core ownership and process/environment/JVM-argument services.
3. Define Rust request/result/error contracts; add Android ABI integration only
   after a safe JNI ownership and build design exists.
4. Complete native library/runtime loading and Android surface lifecycle.
5. Consolidate version, instance, library, asset, download and directory
   management behind Core facades.
6. Complete Forge, NeoForge, Fabric, Quilt, OptiFine, Cleanroom and modpack
   workflows without parallel launch pipelines.
7. Complete renderer capability/context gates; do not mark unsupported
   VirGL/Freedreno/Panfrost paths ready without their missing context bridge.
8. Finish Mojo Controls editor/gamepad parity through SJ GLFW; integrate audio.
9. Complete accounts/authentication, configuration, update, crash/log and
   resource-pack services.
10. Run static, unit, ARM64 Gradle, CMake/NDK, APK packaging and device
    regression gates before marking modules complete.

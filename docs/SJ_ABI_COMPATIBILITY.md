# SJ Launcher Android ABI Compatibility

## Source-level ABI contract

The launcher source, Gradle configuration, Java runtime selection, JNI bridge and CMake targets must remain compatible with these Android process ABIs:

- `arm64-v8a` — ELF64 / AArch64
- `armeabi-v7a` — ELF32 / ARM
- `x86` — ELF32 / Intel 80386
- `x86_64` — ELF64 / AMD64

Do not add a global `abiFilters` restriction to the application. CMake builds for the ABI selected by the Android Gradle Plugin. Runtime/JNA/ELF validation must use the ABI of the current application process, not simply `Build.SUPPORTED_ABIS[0]`; 32-bit processes on 64-bit devices must receive 32-bit payloads.

## Zalith Launcher 2 payloads

Pinned upstream source: `ZalithLauncher/ZalithLauncher2`  
Pinned commit: `9b30582b93badf8064d6e3958960c45b5c7c9e2b`

- Components JAR/XML assets are architecture-independent.
- JNA native payloads are staged for all four ABIs and only the current process ABI is copied into the private runtime directory. The installed JNA ELF is checked against the process ABI.
- Java 8, 17 and 21 have upstream runtime archives for all four ABIs.
- Java 25 has ARM64, ARM32 and x86_64 archives. The pinned upstream source does not publish Java 25 for x86; that runtime/ABI combination must report unavailable rather than install a mismatched binary.
- The Gradle sync task writes the component/runtime manifests and upstream commit marker after successful downloads. Its up-to-date check verifies the selected ABI scope and staged files so completed payloads are not downloaded again on every build. A universal APK build (no `sj.targetAbi` property) stages all four ABIs; a single-ABI build must pass the matching `-Psj.targetAbi=<abi>` alongside the AGP ABI selector to avoid packaging other architectures' JRE payloads.

## Source-level implementation

- `JavaRuntimeManager` is the single source of truth for current-process ABI selection and ELF machine mapping. Horizon engine eligibility now checks the current process ABI and recognizes all four supported ABIs.
- `RuntimeCompat`, `SJRuntimeInstaller` and `MinecraftNativeLibraryValidator` validate ELF class and machine against that process ABI.
- `SJGitHubComponentDownloader` stages ABI-matched JNA and selects the correct JRE archive/cache.
- `SJRuntimeBootstrap` derives native search paths from the selected JVM layout; it does not inject ARM-only paths.
- JNI/CMake sources build for the ABI selected by AGP. `CMakeLists.txt` now explicitly accepts only the four supported Android ABIs and fails fast for an unlisted ABI. The SJExec ARM64 locator is compiled only for ARM64; other ABIs use its generic linker-symbol lookup path. The native launcher intentionally skips its ELF64 dependency walker for ELF32 libraries and leaves their dependency resolution to Android's linker.
- The optional Rust shadow validator is currently packaged for ARM64 only. It is diagnostic-only and must not block the Java/JNI launch path on the other ABIs.

## Native payload and renderer caveats

The `syncSjRendererLibraries` Gradle task stages the pinned GL4ES library and its license from `SJLauncherDev/SJLibraries` commit `2a5d9417f6e5f650bb01342d31f9610d12245123` into all four `jniLibs` ABI directories. The `jniLibs` tree also contains the Horizon/Starling support libraries for all four ABI directories. The optional `libsj_horizon_installer.so` is currently present only under ARM64. GL4ES is the default renderer bundle and is staged for all four ABIs during the build. ANGLE, Krypton, MobileGlues and Mesa/Zink directories in the current SJLibraries source are placeholders without complete native binaries, so those optional backends remain unavailable until their per-ABI payloads are built and published. Renderer backends are loaded by exact native-library name and require a matching binary for the current ABI; source-level ABI support does not imply that every renderer backend has a complete four-ABI binary bundle.

Do not copy a native `.so` from one ABI directory into another. Each ABI needs a separately built or upstream-published binary with a matching ELF machine and class.

## CI policy

The current GitHub Actions job intentionally builds/packages ARM64 only to keep the APK verification job fast. This is a build-time choice, not a source-level ABI restriction. The four-ABI source mapping has unit coverage, but complete four-ABI APK builds and device/emulator tests have not yet been performed.

## Acceptance gates

1. No application-wide ARM64-only ABI filter.
2. Current-process ABI detection is used consistently for Java, JNA and native ELF validation.
3. JRE/JNA payload selection never crosses ABI boundaries.
4. CMake and every required packaged native dependency must exist for the selected ABI.
5. CI must fetch Git LFS payloads, validate the ELF class/machine of every checked-in `.so` in all four ABI directories, run Java unit tests, and pass the ARM64 APK plus instrumentation APK build.
6. Each additional ABI is marked build-verified only after a separate ABI-specific compile/package check; device support requires an actual device/emulator launch test.

Status: source-level ABI mapping, CMake ABI allowlist, runtime/JNA selection, and unit coverage are committed. CI and runtime installation still require verification. Java 25 x86 and the optional ARM64-only Horizon installer library remain explicit payload limitations.

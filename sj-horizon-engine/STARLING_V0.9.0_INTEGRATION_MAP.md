# Starling v0.9.0 integration map

## Pinned upstream

- Project: https://github.com/starling-client/starling
- Tag: `v0.9.0`
- Commit: `ff303502a4f7982551a0e0d3622d9268efe9e829`
- Android entry crate: `crates/horizon-android`
- Android crate output: `cdylib`, library name `horizon_android`
- Android crate points at `crates/horizon-client/src/android_lib.rs`
- Android native activity layer uses `winit 0.30.13` with Android NativeActivity support and `jni 0.21.1`.

## SJ module ownership map

| SJ module | Upstream responsibility to study/adapt | SJ integration boundary |
|---|---|---|
| `SJHorizonCore` | `horizon-core`, `horizon-client`, `horizon-engine-slots` | Lifecycle and shared engine contracts; no Java runtime ownership |
| `SJStarlingHost` | `horizon-android`, Starling Android host classes | Android Activity/NativeActivity hosting; keep existing host until parity is proven |
| `SJHorizonBridge` | `horizon-android` JNI entry points and Java native declarations | Stable JNI contract; preserve current exported names until verified |
| `SJHorizonGraphics` | `horizon-client-render`, `horizon-shaders` | Graphics and GPU integration; do not mix with SJ Java renderer libraries |
| `SJHorizonInput` | `horizon-client-input`, Android input hooks in `horizon-client` | Touch, gamepad, keyboard and window input; keep SJ GLFW bridge separate |
| `SJHorizonModAPI` | `horizon-mod-api`, `horizon-mod-points`, `horizon-mod-render`, `horizon-mod-host`, `horizon-mod-package` | Versioned native-mod boundary; no old `.hnmod` compatibility assumption |
| `SJHorizonCompatibility` | Minecraft/version gates and Horizon compatibility metadata | Validate supported game versions and native ABI; do not absorb `sj-rust-engine` |
| `SJHorizonDiagnostics` | Horizon crash/startup reporting and Android host diagnostics | Report native startup and failure states to SJ UI |

This is a responsibility map, not a statement that upstream files have been copied.

## Integration sequence

1. Verify the exact upstream v0.9.0 Android source and its exported JNI/NativeActivity symbols.
2. Compare upstream Android host Java classes against SJ's modified host classes.
3. Verify every ABI payload as a real ELF file, including SHA-256, SONAME, NEEDED entries and exported symbols.
4. Build a minimal adapter for one ABI and test launch/first-frame/failure reporting.
5. Expand to `armeabi-v7a`, `x86`, and `x86_64` only after the arm64 adapter is validated.
6. Add native title-screen-ready handoff separately; a first rendered frame is not proof that the Minecraft title screen is ready.

## Licensing and provenance

- Starling v0.9.0 root project license: MIT. Preserve the upstream copyright and license notice for any copied or adapted portions.
- The upstream `THIRD_PARTY_NOTICES.md` and per-component license files remain applicable. The root MIT license does not replace third-party terms.
- Review the exact source files and dependency graph before copying code or binaries.
- Do not import Sunrise v0.9.1 material or its additional terms as part of this v0.9.0 integration.
- Do not overwrite SJ's current Horizon LFS pointer files with unverified payloads.

## Current status

- Module directory scaffolding exists.
- Upstream v0.9.0 Android crate and license metadata have been identified.
- No Starling source or native binary has been copied by this mapping step.
- No Gradle/Cargo dependency has been switched yet.
- No build or ABI runtime test has been claimed.

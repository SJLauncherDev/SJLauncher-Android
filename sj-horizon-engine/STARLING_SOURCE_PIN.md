# Starling v0.9.0 source pin and build compatibility

## Immutable source identity

- Upstream: https://github.com/starling-client/starling
- Release tag: `v0.9.0`
- Resolved commit: `ff303502a4f7982551a0e0d3622d9268efe9e829`
- Android crate: `crates/horizon-android`
- Android cdylib name: `horizon_android`
- Android crate source entry: `crates/horizon-client/src/android_lib.rs`
- Root license: MIT, Copyright (c) 2026 Ludovic Marie and the Horizon contributors.
- Required notice source: upstream `LICENSE`, `THIRD_PARTY_NOTICES.md`, and per-component license files.

The tag resolves directly to the commit above. Integrations must use this immutable commit, not a moving branch or tag name alone.

## Source dependency boundary

The Android crate is not a standalone Rust crate. Its manifest uses workspace settings and local path dependencies including:

- `horizon-client` with `horizon-extras`
- `horizon-engine-slots`
- `horizon-mod-api`, `horizon-mod-points`, and `horizon-mod-render`
- `horizon-mod-host` and `horizon-mod-package`
- Android `winit 0.30.13` and `jni 0.21.1`

The upstream workspace also patches crates.io with source trees under `third_party/`, including patched `wgpu-hal`, `winit`, `android-activity`, `naga`, and `libmimalloc-sys`. Therefore copying only `crates/horizon-android` or only `android_lib.rs` will not produce a buildable integration. The workspace dependency graph and those patched sources must be retained or replaced with separately verified equivalent versions.

## Upstream Android build facts

Verified from the v0.9.0 workspace and `packaging/android/build_apk.py`:

- Rust workspace edition: 2024.
- Workspace Rust minimum: 1.95.
- Android minimum SDK: 26; target SDK: 35; platform used by the upstream packager: 36.
- Upstream NDK pin: 28.2.13676358.
- Four declared Android targets: `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
- The native build applies 16 KB maximum page-size alignment and an emulated-TLS configuration.
- The packager builds with `rust-src` and `-Zbuild-std=std,panic_unwind`; it sets `RUSTC_BOOTSTRAP=1`.
- The Android crate's default feature set includes audio.

These requirements differ from SJ's currently configured NDK 29.0.14206865 and Java 17 baseline. Do not silently change SJ's global Android toolchain. First isolate the Starling native build in its own reproducible build task/container, then verify whether its outputs can be packaged by the existing Android app build.

## Integration decision gate

Do not add a partial Rust workspace, replace the existing native libraries, or alter Gradle/CI yet. Before source import:

1. Choose a reproducible source-retention method for the complete pinned workspace (vendored source or a pinned submodule).
2. Verify all upstream third-party license files and compare them with SJ's existing third-party inventory.
3. Inspect the complete workspace build graph and build script for any additional generated inputs or network downloads.
4. Build the upstream v0.9.0 Android crate independently for arm64 first.
5. Verify the resulting ELF class, machine, SONAME, NEEDED closure, exported JNI/NativeActivity symbols, and SHA-256.
6. Only then wire the artifact into SJ's native packaging; retain the existing four-ABI support requirement.

## SJ compatibility constraints

- Keep the Java/JVM Minecraft launch path independent from Horizon.
- Keep the SJ GLFW input bridge; do not load Mojo's native `mojort` bridge.
- Preserve existing JNI names until the source and Java declarations are reconciled.
- A first frame is not a Minecraft title-screen-ready signal.
- Do not overwrite the current Git LFS pointer payloads with unverified binaries.
- Do not import Starling v0.9.1 or Sunrise-specific additions into this v0.9.0 pin.
- No APK build, runtime launch, or ABI verification is claimed by this source-pin record.

## Status

This file records a verified upstream source pin and the minimum build/dependency boundary. It does not claim that Starling source has already been vendored or compiled in SJLauncher.

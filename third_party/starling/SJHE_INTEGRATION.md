# Starling integration boundary for SJLauncher

## Verified upstream baseline

- Upstream: https://github.com/starling-client/starling
- Required release: `v0.9.0`
- Required tag commit: `ff303502a4f7982551a0e0d3622d9268efe9e829`
- Upstream license: MIT (retain `LICENSE` and applicable notices)
- Minecraft target: Java Edition 26.3
- Protocol: 777
- Data version: 5023

A recursive Git tree comparison was performed against the exact v0.9.0 commit.
The vendored tree contains 12,919 entries; the upstream tree contains 12,916.
Of the 12,912 shared paths, 12,909 blob/tree entries have identical Git object
IDs. The only upstream path differences are four files under
`crates/horizon-mod-api-gen/src/build/vocab_boundary/`; the vendored copy has
the seven SJHE bridge/integration entries documented below. The three
non-identical shared tree IDs are parent directory trees affected by those
nested differences, not evidence of three changed source files.

Do not refresh this tree from the upstream default branch. Re-run the exact-tag
comparison after any source changes.

## SJLauncher boundary

`sjhe-bridge/` is a small Cargo package that depends on the vendored
`horizon-protocol` and `horizon-core` crates and exports a stable C ABI.
It deliberately does not add Starling's desktop launcher, NativeActivity,
rendering stack, or unrelated workspace applications to SJLauncher.

The current bridge exposes only:
- bridge ABI revision;
- Minecraft protocol version;
- Minecraft data version;
- Minecraft version string.

This is an identity/compatibility foundation, **not** complete network,
login, packet, world, gameplay, or renderer integration.

## Build boundary

The bridge package declares Rust 1.95 or newer. Build and test it from the
repository root:

```sh
cargo test --manifest-path third_party/starling/sjhe-bridge/Cargo.toml
cargo build --release --manifest-path third_party/starling/sjhe-bridge/Cargo.toml
```

Android cross-compilation and APK packaging are not yet enabled. They must be
wired to SJLauncher's Gradle/CMake build with per-ABI Rust targets and verified
before Java loads the shared library.

## Pruning status

The vendored source is now confirmed against the exact v0.9.0 tag at the Git
object level, apart from the explicitly listed missing upstream files and the
SJHE bridge additions. This comparison does **not** establish which individual
source files are unnecessary for Android.

The protocol crate has transitive path dependencies, including
`horizon-core`, `horizon-world`, `horizon-assets`, `horizon-threads`,
`horizon-guest-stack`, and `horizon-mod-runtime`. Workspace manifests,
build scripts, generated files, target-specific dependencies, and patched
third-party crates must be included in the dependency closure.

Do not delete source files or third-party dependencies until the isolated
bridge passes Cargo metadata, tests, and Android ARM64 compilation with the
pruned tree. Preserve the upstream MIT license and all applicable notices.

## Android native bridge loading

The optional Android shared library is named `libsjhe_starling_bridge.so`.
The CI workflow builds the ARM64 artifact for `aarch64-linux-android` and
uploads it as `sjhe-starling-bridge-android-arm64`.

To package a downloaded ARM64 artifact in an Android build, place it at:

```
app/src/main/jniLibs/arm64-v8a/libsjhe_starling_bridge.so
```

Android Gradle Plugin discovers this standard JNI library directory. The
packaging configuration preserves the bridge ELF symbols. The Java class
`SJHEStarlingNativeBridge` attempts to load the library and exposes an
availability/status diagnostic through `SJHE_26_3_Adapter`. Missing native
libraries are treated as unavailable, not as fatal startup errors.

**Important limitation:** the current Rust library exports a C ABI metadata
surface. It does not yet export JNI entry points, packet/session APIs, world
services, or gameplay/rendering integration. Successful library loading is
not proof of Minecraft 26.3 runtime compatibility. Those features require
separate implementation and validation.


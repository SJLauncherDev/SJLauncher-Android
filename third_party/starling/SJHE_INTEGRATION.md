# Starling integration boundary for SJLauncher

## Upstream baseline

- Upstream: https://github.com/starling-client/starling
- Required release: `v0.9.0`
- Required tag commit: `ff303502a4f7982551a0e0d3622d9268efe9e829`
- Upstream license: MIT (retain `LICENSE` and applicable notices)
- Minecraft target: Java Edition 26.3
- Protocol: 777
- Data version: 5023

The vendored source must be verified against the exact upstream tag before any
source refresh or pruning. Do not silently update it from the upstream default
branch.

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

Build the bridge package with Rust 1.95 or newer from this directory:

```sh
cargo test --manifest-path third_party/starling/sjhe-bridge/Cargo.toml
cargo build --release --manifest-path third_party/starling/sjhe-bridge/Cargo.toml
```

Android cross-compilation and APK packaging are intentionally not enabled by
this initial boundary. They must be wired to SJLauncher's Gradle/CMake build
with per-ABI Rust targets and verified before Java loads the shared library.

## Pruning policy

Do not delete files from the vendored Starling tree merely because they appear
unrelated. The protocol crate has transitive path dependencies, including
`horizon-core`, `horizon-world`, `horizon-assets`, `horizon-threads`,
and `horizon-mod-runtime`. Remove files only after dependency-closure,
build-script, generated-source, license, and notice checks prove they are not
needed. Preserve upstream license and third-party notices.

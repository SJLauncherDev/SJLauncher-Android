# SJ Horizon Engine (SJHE)

Unified hybrid engine architecture for SJLauncher-Android.

## Backends
- **Java**: existing JVM/LWJGL and loader ecosystem.
- **Native Horizon**: upstream Horizon runtime behind a separately validated Android host.

## Shared services
Session orchestration, backend policy, compatibility manifests, input/controls, storage leases and diagnostics.

## Rules
- One backend owns a session.
- Java/LWJGL renderers and Horizon wgpu renderers stay isolated.
- Unknown compatibility is unsupported.
- Keep the existing Starling NativeActivity/JNI bridge until callback and lifecycle parity is proven.
- This scaffold is not a working native runtime and does not bundle Minecraft game files.

See ARCHITECTURE.md and MIGRATION.md.

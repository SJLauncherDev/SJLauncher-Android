# Architecture overview

| Path | Role |
| --- | --- |
| `app/` | Android application, Java sources, JNI code and assets |
| `app/src/main/jni/` | CMake native code: launcher, runtime, renderer and AWT bridge |
| `forge_installer/` | Forge and NeoForge installer Java agents |
| `glfw/` | GLFW submodule |
| `sj-rust-engine/` | Optional Rust native library |
| `sj-horizon-engine/` | Horizon-related Rust crates and notes (in development) |
| `mojo-controls/` | Imported controls source, not yet enabled in the Android build |
| `tools/` | Audit and verification scripts |

More detail: [docs/SJ_HYBRID_ENGINE_ARCHITECTURE.md](docs/SJ_HYBRID_ENGINE_ARCHITECTURE.md).

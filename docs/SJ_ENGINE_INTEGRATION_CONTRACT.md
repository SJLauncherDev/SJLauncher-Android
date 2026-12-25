# SJ Hybrid Core Engine — Integration Contract

Status: **Phase 1 contract specification**  
Contract version: **1**  
Target branch: `backup`  
Last reviewed: 2026-12-21

## 1. Purpose

Define one stable boundary between the existing Android Java launcher, the Rust validation/planning library, and the existing C++ JNI/JVM launcher.

This document is a specification. It does not claim that Rust is already linked into Android or that this contract is implemented in JNI.

## 2. Authoritative ownership

| Layer | Owns | Must not own |
|---|---|---|
| Android UI / `SJHybridCore` | User intent, selected account/instance/runtime/renderer, orchestration | A second launch implementation |
| Java Core / `SJLaunchEngine` | Runtime resolution, metadata, classpath/JVM/game arguments, final validation, launch decision | Native JVM internals |
| Rust Core / `sj-rust-engine` | Deterministic validation, path/library checks, launch-plan analysis, structured diagnostics | Starting a JVM, downloading/installing files, changing process environment, renderer activation |
| C++ / `SJNativeLauncher.cpp` | JNI boundary, JVM create/reuse, native loading, main-class invocation | Version metadata, mod-loader installation, account logic |
| C++ / `SJNativeRuntime.cpp` | Runtime native helpers such as environment, dlopen and working-directory operations | A second launch coordinator |

The existing launch route remains authoritative:

`UI → SJHybridCore → SJLaunchEngine → NativeLaunchBridge → SJNativeLauncher.cpp → JVM`

Rust is an optional validation/planning participant. It is not inserted as a second JVM launcher.

## 3. Versioned request contract

The first integration contract uses a versioned, immutable launch snapshot. The eventual Android adapter may serialize this snapshot for Rust, but the serialization/FFI mechanism is deliberately not prescribed until the Rust library and Android ABI are built and tested.

Required logical fields:

| Field | Type | Meaning |
|---|---|---|
| `contract_version` | unsigned integer | Must equal `1` |
| `request_id` | string | Per-request correlation ID; no account secrets |
| `java_home` | path string | Selected runtime home |
| `java_executable` | path string | Resolved Java executable |
| `jvm_library` | path string | Resolved `libjvm.so` |
| `game_directory` | path string | Resolved instance game directory |
| `natives_directory` | path string | Extracted native library directory |
| `minecraft_version` | string | Resolved Minecraft version ID |
| `renderer_id` | string | Canonical SJ renderer ID |
| `classpath_entries` | array of path strings | Ordered, already-resolved classpath entries |

Optional diagnostic fields may include Android API level, ABI, Java major version, and a build identifier. These fields must never be used to silently select or install a different runtime.

### Explicitly excluded from the Rust request

- Microsoft/Ely.by access tokens, refresh tokens, account identifiers or credentials.
- Raw UI objects, Android `Context`, Activity, Views, or Parcelable objects.
- Unresolved download URLs or installer metadata.
- Arbitrary shell commands or environment-variable mutation requests.
- JVM/game argument arrays. Java remains the sole owner and builder of those arguments in contract v1.

## 4. Versioned result contract

Rust returns a structured validation/planning result; it does not launch the game.

Required logical fields:

| Field | Type | Meaning |
|---|---|---|
| `contract_version` | unsigned integer | Echoes request contract version |
| `request_id` | string | Echoes the request ID |
| `accepted` | boolean | Rust validation result |
| `normalized_renderer_id` | string | Canonical renderer identifier, if recognized |
| `errors` | array | Stable error code + human-readable diagnostic |
| `warnings` | array | Non-fatal diagnostic messages |

Stable error-code families: `INVALID_CONTRACT`, `MISSING_RUNTIME`, `MISSING_JVM_LIBRARY`, `MISSING_GAME_DIRECTORY`, `MISSING_NATIVES_DIRECTORY`, `MISSING_CLASSPATH_ENTRY`, and `UNSUPPORTED_RENDERER`.

The Rust result must not contain executable commands. It may contain normalized path metadata and diagnostic information only.

## 5. Validation responsibilities

Java performs the final launch validation before calling `NativeLaunchBridge`. Rust validation must be deterministic and side-effect free.

- Java resolves the selected runtime and owns Java-version compatibility decisions.
- Rust verifies that supplied paths and ordered classpath entries exist and that required values are internally consistent.
- Java remains authoritative for renderer IDs and compatibility with the currently registered renderer implementations.
- C++ remains authoritative for JNI/JVM creation, reuse, native library loading, and Minecraft main invocation.
- A Rust error must be mapped to a user-readable diagnostic; it must not trigger an automatic runtime download or renderer switch.

## 6. Rollout and compatibility gates

1. Keep Rust standalone and run its unit tests independently.
2. Add contract model types and tests without changing the Android launch path.
3. Add an Android adapter only after the contract types and serialization/ABI have been reviewed.
4. Initially run Rust in **shadow-validation mode**: compare Rust diagnostics with Java validation and log mismatches; do not block launches.
5. Enable Rust as a launch gate only after parity tests cover supported runtimes, classpaths, native directories, renderers, and invalid inputs.
6. Preserve a Java-only fallback until ARM64 build, APK packaging, and real-device launch tests pass.
7. Never introduce a Rust-created JVM, second JNI entry point, or parallel native launcher.

## 7. Required acceptance tests

- Contract version mismatch is rejected with `INVALID_CONTRACT`.
- Missing runtime, JVM library, game directory, natives directory, and classpath entries produce stable errors.
- Valid runtime and ordered classpath are accepted without reordering.
- Unknown renderer IDs are reported; Rust does not silently substitute another renderer.
- Repeated validation of the same snapshot has no filesystem side effects.
- Rust validation never launches a process, creates a JVM, downloads files, or mutates environment variables.
- Java-only launch remains available when Rust is absent or disabled.
- Android ARM64 build and device tests are required before declaring the bridge integrated.

## 8. Current implementation status

At the reviewed `backup` HEAD, `SJHybridCore` delegates to `SJLaunchEngine`, `NativeLaunchBridge` calls the existing native `nativeLaunch` method, and `SJNativeLauncher.cpp` owns JVM creation/reuse and main-class invocation. The Rust crate contains standalone configuration, runtime, classpath, library, renderer, and launch-plan modules. No Android Rust JNI/FFI bridge is established by this contract.

**Do not mark Rust↔Android integration complete until the adapter is implemented, built, packaged, and tested on an ARM64 Android device.**


## 9. Java snapshot adapter status (Phase 2)

The Android Java source now defines `SJLaunchContractSnapshot` and
`SJLaunchContractAdapter`. `SJHybridCore.createLaunchContractSnapshot(...)`
exposes the immutable snapshot builder. It resolves the existing Java runtime
executable/JVM library, preserves classpath order, and normalizes renderer IDs
using `SJLaunchEngine.Renderer`. Account tokens, usernames, JVM arguments, and
game arguments are intentionally excluded.

This adapter only creates a Java object. It does **not** serialize to Rust,
load a Rust library, invoke JNI/FFI, or participate in the launch path. Rust
validation and Java snapshot parity have not yet been executed. Keep Java as
the authoritative validator and launcher.


## 10. Phase 3 test and shadow-validation gate

The Rust contract validator now has fixture-backed unit tests for valid requests,
contract version and request ID checks, runtime/JVM/game/natives/classpath
failures, empty version/classpath, canonical renderer IDs, stable error codes,
classpath ordering, request immutability, and read-only behavior.

A dedicated GitHub Actions workflow runs:

```sh
cargo test --manifest-path sj-rust-engine/Cargo.toml --all-targets
```

The first recorded run on the `backup` branch completed successfully: **21
passed, 0 failed** (14 contract tests plus 7 existing crate tests).

**Android shadow execution is not connected yet.** The Java adapter currently
builds an immutable snapshot only; it does not call Rust or JNI/FFI. The
validated rollout remains: add a reviewed transport/FFI boundary, run Rust in
non-blocking shadow mode, compare stable error codes with Java diagnostics,
collect mismatch logs without secrets, and retain Java-only launch as fallback.


## 11. Phase 4 — Android C ABI and JNI shadow adapter

The Rust crate now builds both an rlib and a cdylib. The exported C ABI is
versioned separately from the launch contract and accepts a borrowed
`SjLaunchRequestV1` structure with UTF-8 strings and an ordered classpath
pointer array. The validator returns a stable diagnostic bitmask; it does not
return launch instructions or perform side effects.

The Android JNI adapter is implemented in `SJContractBridge.cpp`. It converts
Java UTF-16 strings to UTF-8, validates classpath array shape, dynamically
resolves the Rust C ABI symbols, checks ABI/contract versions, invokes only the
validator, and returns a diagnostic mask. Missing Rust library and ABI mismatch
have separate negative status values.

Java exposes this through
`NativeLaunchBridge.validateContractShadow(...)` and
`SJHybridCore.validateLaunchContractShadow(...)`. The method is opt-in and is
not called from `SJHybridCore.launch()`. The native library is optional:
Gradle packages the ARM64 Rust cdylib when the cross-compiled output exists;
otherwise the app retains the existing Java-only launch behavior.

The Android ARM64 CI workflow uses Rust target
`aarch64-linux-android` and NDK `29.0.14206865`, then attempts the ARM64
debug APK build with the optional Rust library staged. Host tests and the
Android ARM64 shared-library cross-build have passed. Full Gradle/APK and
runtime-device verification remain separate acceptance gates until their
workflow results and device tests are recorded.

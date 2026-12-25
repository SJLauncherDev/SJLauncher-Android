# SJ Horizon Engine

A dedicated source workspace for SJ Launcher's Horizon/Starling native engine integration.

This directory is intentionally separate from `sj-rust-engine/`. The latter remains the existing SJ Java-runtime validation and launch-plan helper; it is not renamed or repurposed as the Horizon native engine.

## 11 modules

### Platform and engine foundation
- `SJHorizonCore/` — engine lifecycle, session ownership, and core contracts.
- `SJStarlingHost/` — Android host integration for the Starling runtime.
- `SJHorizonBridge/` — JNI/native-to-Android boundary and stable bridge contracts.

### Game services
- `SJHorizonRuntime/` — runtime discovery, validation, and lifecycle contracts.
- `SJHorizonNetwork/` — network request and download coordination contracts.
- `SJHorizonAssets/` — asset/index validation and asset lifecycle contracts.

### Rendering and interaction
- `SJHorizonGraphics/` — graphics, renderer, EGL, and GPU integration.
- `SJHorizonInput/` — input, window, and controller integration.

### Extensibility and support
- `SJHorizonModAPI/` — Horizon native-mod API boundary and compatibility metadata.
- `SJHorizonCompatibility/` — Minecraft/Horizon version and launch compatibility checks.
- `SJHorizonDiagnostics/` — startup state, crash, and diagnostic reporting.

## Source crate

The Rust crate in `src/` contains the platform-neutral module contracts and registry for all 11 modules. The module folders above are the corresponding subsystem boundaries for implementation and documentation.

## Integration rules

- Keep the Java/JVM launcher path independent from the Horizon native path.
- Preserve existing JNI names and native library names until compatibility is verified.
- Do not treat Git LFS pointer files as usable ELF libraries.
- Validate native payloads and checksums for each supported ABI: `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
- Import or update Starling components only after source provenance, API compatibility, and third-party licenses are reviewed.

## Implementation status

All 11 module boundaries have platform-neutral Rust lifecycle contracts in `src/`:

| Module | Contract status | Dependency |
|---|---|---|
| SJHorizonCore | Module manager, dependency ordering, rollback | None |
| SJStarlingHost | Session lifecycle adapter | SJHorizonCore |
| SJHorizonBridge | Session lifecycle adapter | SJHorizonCore, SJStarlingHost |
| SJHorizonRuntime | Session lifecycle adapter | SJHorizonCore |
| SJHorizonNetwork | Session lifecycle adapter | SJHorizonRuntime |
| SJHorizonAssets | Session lifecycle adapter | SJHorizonNetwork |
| SJHorizonGraphics | Session lifecycle adapter | SJHorizonBridge |
| SJHorizonInput | Session lifecycle adapter | SJHorizonBridge |
| SJHorizonModAPI | Optional session lifecycle adapter | SJHorizonRuntime, SJHorizonAssets |
| SJHorizonCompatibility | Optional session lifecycle adapter | SJHorizonModAPI, SJHorizonGraphics |
| SJHorizonDiagnostics | Session lifecycle adapter | SJHorizonCore |

The adapters expose backend traits, session-scoped initialize/shutdown operations, health/error state, and mock-backed unit tests. The registry validates required module registration and declared dependency consistency.

**Not yet implemented or verified:** concrete Android/Starling backend bindings for every module, native title-screen-ready callback, real device lifecycle tests, native ELF payload validation, and four-ABI runtime verification. These Rust contracts do not by themselves launch Minecraft or provide production graphics/input/network implementations.


## Unified module health reporting

ModuleManager::health_report() returns an EngineHealthReport with one normalized snapshot for every registered module. Lifecycle adapters map their local state into the shared core ModuleState, so callers do not need to import module-specific health enums.

- Healthy: every registered module reports Ready.
- Degraded: at least one module reports Unavailable, with no failed or uninitialized modules.
- Uninitialized: the registry is empty or at least one module has not reported initialization.
- Failed: at least one module reports Failed, provided no module remains Uninitialized.

This report reflects adapter-reported lifecycle state; it does not independently probe Android, JNI, GPU, network, or Starling backends.


## Failure tracing

The core manager retains the most recent initialization or shutdown `FailureTrace`. Initialization traces identify the failed module, its transitive dependents, the original error, and any rollback failures. Shutdown traces list failed callbacks. If a shutdown callback fails, the manager stops unwinding at that module, keeps it and all not-yet-stopped dependencies tracked as active, and leaves the manager retryable; a later shutdown call can safely retry without double-stopping modules already shut down. `SJHorizonDiagnostics::format_failure_trace` converts a trace into a readable diagnostics entry. This is lifecycle-level tracing; native crash stacks and Android log collection still require platform backend integration.


## Lifecycle performance monitoring

`ModuleManager::lifecycle_timings()` exposes per-module callback durations measured with a monotonic clock. Records distinguish initialization, rollback, and shutdown, including failed callbacks. A new initialization or shutdown attempt replaces the previous timing set. `SJHorizonDiagnostics::format_lifecycle_timings()` renders the records and identifies the slowest callback. Measurements cover Rust lifecycle callbacks only; they do not yet measure Android startup, external JNI work, GPU initialization, network transfer, or Minecraft time-to-title-screen.


## Dependency graph validation

`ModuleManager::validate_dependencies()` checks the registered graph without running lifecycle callbacks. Its report lists every missing dependency edge and all modules participating in detected dependency cycles. `SJHorizonDiagnostics::format_dependency_report()` renders the findings for a diagnostics UI or log. Validation reports graph structure only; it does not prove that platform backends or native libraries are available.


## Module recovery manager

ModuleManager::recover_module(failed_id, context) performs targeted recovery while the manager is running. It identifies the failed module and all transitive dependents, shuts down the affected running set in reverse dependency order, and reinitializes it in stable dependency order. The returned RecoveryReport records affected modules, shutdown/reinitialization failures, rollback failures, and whether recovery or restoration succeeded. If shutdown fails, modules whose shutdown completed are restarted; if reinitialization fails, partially restarted modules are stopped and the prior running set is restored where possible. Failed restoration is explicitly reported through the recovery report and the manager's failure trace. Recovery callbacks are included in lifecycle timing records.

Recovery ordering is deterministic for a fixed registered dependency graph. If rollback shutdown fails, the manager preserves still-active modules in its initialized set and avoids double-initializing them; the report marks restoration incomplete. Unit tests cover successful transitive recovery, failed reinitialization, rollback-shutdown failure, and unknown module rejection.

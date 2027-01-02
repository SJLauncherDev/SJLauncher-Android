# SJHE Native Module Map

## Purpose

This document defines the initial eight-module boundary for SJ Horizon Engine
(SJHE). The modules are logical ownership and ABI boundaries. They do not all
need to become separate shared objects: a module should become a separate
`.so` only when its ABI, lifecycle, dependency isolation, or packaging needs
justify that split.

This map is an architecture contract, not a claim that the modules are fully
implemented or that Minecraft gameplay is available.

## Module inventory

| No. | Logical module | Planned native output | Primary responsibility |
| --- | --- | --- | --- |
| 01 | Unified Core | `libsjhe_core.so` | Stable engine identity, ABI/version reporting, lifecycle and common status contract |
| 02 | Android Host | `libsjhe_host.so` | JNI boundary, Android process integration, native module coordination and safe lifecycle hand-off |
| 03 | Runtime Integration | `libsjhe_runtime.so` | Exact-version profile selection, runtime lifecycle boundary and future version-adapter dispatch |
| 04 | Renderer Integration | `libsjhe_renderer.so` | Renderer API boundary, backend capability selection and renderer lifecycle coordination |
| 05 | Platform Services | `libsjhe_platform.so` | Validated platform capability snapshots and borrowed native-window lifecycle; real probes and graphics handles remain future work |
| 06 | Execution Services | `libsjhe_exec.so` | Narrow C-ABI adapter over existing `sjexec` for render-spec configuration and explicit affinity requests; no duplicate execution engine |
| 07 | Resource Integration | `libsjhe_resource.so` | Resource discovery, validated resource access, registry bridge and cache coordination |
| 08 | Compatibility Bridge | `libsjhe_compat.so` | Exact-version compatibility adapters and translation between stable SJHE contracts and version-specific behavior |

## Dependency rules

The intended dependency direction is:

```text
                    sjhe_host
                  /    |     \\
                 v     v      v
          sjhe_runtime sjhe_renderer sjhe_exec
                 |          |
                 v          v
            sjhe_compat  sjhe_platform
                 |
                 v
            sjhe_resource

All modules may consume the narrow public contract of sjhe_core.
sjhe_core must not depend on any other SJHE module.
```

The diagram is a conceptual ownership view. The enforceable rules are:

1. `sjhe_core` has no dependency on the other seven modules.
2. `sjhe_host` is the Android/JNI coordination boundary; other modules must not
   independently own duplicate JNI entry points for the same host API.
3. `sjhe_runtime` depends on core and the compatibility contract,
   but must not directly own Android window or EGL/Vulkan lifecycle.
4. `sjhe_renderer` may depend on core and platform interfaces. It must not
   implement Android surface ownership itself.
5. `sjhe_platform` owns platform handles and capability probes; it must not
   decide Minecraft version compatibility.
6. `sjhe_exec` exposes execution helpers through a narrow interface and must
   not become a second runtime manager.
7. `sjhe_resource` owns resource access and validation boundaries; it must not
   contain renderer or game-version policy.
8. `sjhe_compat` owns exact-version translation. It must not silently select
   a nearby version or bypass resource/runtime validation.
9. No cyclic native-library dependencies are allowed. Shared contracts belong
   in core or small interface headers, not in cross-linked implementation code.

## Existing code ownership and migration boundary

The current CMake project already contains launcher/runtime/execution and
renderer-related targets. Keep them intact while SJHE interfaces are being
implemented and validated.

| Existing target or component | Current role | Planned treatment |
| --- | --- | --- |
| `sjhe_core` | New SJHE core target | Keep as module 01 |
| `sjhe_renderer` | New selector/interface target | Keep as module 04 foundation; it currently does not create contexts or render frames |
| `sjlaunch` | Existing launcher native entry | Keep operational; migrate host responsibilities only after parity and tests |
| `sjruntime` | Existing native runtime target | Keep until module 03 has an explicit replacement and integration proof |
| `sjexec` | Existing execution implementation | Reuse behind module 06 interface where appropriate; do not duplicate it |
| `sjrenderer` | Existing static renderer foundation linked by `sjlaunch` | Keep separate during migration; do not confuse it with `sjhe_renderer` |
| `glfw` | Existing Android window/backend dependency | Keep as an external project dependency; platform ownership must be documented before changing it |
| `sjawt`, `awt_headless`, `awt_xawt` | Existing AWT compatibility targets | Leave unchanged; later map their ownership only after installer/runtime requirements are audited |

No target is renamed, deleted, or replaced by this architecture document.

## Public interface policy

- Each native module exposes a versioned C ABI at its public boundary.
- Public headers use C-compatible types and explicit struct-size/version
  fields for extensible structures.
- C++ implementation types and standard-library objects do not cross module
  boundaries.
- Every exported function returns an explicit status/result; failures must
  fail closed.
- Ownership and lifetime of buffers, handles, callbacks and threads must be
  documented per API before implementation.
- JNI is kept at the host boundary unless a documented platform constraint
  requires a narrower exception.
- Renderer availability must come from actual platform probes, never from an
  assumed GPU name, ABI, or static profile.

## Renderer subcomponents

Module 04 currently contains a backend selector and a thread-safe backend
preparation/release lifecycle boundary. Its internal architecture includes:
- Vulkan backend interface slot
- OpenGL ES backend interface slot
- Compatibility backend interface slot
- Caller-supplied GPU/driver capability probe contract
- Backend selector and lifecycle coordinator

The current preparation state records a selected backend only; it does not
create a graphics context, device, surface or render frames.

These are internal components, not automatically five additional shared
libraries. The existing selector currently chooses only among caller-supplied
capabilities; real probes, context creation, swapchain/surface handling,
shader translation and frame submission remain unimplemented.

## Runtime and compatibility subcomponents

Module 03 resolves exact-version profiles through Module 08 and maintains the runtime
lifecycle boundary. The compatibility bridge currently registers 26.3, 26.4 and 26.4.1.
The current module does not attach to a game process, load game classes, or
implement gameplay. Future internal components may include:
- Runtime attachment and lifecycle coordinator
- Game/runtime integration interface
- Version adapter dispatch

Module 08 owns exact adapters for the supported profiles:
- 26.3
- 26.4
- 26.4.1

An adapter is not considered validated merely because its version is
registered. Version-specific behavior must be backed by real fixtures,
runtime checks and compatibility tests.

## Resource subcomponents

Module 07 may internally contain:
- Resource directory resolver
- Resource schema validation interface
- Registry access bridge
- Resource cache

The current Java resource validator and JSON registry service remain the
existing implementation until a native implementation is justified and
verified. Do not create a second parser/cache with divergent semantics.

## ABI and packaging policy

The supported Android ABI matrix remains:
- `arm64-v8a`
- `armeabi-v7a`
- `x86`
- `x86_64`

Every shared module that is actually built must be checked for:
- ELF class and machine matching the selected ABI
- Expected SONAME
- Intended exported symbols only
- Dynamic dependency closure and Android API compatibility
- APK/AAB packaging at the expected path
- Load/unload behavior on a compatible device or emulator

A module is not launch-ready solely because CMake produced a shared object.

## Implementation order

1. Module 01 — complete core ABI tests and all-ABI build verification.
2. Module 04 — add tests for backend selection and lifecycle.
3. Module 05 — implement real platform probes and EGL/Vulkan/native-window adapters against the current platform ABI.
4. Module 02 — complete the Java/JNI facade and integrate core/platform safely.
5. Module 06 — define the execution interface around existing `sjexec`.
6. Module 07 — define the native resource bridge without duplicating Java validation (foundation exists; parity and integration remain pending).
7. Module 08 — implement and test exact-version adapters against real resource/runtime fixtures.
8. Module 03 — connect runtime integration to the compatibility bridge only after the preceding contracts are validated (initial descriptor-level linkage is now present).

This order is a dependency-aware implementation plan, not a requirement that
all modules be separate shared libraries.

## Completion gates

A module can be marked implemented only when source, public contract, tests
and build integration exist. It can be marked validated only after the
supported ABI builds, interface tests, packaging checks and relevant runtime
checks pass. Native launch remains disabled until the full launch path has
passed those gates.

## Current status

- Core: source and CMake target exist; full ABI/build/runtime verification is pending.
- Renderer: C ABI, deterministic selector and backend preparation/release lifecycle exist; real platform probes, context creation and rendering are pending.
- Host: C ABI lifecycle, Java/JNI facade and Module 11 coordinator bridge exist; device-level load validation is pending.
- Runtime: C ABI and lifecycle boundary use Module 08 for exact-version profile resolution (26.3/26.4/26.4.1); Module 11 coordinates startup/shutdown, but functional game adapters and process attachment are not implemented.
- Platform: C ABI for validated capability snapshots and borrowed-window lifecycle exists; real Android probing, EGL/Vulkan handles and input integration are pending.
- Execution: `libsjhe_exec.so` C-ABI adapter over existing `sjexec` exists for render-spec configuration and explicit affinity forwarding; raw graphics-handle ownership and full runtime integration remain pending.
- Resource: `libsjhe_resource.so` provides descriptor validation, relative-path validation and a bounded in-memory registry; archive/file I/O, JSON parsing, cache storage and Java parity remain pending.
- Compatibility: `libsjhe_compat.so` now exposes exact-version profile resolution for 26.3, 26.4 and 26.4.1; these are descriptors only, not functional game adapters.
- Module 11: native startup coordinator sequences host/core, runtime/compatibility, platform, renderer and execution configuration, with reverse-order rollback; resource registry has no lifecycle API and is not represented as initialized.
- No gameplay parity or launch readiness is claimed.

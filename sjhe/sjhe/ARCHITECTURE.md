# SJHE Architecture

```text
SJLauncher UI -> Android Host -> Session Orchestrator -> Backend Policy
                                                   |-> Java Backend -> JVM/LWJGL -> Java renderers
                                                   `-> Native Horizon Backend -> Horizon -> wgpu Vulkan/GLES

Shared contracts: input, controls, storage, compatibility, diagnostics
```

## Modules
- `sjhe-core`: backend-neutral launch and capability contracts.
- `sjhe-session`: session state machine and exclusive world leases.
- `sjhe-platform-android`: Android host/lifecycle boundary.
- `sjhe-backend-java`: adapter for the existing JVM/LWJGL path.
- `sjhe-backend-horizon`: adapter boundary for validated Horizon native runtime.
- `sjhe-graphics`: renderer capability descriptions; no wgpu-through-GL4ES path.
- `sjhe-input`: normalized input and controls adapters.
- `sjhe-compatibility`: version, loader, ABI and graphics manifests.
- `sjhe-diagnostics`: structured launch/runtime diagnostics.

## Invariants
1. Exactly one backend owns a game session.
2. Backend selection requires validated host, ABI, runtime, profile and graphics capabilities.
3. Unknown compatibility is unsupported; Java fallback remains available.
4. A world directory has one active writer; backend changes require clean shutdown and lease release.
5. Third-party code requires source pin, licence and JNI/API audit before integration.
6. Android environment and JNI callbacks must be ready before native entry.

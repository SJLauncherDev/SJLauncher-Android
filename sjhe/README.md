# SJ Horizon Engine (SJHE)

SJHE is the SJLauncher-owned engine orchestration layer. It is designed to
keep the existing Java/LWJGL launch path working while a separately validated
Horizon native backend is developed.

## Current implementation status

**Native Horizon is not production-ready and is deny-by-default.** The Java
backend remains the safe route until all native gates pass. The current
Android NativeActivity still inherits the Starling Android/JNI bridge; it is
not an independent SJHE JNI implementation.

Implemented foundations:

- Backend and capability contracts with explicit profile allowlists.
- Session state machine and single-backend session controller.
- Best-effort cleanup after failed start, pause, resume, or stop operations.
- Exclusive process-level world write lease.
- Android host facts and explicit private storage preparation.
- Native ELF header/ABI probe. READY validates only the ELF header; it does
  not prove Android linker compatibility, dependencies, or JNI exports.
- Stable launch Intent extra contract.
- Unit tests for policy, capability normalization, host configuration,
  lifecycle adapter, ELF header validation, and session cleanup.

## Runtime gates before enabling native launch

Do not add a Minecraft profile to the native allowlist until all applicable
items are verified against the exact upstream Horizon revision and packaged
Android build:

1. Record the upstream commit and file-level license/provenance.
2. Build the Android native library for the target ABI.
3. Verify ELF class, machine, shared-object type, dependencies, and exported
   JNI/native entry symbols using NDK inspection tools.
4. Confirm the actual NativeActivity entry contract and every Java/Rust JNI
   callback signature.
5. Confirm the runtime/resource directory layout from upstream source; do not
   assume that app-owned SJHE storage folders are Horizon's runtime layout.
6. Validate graphics backend requirements on a real Android device.
7. Validate Minecraft version, loader, account/session and world compatibility.
8. Run unit tests, APK packaging checks, and device launch/stop/recovery tests.

## Package map

- app/src/main/java/com/eka/sjlauncher/engine/sjhe/core/: engine-neutral
  request, backend capability and session-state contracts.
- app/src/main/java/com/eka/sjlauncher/engine/sjhe/host/: Android host,
  launch contract, storage layout and native-library inspection.
- app/src/main/java/com/eka/sjlauncher/engine/sjhe/session/: session
  orchestration and exclusive world lease.
- app/src/test/java/com/eka/sjlauncher/engine/sjhe/: JVM unit tests.

## Safety invariants

- Never select native based only on a filename or a successful ELF header read.
- Never launch two engines against the same world directory.
- Never automatically start the Java backend after a partially-started native
  backend fails; cleanup and an explicit new launch decision are required.
- Never log access tokens, account secrets, or session-file contents.
- Do not delete the Starling Java/JNI bridge until every callback and native
  entry dependency has a tested replacement.
- Do not copy proprietary Diamond Launcher implementation code or assets.

## Validation status

This branch's source changes have not yet been built or tested on Android.
A passing source-level unit test suite and an APK/device validation run are
still required before any native profile can be enabled.

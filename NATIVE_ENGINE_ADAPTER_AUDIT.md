# SJ Hybrid Engine Adapter Audit

Status: source-level architecture audit only. No upstream engine code, native binary, or license text is imported by this document.

## Scope and baseline

This audit was performed against branch `backup` at commit
`e98f4fe179c1fcc047f065aed03a031050679bda`.

The intended combination is:

- **Hyper-style Java Edition launcher path** for the existing JVM-based Minecraft flow.
- **Starling v0.9.0 native game path** as a separate engine, not as a JVM replacement inside the Java launch path.
- **SJ-owned shared launcher layer** for accounts, instances, files, controls, diagnostics, and engine selection.

Hyper Launcher 3's public project description identifies it as an LGPL-3.0 launcher based on MojoLauncher/PojavLauncher and says its Rust-engine integration used Starling v0.7.7. That is evidence of a prior integration pattern, not proof that its adapter is compatible with Starling v0.9.0. SJ must not copy Hyper code or assume binary/API compatibility without file-level review.

Starling's v0.9.0 release must be treated as a version-pinned target. Do not silently substitute the later Sunrise-based preview or v0.9.1 code.

## Existing SJ source findings

### Java/JVM engine

- `SJLaunchEngine` owns the Java launch configuration, validation, renderer identifiers, and JVM-oriented launch setup.
- `NativeLaunchBridge` loads `libsjlaunch.so` and invokes the native JVM launcher.
- `SJNativeLauncher.cpp` creates/attaches the JVM and coordinates renderer loading and SJExec provider handles.
- This remains the authoritative Java Edition launch path for versions/loaders supported by SJ.

### Rust contract module

- `sj-rust-engine` builds an `rlib` and `cdylib`.
- `sj_contract_ffi.h`, `SJContractBridge.cpp`, and Rust `ffi.rs` define a versioned C ABI for launch-request validation.
- The Java bridge calls the Rust validator as optional shadow diagnostics. Its result is explicitly not the Java launch decision.
- This Rust module is **not** the Starling game engine and must not be presented as one.

### Starling/Horizon native path

- `HorizonLaunchManager` prepares an engine directory/session and starts `HorizonGameActivity`.
- `HorizonGameActivity` subclasses the vendored `io.github.juanluci.starling.StarlingActivity`.
- `StarlingActivity` extends Android `NativeActivity`, configures SJ-specific environment variables, and expects the native game library to be available to Android's native activity loader.
- `HorizonEngineSupport` currently gates this path to Minecraft version `26.3` and Vanilla/no loader.
- The current Java integration refers to `horizon_android`; this is a separate loading contract from `sjlaunch` and `sj_rust_engine`.

### Native build and ABI boundary

- `app/src/main/jni/CMakeLists.txt` explicitly accepts `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` for SJ's C/C++ targets.
- That CMake allowlist does not prove that the Starling game library or every renderer payload is available and valid for all four ABIs.
- The tracked `app/src/main/jniLibs/<abi>/*.so` entries were previously identified as Git LFS pointer files in the license inventory. They are not verified ELF binaries merely because the paths exist.
- The final APK must be inspected for real ELF payloads, correct machine type, required exports/dependencies, and per-ABI completeness before enabling an engine on that ABI.
- Starling's own release notes describe native-mod compilation as 64-bit ARM-only. This is a Starling feature limitation and must not be confused with SJ's four-ABI source/build requirement.

## Proposed SJ-owned adapter boundary

Keep engine-specific code behind an SJ-owned interface. The shared UI and account layer must not call Hyper or Starling implementation classes directly.

Minimum conceptual contract:

1. `engineId()` — stable identifier such as `java-jvm` or `starling-native`.
2. `capabilities()` — supported Minecraft versions, loaders, ABIs, graphics requirements, and account modes.
3. `validate(request)` — side-effect-free compatibility checks with structured diagnostics.
4. `prepare(request)` — engine-specific file/session preparation; no implicit network downloads.
5. `launch(request)` — explicit handoff to the JVM host or NativeActivity host.
6. `stop()` / `release()` — lifecycle cleanup owned by the engine host.
7. `diagnostics()` — structured status without exposing access tokens or private session contents.

The request model should contain only normalized, non-secret launch metadata and references to protected session storage. Never pass access tokens through logs, diagnostic strings, or general-purpose engine-selection metadata.

### Routing rules

- Java versions/loaders supported by the existing SJ JVM path route to `java-jvm`.
- Starling v0.9.0 routes only when its exact supported game version, loader, ABI, graphics requirements, and native payload checks pass.
- Do not fall back from a failed Starling launch to a different engine without an explicit user-visible reason and a compatible instance.
- Do not share a JVM process with the Starling NativeActivity process. Treat them as separate engine lifecycles.
- Preserve SJ's GLFW/SJExec renderer bridge for the JVM path. Do not load Mojo's native `mojort` bridge as part of a UI or launcher port.

## License and provenance gates

The existing `THIRD_PARTY_LICENSES.md` records that the vendored Starling Java integration is modified and its exact donor commit/per-file historical license mapping is not established. That blocker remains open.

Before using Starling v0.9.0 source or binaries:

- Resolve the exact upstream tag object and commit SHA.
- Compare each candidate file against that tag and record modifications.
- Read the license and notices at that exact historical revision; do not infer v0.9.0 licensing from v0.9.1 or the current default branch.
- Inventory imported dependencies and binary redistribution obligations.
- Preserve required copyright, license, and NOTICE files.
- Verify the LGPL-3.0 obligations for any Hyper-derived files independently; do not assume the whole Hyper repository has one uniform license scope.
- Do not bundle an upstream APK or native library until redistribution rights and per-ABI provenance are established.

## Audit result

**Architecture direction accepted; implementation is not yet cleared.**

The clean design is two independent execution paths behind an SJ-owned adapter: the existing Java/JVM engine and a version-pinned Starling native engine. Hyper is a reference for launcher-side integration patterns, not a drop-in native engine. The existing Rust contract validator remains optional diagnostics only.

## Not performed

- No Hyper or Starling v0.9.0 code was copied or changed.
- No native libraries were built, downloaded, or packaged.
- No ELF/export/dependency inspection or APK inspection was run.
- No Gradle, Rust, CMake, unit, instrumentation, or device test was run.
- No license clearance is claimed.


## Starling v0.9.0 exact-tag and source comparison supplement

Checked against the upstream repository `starling-client/starling`:

- Tag: `v0.9.0`
- Tag target commit: `ff303502a4f7982551a0e0d3622d9268efe9e829`
- Commit date: `2026-11-20T22:41:32Z`
- The root `LICENSE` at this exact tag is the MIT License, copyright Ludovic Marie and Horizon contributors.
- The tag's `packaging/android/release-notes.md` explicitly identifies the release as Starling 0.9.0 and describes its Android launcher, Horizon mod API, and supported APK ABI variants.
- The tag's `README.md` still contains an older v0.8.0 download/version reference. Treat that as stale documentation; the tag-specific release notes are the version-specific evidence used here.

### What the MIT finding does and does not mean

The v0.9.0 repository root license is MIT. This is a materially different result from the later Sunrise-based v0.9.1 line. However, the root MIT file does not replace the component-specific terms recorded in `THIRD_PARTY_NOTICES.md`.

The v0.9.0 notices identify, among other things:
- MIT/Apache-2.0 dual-licensed Rust dependencies and separately licensed assets.
- OpenJDK 25 under GPL-2.0 with the Classpath Exception for the temporary preparation runtime.
- Microsoft DirectX Shader Compiler redistribution terms for the Windows-only DXC binary.
- Additional fonts, icons, and other third-party materials with their own notices.
- Minecraft game files/resources are not part of the Starling APK; players use their own legally obtained Minecraft files.

Therefore, the Starling v0.9.0 project source is MIT-licensed at this tag, but any selected source file, dependency, asset, runtime, or binary still needs its own provenance and notice check. Do not copy the entire APK or its contents into SJ as one undifferentiated MIT component.

### Android host source comparison

Compared the three corresponding Java files in SJ against the exact v0.9.0 tag:

| File | Upstream v0.9.0 blob | SJ backup blob | Exact match |
|---|---|---|---|
| `StarlingActivity.java` | `b51c9fcc4af3356a22ee08b000b52c3f3d0430f7` | `e41b04a63b78f60ac92b2cb2f7374e663cdfbc10` | No |
| `LauncherActivity.java` | `ffdd5623c1b8fdf24a4091c4eb6fe7393e707bf8` | `a92b0b5c9a8f7296cb817900b322a117ddad5927` | No |
| `DiagnosticsActivity.java` | `a08a736b379cdf96f484c12af91894cc18f35364` | `d1fdb4d515724c3e0b3df548d5b6588bd6bad8cb` | No |

The local files are modified versions, not byte-identical copies. Their exact original donor revisions and the changes' provenance still need to be established before claiming the existing vendored files are fully cleared. The upstream v0.9.0 host uses `horizon_android` in its NativeActivity manifest/library contract, which matches the current SJ host's requested library name; this is a naming match, not proof that SJ's currently tracked LFS pointers contain a compatible native ELF.

### ABI and feature boundary

The v0.9.0 native build script accepts `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`. Its release notes and build sources also make clear that native-mod compilation/custom GPU driver functionality has narrower 64-bit ARM constraints. SJ must gate those features separately from the four-ABI base engine support.

### Revised result

**The exact Starling v0.9.0 tag has a root MIT license and is a viable candidate for a carefully scoped integration, subject to per-file and dependency provenance.** This does not clear the already-vendored modified Java files automatically, and it does not clear bundled native binaries or all third-party dependencies.

No upstream source or binary was copied into SJ during this audit. The next safe implementation step is to map the existing SJ Java host modifications to their actual donor commits, then verify the native payload provenance/ELF files. Keep Sunrise/v0.9.1 out of this integration.

## Existing host-file provenance and native LFS payload check

Follow-up inspection of the current backup branch confirms the three local Java files remain modified, non-identical versions of the Starling v0.9.0 files. A repository commit-message search for the class names did not identify their donor revision. That search is not a complete path-history proof, so the original donor commit and the provenance of each SJ-specific modification remain **unresolved**. Do not label these files as clean MIT-v0.9.0 copies yet. Before redistribution, obtain the introducing commit/path history and compare the full file lineage against the actual donor revision; retain the required upstream notices and separately identify SJ-authored changes.

The four tracked libhorizon_android.so entries were fetched from backup. GitHub returned Git LFS pointer text for every ABI, not the native payload. The pointer metadata is:

| ABI | Git blob SHA | LFS object SHA-256 | Declared size |
|---|---|---|---:|
| arm64-v8a | 71e7b4c819e8b8c5b04d177adec284f3d9d23a1e | 0361f8cbe396c363f3d8813d5bd4f984569eca48d2094f9097bafb2d62bc1402 | 118,430,088 bytes |
| armeabi-v7a | d69e18ec983f0e718ede6f54ca03378147b079c8 | 479dc3eda897bb870cfbc01b01309476feac3db72bde67379af6814ffe4a77e5 | 81,208,936 bytes |
| x86 | 95c19143585ebd5e6ca0e368f4213c34b8677f0c | 025a45b2d8ce07cba6b375293f5bf79cc3710fe59bf5372f3f32c2669d64c7a0 | 141,983,572 bytes |
| x86_64 | 15d54ef8e0141bf4382d0892a560c73f52e016fc | 4423442bd5dd420ff9823e9d6baca6699bc10f3a79129e9d2f304fcf6d5401df | 131,907,992 bytes |

These are pointer metadata only. The payload bytes were not retrieved, so none of the following is verified: LFS object availability, SHA-256 of downloaded payload, ELF class/machine, SONAME, exported symbols, dynamic dependencies, Android API compatibility, or runtime loading. Do not infer that an ABI is supported from the pointer's presence or declared size. Do not package or enable these entries until the actual LFS objects are obtained and inspected.

### Follow-up result

- Java donor provenance: **unresolved; no license clearance claimed**.
- Native LFS payloads: **not retrieved; no ELF verification claimed**.
- No source or binary changed as part of this follow-up; no build or device test was run.

## Starling 0.8.1 test-build evaluation

Evaluated the upstream pre-release tag `test-0.8.1-1` (not a stable `v0.8.1` tag):

- Release page: `https://github.com/starling-client/starling/releases/tag/test-0.8.1-1`
- Tag short commit shown by the release page: `c2032b8`; fetched commit: `c2032b86f311ca562bc05f88bd519e55629244d0`.
- The tag's root `LICENSE` is MIT (blob `e959a076e9fa4b8c1fcf990b2253a935da5bb5f4`). Preserve the notice if any source is later incorporated; this does not clear separately licensed dependencies/assets or the existing SJ-modified files.
- The release page explicitly calls this a test build, not a release/update. It is Starling Preview (`io.github.juanluci.starling.preview`), installs beside stable Starling, uses its own `StarlingPreview` data folder, and does not touch stable Starling worlds.
- The release description lists the fixes: crash when backgrounding during world load (including Mali-G57 reports), PowerVR GE8320 Vulkan crash and BXM limit, Horizon code sync with older native-mod API compatibility, default Mobile far detail, and settings-slider touch behavior.
- Upstream issue #403 records the GE8320 Vulkan driver crash and the developer's confirmation that the test build automatically chooses OpenGL ES on PowerVR Rogue GPUs; testers confirmed startup. This is upstream evidence for that device-specific fix, not a general guarantee for every GPU.

### SJ integration check

- The test tag's `StarlingActivity.java` blob is `dbd4f834998dda9e6c6a542d8d1df7acc4476ee1`; `LauncherActivity.java` is `53b85373dc9a6c0d4b633a210cfd9cce99766537`; `DiagnosticsActivity.java` is `2bdbe8637d0ab23354cc8251d723fd7935f2649d`.
- SJ's current `backup` copies remain different blobs and are locally modified. The PowerVR fallback is a native renderer/game-side behavior; it is not implemented by adding a string or branch to the Java `StarlingActivity` wrapper. The current SJ Java wrapper source does not contain a PowerVR/GE8320-specific fallback implementation.
- The current SJ `libhorizon_android.so` entries are still LFS pointers (see the prior section), so the native 0.8.1 renderer fix cannot be proven present in SJ's payload. The Android manifest and CMake four-ABI allowlist also do not prove the upstream native library is correctly integrated for those ABIs.
- The upstream tag's release-page description is version-specific evidence; the checked-in `release-notes.md` still describes 0.8.0, so it was not treated as 0.8.1 release notes. The upstream `build_apk.py` at the test tag still has `VERSION_NAME = "0.8.0"` and `VERSION_CODE = 13`; Preview identity is a separate build variant. Do not infer a stable 0.8.1 version code from the test label.

### Test result and decision

**Source/release review: completed. Runtime integration test: not run.** No APK was downloaded/installed, no build was run, and no Vivo device test was performed in this audit. The test release is a useful compatibility reference, but do not copy its APK or native binary into SJ and do not mark Starling 0.8.1 as integrated. First retrieve and verify the actual native payload and source provenance, then build a separately identified SJ test variant and run device tests with explicit renderer diagnostics. Keep the existing Java/JVM launch path independent.

## Starling 0.8.1 PowerVR fix: implementation-level review

Follow-up reviewed the upstream issue #403, PR #381 and the PR's test comments to distinguish the actual fix from a generic Java-side GPU switch.

- Issue #403 documents a repeatable SIGSEGV in the vendor `vulkan.mt6765.so` at the first Vulkan queue submission on a PowerVR Rogue GE8320 device. The report includes both 64-bit and 32-bit device contexts in the discussion; the original detailed report is 32-bit ARM, Android 16, driver 24.2.
- PR #381 title: `PowerVR: the BXM's inter-stage limit, and OpenGL ES on Auto for Rogue (GE8320)`.
- The GE8320 path queries the GPU before creating the Vulkan device and makes Auto choose OpenGL ES. Vulkan remains available as an explicit Video Settings choice.
- A separate startup-recovery marker (`horizon-renderer-pending`) is written before opening the renderer and cleared after the first presented frame. If the process dies during renderer startup, the next start changes Auto/Vulkan to OpenGL ES; a user-selected OpenGL setting is preserved.
- The same PR also addresses the PowerVR BXM-8-256 shader inter-stage input limit. This is a separate GPU issue, not the GE8320 Vulkan crash.
- PR #381 changed six native Rust/WGSL files under `crates/horizon-client-render` and `crates/horizon-client`; it did not implement this fix in the Java `StarlingActivity` wrapper.
- PR discussion reports a successful arm64 Preview test on HONOR GFY-LX2 (GE8320, driver 1.15): it reached a world and ran on OpenGL ES. Native mods were not loaded in that Preview. At the time of the comment, the Xiaomi 23129RN51X 32-bit test was still pending. Therefore this evidence does not establish four-ABI coverage or native-mod compatibility.
- PR #381's own description says it was not compiled or run locally; CI built four APKs and passed its verification for the first two commits. It also explicitly says no PowerVR phone test had yet been done at PR creation. Later arm64 device feedback is recorded above.

### Implication for SJ

The required fix belongs in the Starling native renderer source and native payload, not in a Java-only GPU-name check. SJ's current Java wrapper blob remains distinct from upstream, and its `libhorizon_android.so` Git LFS pointers still prevent verification of the native fix. The Vivo V2249 / Mali-G57 device context is not the GE8320-specific reproduction case, so this PowerVR fix alone is not a reason to select Starling or to claim compatibility on that device. Before any integration, obtain the actual 0.8.1 native payload/source revision, preserve its MIT and third-party notices, build the intended ABIs, and verify the selected renderer path independently. Do not silently force OpenGL ES on non-PowerVR devices.

### Status

- Upstream fix mechanism and affected native source area: **reviewed**.
- arm64 GE8320 Preview feedback: **reported upstream; not independently reproduced by SJ**.
- 32-bit GE8320 test and four-ABI compatibility: **not established by the reviewed PR comment**.
- SJ native payload contains this fix: **unverified**.
- SJ build, APK inspection and device runtime test: **not run**.



## Hyper + Starling v0.9.0 Horizon launch handoff review

Reviewed the current `backup` branch launch host and Android manifest at HEAD
`afe0510fb9e69f34b33c2c10ab1c85fc86118f44`.

### Existing handoff

- `HorizonLaunchManager.launch(...)` prepares the engine directory, writes a session file, then starts `HorizonGameActivity` with `NEW_TASK | CLEAR_TASK`.
- `HorizonGameActivity` extends the vendored `StarlingActivity`; the manifest declares `horizon_android` and `starling_on_create`.
- The Starling host configures SJ environment variables and calls `System.loadLibrary("horizon_android")` before `NativeActivity.onCreate`, which is the expected host-side ordering for values read at native startup.
- Starling's Java host has a `firstFrame()` callback. It calls `StartupRecovery.shown()` and then releases the NativeActivity window through `showFirstFrame()`. This is the native game's first-frame signal, not a confirmed Minecraft title-screen-ready signal.

### Progress-to-title-screen gap

- The current `LaunchActivity` worker dismisses its progress UI after the launch method returns.
- Its success branch explicitly says native launch returned and rendering is not confirmed, then may show a toast and restore launcher UI.
- The reviewed `HorizonLaunchManager` starts the native Activity directly; it does not provide a launch lifecycle callback to `LaunchActivity`.
- Therefore the requested UX — progress UI remains visible during native startup, then hands off directly to the Minecraft title screen — is **not implemented or verified** by this code path.
- The existing `firstFrame()` signal only proves that a frame was presented. It does not prove the title screen is ready. A proper title-screen-ready event must be emitted by the Horizon game/native side and bridged to the Android host; do not infer it from a timer or the first frame.
- Avoid adding an arbitrary progress percentage. Use stage/indeterminate progress until native lifecycle events are available, then dismiss the launcher overlay only on the agreed title-screen-ready event. On native failure or timeout, return a diagnostic failure state.

### Next implementation blockers

1. Restore and verify the actual Starling/Horizon LFS ELF payloads for each intended ABI; current tracked files are pointer text and the existing preBuild ELF guard correctly rejects them.
2. Establish the native source/API event that reliably means the Minecraft title screen is ready.
3. Add an SJ-owned lifecycle bridge with explicit states (preparing, native-starting, first-frame, title-ready, failed), without changing the Java Edition JVM path.
4. Reconcile the existing session/environment contract with the exact v0.9.0 native source before enabling launch.
5. Build and inspect the final APK and test on devices. No build or runtime test was performed during this review.

### Review result

The existing Android host is a partial Starling/Horizon integration, not a complete Hyper + Starling v0.9.0 launch integration. The direct-to-title UX requires a native title-ready signal and a progress lifecycle bridge. No source code or binary was changed in this review.

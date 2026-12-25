# SJ Launcher Native Dependency and ABI Packaging Audit

Status: **Source/build-script audit; binary and APK verification pending**  
Target branch: `backup`  
Reviewed HEAD before this report: `138295b95044332e4e2eec06880dd45baf669bac`

## 1. Scope

Reviewed the Android Gradle configuration and native CMake configuration for ABI selection, renderer-library staging, JNI packaging, and native build boundaries. This audit does not claim that an APK was built or that native binaries were inspected.

## 2. Findings

### 2.1 ABI declarations

- Gradle defines the supported ABI set as `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`.
- CMake independently checks `CMAKE_ANDROID_ARCH_ABI` against the same four ABI names.
- Gradle applies `ndk.abiFilters` only when the `sj.targetAbi` property is supplied. The dedicated ARM64 packaging path excludes the other three ABI directories.
- Source-level declarations are consistent. This does **not** prove every native dependency is present or loadable for every ABI.

### 2.2 Renderer extraction

- `syncZalithRendererLibraries` downloads the pinned Zalith Launcher 2.9.3 universal APK and verifies its SHA-256 before extraction.
- It enumerates every non-SJ-owned `.so` entry under each ABI prefix and extracts it into `app/src/main/jniLibs/<ABI>/`.
- It rejects an ABI when no importable native libraries are found and removes stale non-SJ-owned `.so` files before copying.
- The task writes a source manifest listing extracted file names and sizes.

**Gap:** the task does not validate ELF class, machine architecture, SONAME, exported symbols, or transitive `DT_NEEDED` dependencies after extraction. It also does not compare the final APK's native entries against an explicit per-backend required-library manifest. APK packaging and runtime loading therefore remain unverified.

### 2.3 Native build boundary

- CMake builds the Android GLFW target, SJExec, SJ launch/runtime JNI libraries, and a static renderer foundation.
- The pinned Mojo GLFW Android target links against the `mojoexec` alias, which points to the in-tree SJExec target.
- The OSMesa context implementation in the pinned GLFW source is not an Android framebuffer presentation bridge; this remains a separate blocker documented in `OSMESA_BRIDGE_PORT_AUDIT.md`.

### 2.4 LFS and source visibility

- Some tracked `.so` paths are Git LFS pointer files in the repository text view. Their actual payloads cannot be validated from pointer text alone.
- A successful GitHub source fetch or a path listing is not evidence that the APK contains a valid native binary.

## 3. Risk register

| Risk | Impact | Required evidence / fix |
|---|---|---|
| Wrong ELF architecture under an ABI directory | Native load failure or packaging defect | Run llvm-readelf -h for every staged .so in each ABI |
| Missing transitive dependency | dlopen failure at runtime | Inspect DT_NEEDED; resolve dependency closure per ABI |
| Missing backend-specific library | Renderer selection fails after installation | Maintain required-library manifest per renderer and ABI |
| Missing exported entry points | Dynamic loader/backend initialization fails | Check required symbols with llvm-nm/readelf -Ws |
| APK differs from staged tree | Installed app lacks expected files | Inspect final APK ZIP entries and compare hashes |
| Native lifecycle mismatch | Surface/context crash or blank output | Run renderer-specific Android device tests |

## 4. CI integrity improvement added

The Android build workflow now runs an NDK `llvm-readelf -d` pass over every staged `jniLibs/<ABI>/*.so` after the pinned renderer extraction step. It records `SONAME` and `DT_NEEDED` entries for all four ABIs, rejects dependency names containing path separators, and rejects duplicate SONAME values within an ABI. The report is retained with the workflow APK artifact for review.

This is a metadata audit, not a full dependency-closure proof. It deliberately does not invent an Android system-library allowlist or claim that every dependency resolves on every supported API level. It also does not validate required backend-specific exported symbols or final installed APK loader behavior.

## 5. Remaining validation

1. Run the workflow and review the generated SONAME/DT_NEEDED report for all four ABIs.
2. Compare each dependency closure against same-ABI packaged libraries and the Android platform libraries available at the app's minimum supported API level.
3. Define backend-specific required libraries and required dynamic symbols from the actual renderer binaries and upstream documentation; fail CI when a required item is missing.
4. Inspect final universal and ARM64 APK native entries and compare packaged native-library hashes with the staged files.
5. Install and test on supported Android devices before marking any renderer or ABI as device-verified.

## 6. Current status

- Source/build-script review: **completed**
- Four-ABI source declarations: **consistent**
- Renderer APK extraction logic: **present; binary output unverified**
- ELF architecture validation: **not implemented / not evidenced**
- SONAME / DT_NEEDED metadata collection: **added to CI workflow; execution pending**\n- Native dependency-closure validation: **not implemented / not evidenced**
- Backend required-symbol validation: **not implemented / not evidenced**
- Final APK native-entry verification: **not performed**
- Four-ABI native build: **not verified in this audit**
- Android device validation: **not performed**

No renderer backend readiness is upgraded by this audit. VirGL, Freedreno, and Panfrost remain blocked pending a real OSMesa/Android presentation path and their own binary/dependency validation.

## 7. Follow-up audit at backup HEAD 66ab412c20ec611cdf7c5170cd459dc7f7b7f1ec

The follow-up review inspected the workflow ordering, CMake renderer target, Java preflight, and native activation path.

### 7.1 Confirmed source-level controls

- CMake rejects Android ABIs outside the declared four-ABI set.
- The renderer metadata target is compiled into `libsjlaunch.so`; it is not a separately packaged `libsjrenderer.so` runtime dependency.
- The Java preflight and native activation both reject VirGL, Freedreno, and Panfrost because the OSMesa-to-EGL/context bridge is absent. This is a deliberate fail-closed state, not evidence that those renderers work.
- The workflow checks imported renderer ELF class/machine and checks the final Universal/ARM64 APK for expected native entry names.

### 7.2 Newly identified CI coverage gap

The SONAME / DT_NEEDED audit and imported-library ELF header audit run immediately after Zalith renderer extraction. The Rust `libsj_rust_engine.so` files are copied into `jniLibs` later in the workflow. Therefore, the dependency metadata report does not include the Rust native libraries. The Rust build step checks the machine string, but does not run the same class, SONAME, and DT_NEEDED checks. The report must not be described as covering every final staged native library until the audit is rerun after the Rust copy step.

### 7.3 Remaining dependency and packaging gaps

- The workflow records DT_NEEDED names but does not resolve each dependency recursively against same-ABI packaged libraries and the Android API-level system libraries.
- No per-renderer required-symbol manifest is checked against dynamic symbol tables.
- APK verification checks native entry presence, but does not compare each APK entry's bytes/hash with its staged source file.
- The source review did not execute the workflow, inspect the actual downloaded APK payloads, or test dynamic loading on devices.

### 7.4 Follow-up status

- Four-ABI source declarations: **consistent**
- Renderer preflight fail-closed behavior for VirGL/Freedreno/Panfrost: **confirmed in source**
- Rust library included in current SONAME/DT_NEEDED report: **no**
- Recursive dependency closure: **not verified**
- Required exported-symbol validation: **not implemented / not evidenced**
- APK entry hash equivalence: **not verified**
- Workflow execution and device validation: **not performed**

No renderer readiness claim is upgraded by this follow-up audit.

## 8. Renderer required-symbol and dependency-closure audit

Reviewed at `backup` HEAD `d68379f48a4553756c001e1439fe92250901694d`. This is a source/build-script audit only: the workflow was not executed and the actual release APK/native payloads were not available for ELF symbol inspection.

### 8.1 Required-symbol validation

**Finding RS-01 — no backend symbol contract is enforced (Medium).**

- The current CI workflow records `DT_NEEDED` and `SONAME` metadata but does not inspect `.dynsym` / dynamic symbol tables for backend-specific required exports.
- The native activation path uses `dlopen(..., RTLD_NOW | RTLD_GLOBAL)` for GL4ES, Krypton, MobileGlues, Kopper/Zink, and ANGLE, but the reviewed code does not follow this with a backend-specific `dlsym` validation table for the EGL/GLES/GL entry points that SJ's runtime expects.
- A successful `dlopen` proves only that the loader accepted the object and its immediate load-time dependencies. It does not prove that the expected renderer API symbols exist, have compatible versions, or can be used by the GLFW/LWJGL path.
- VirGL, Freedreno, and Panfrost remain explicitly rejected before activation because their OSMesa-to-EGL context bridge is absent. No symbol audit changes that readiness state.

**Required remediation:** define per-backend symbol manifests from the exact pinned binaries and the actual SJ call sites; verify required dynamic exports and undefined imports per ABI; validate symbol version information where present; and test the resolved entry points through the real renderer bridge. Do not invent a shared symbol list for unrelated renderer backends.

### 8.2 Dependency closure

**Finding DC-01 — dependency closure is not computed (High).**

- The existing workflow parses direct `DT_NEEDED` entries, but does not recursively traverse dependencies of each imported library.
- It does not classify each dependency as another same-ABI APK library, an Android NDK/platform library available at the minimum supported API level, or an unresolved/unsupported dependency.
- No ABI-specific closure report or hard failure is produced for unresolved non-platform dependencies.
- The report runs before Rust native libraries are copied into `jniLibs`; therefore it is not a complete inventory of the final staged native set.

**Required remediation:** run the audit after all native build/copy steps; create a per-ABI SONAME index; recursively resolve every `DT_NEEDED`; use an explicit API-26-compatible Android platform-library baseline; reject ambiguous duplicate providers and unresolved third-party dependencies; and emit the full dependency chain for each failure. A library with no SONAME must be tracked by its actual packaged filename and path.

### 8.3 Backend packaging versus activation

**Finding BP-01 — file-presence checks are not activation proof (Medium).**

- Java preflight checks a hard-coded set of expected filenames for each renderer.
- Kopper/Zink and ANGLE native activation checks paths and calls `dlopen`, but does not validate the complete transitive dependency closure or the renderer symbols expected by the consumer.
- The Zalith extraction task imports every non-SJ-owned `.so` from the pinned universal APK. This is broad extraction, not a curated, reviewed per-backend dependency manifest.
- Final APK checks currently verify required native entry names and presence of imported JNI files, but do not hash-compare each packaged APK entry with the staged source file.

**Required remediation:** produce a pinned per-backend/per-ABI manifest containing filename, SHA-256, ELF class, machine, SONAME, direct dependencies, transitive closure, and required exported/imported symbols. Verify APK entry hashes against the manifest and staged files. Keep Android platform libraries distinct from bundled compatibility shims to avoid accidental system-library shadowing.

### 8.4 Audit results

| Check | Result |
|---|---|
| Backend-specific required dynamic exports | **Not implemented / not evidenced** |
| Dynamic imports and symbol-version compatibility | **Not checked** |
| Direct `DT_NEEDED` collection | **Present in CI; not executed in this audit** |
| Recursive dependency closure per ABI | **Not implemented / not evidenced** |
| Android API 26 platform dependency classification | **Not implemented / not evidenced** |
| Post-Rust complete native metadata pass | **Missing** |
| Backend dependency manifest tied to exact binary hashes | **Not implemented / not evidenced** |
| Final APK native-entry hash equivalence | **Not implemented / not evidenced** |
| Renderer device activation and frame presentation | **Not tested** |

### 8.5 Readiness decision

- GL4ES, Krypton, MobileGlues, Kopper/Zink, and ANGLE: source activation paths exist, but this audit does **not** certify their dependency closure, required symbols, or runtime readiness.
- VirGL, Freedreno, and Panfrost: remain **blocked / fail-closed** pending a complete context bridge and separate binary validation.
- Four-ABI source declarations do not establish four-ABI binary compatibility.

No backend is promoted to verified status by this audit.

## 9. Dependency-closure CI implementation at backup HEAD `bdae3398fa2fbec922b5a1a7c991fa37b0c270f8`

The workflow now runs `tools/audit_native_dependency_closure.py` against the extracted native payloads from both final APK staging files, rather than auditing only the pre-build `jniLibs` directory.

### 9.1 Implemented checks

- The Universal APK audit processes all four ABI directories.
- The ARM64-only APK audit processes `arm64-v8a` only.
- Each ELF's `DT_NEEDED` entries are traversed recursively through same-ABI packaged providers.
- Dependency resolution falls back only to exact shared-library filenames present in the pinned NDK sysroot's Android API 26 stub directory for that ABI.
- Duplicate SONAME providers, unsafe dependency paths, missing ABI directories, missing NDK API stub directories, and unresolved dependency chains fail the audit.
- The reports are retained alongside the APK workflow artifact.
- The audit runs after Rust native libraries and CMake/Gradle native outputs have been packaged into each APK, so it evaluates the final APK native payload rather than only an intermediate staging folder.

### 9.2 Remaining limits

- This is a dependency-name and closure audit, not a complete symbol-compatibility proof. Required exports, undefined dynamic imports, symbol versions, and backend-specific ABI contracts are still not validated.
- NDK API 26 stub presence is used as the minimum-platform classification baseline; it does not replace testing on Android devices or prove vendor-driver compatibility.
- APK-entry SHA-256 equivalence against a separately pinned per-library source manifest is still outstanding.
- The workflow has not yet been executed after this change. No pass result is claimed.

### 9.3 Status after implementation

| Check | Status |
|---|---|
| Recursive dependency traversal | **Implemented in CI script** |
| Final Universal APK closure | **Workflow wired; execution pending** |
| Final ARM64 APK closure | **Workflow wired; execution pending** |
| API 26 NDK stub classification | **Implemented in CI script** |
| Post-Rust and post-CMake coverage | **Workflow moved to final APK payloads** |
| Required dynamic symbol validation | **Still outstanding** |
| APK entry SHA-256 equivalence | **Still outstanding** |
| Device renderer activation | **Not tested** |

No renderer backend is promoted to verified status until the workflow succeeds and backend-specific symbol and runtime tests are completed.

# Current repository status — 2026-12-26

- Active repository: `SJLauncherDev/SJLauncher-Android`.
- Active branch: `main` (the earlier `backup` references below describe the source repository/history at the time of the original review; they are not instructions for the current repository).
- Repository visibility remains **Private**. This document does not authorize a visibility change.
- README and the renderer/JRE license maps have been updated on `main` to identify the current repository and explicitly block public exposure/redistribution of unresolved binary payloads.
- Renderer binaries: **not cleared**; exact binary-to-source revisions and full transitive notices remain incomplete.
- Java runtime archives: **not cleared**; archive `release` metadata, vendor/build identity, embedded legal notices, exact source commits and corresponding-source materials remain unverified.
- These documentation updates do not grant rights, remove binary payloads, complete the legal audit, or constitute build/test evidence.

---

# Public Repository Readiness

**Branch reviewed:** backup  
**Review date:** 2026-12-23  
**Status:** Preparation in progress — **not cleared for public visibility or redistribution**.

This checklist records repository preparation work. It does not change repository visibility, publish a release, or grant redistribution rights. GitHub Actions can build a private repository; public visibility is not required to run builds. Keep it private until publication blockers are closed.

## Completed preparation

- Root project license is GNU GPL-3.0.
- README describes the project as incomplete and not production-ready.
- Security, privacy, distribution, modification, release, trademark and project-rule documents are present.
- Third-party license register exists and explicitly marks unresolved components.
- Renderer native lifecycle audit is maintained under docs/.
- SJExec EGL provider cache is isolated in a host-testable C module.
- Native C regression harness covers cache reuse, path and namespace-mode separation, failed-load rollback/retry and concurrent repeated configuration.
- CI workflow is configured to compile the harness with strict warnings and run it before Android packaging; a successful workflow run still needs confirmation.
- Native library FD and ELF SONAME source hardening is committed and documented in docs/NATIVE_LIBRARY_FD_ELF_SONAME_AUDIT.md.

## Changes made in this review (2026-12-23)

The following source-level changes were committed to `backup`; they are
not build or device-test results:

- The Android workflow's EGL provider C test had doubled shell continuation
  backslashes. Corrected the compiler command so the include/source arguments
  remain part of the same shell command.
- Universal and ARM64 APK verification now explicitly checks that every
  generated renderer `.so` is present in the final APK, and fails if the
  renderer extraction directory is empty for the selected ABI.
- The manual prerelease job is now restricted to `refs/heads/backup`; a
  manual dispatch from another ref cannot publish a prerelease through this
  workflow.
- The secrets workflow now fetches all repository branch and tag refs before
  scanning, records the scanned ref/commit count, checks Docker and the pinned
  Gitleaks image in separate preflight steps, and removes the temporary
  checkout credential before invoking the scanner.
- The third-party inventory now includes generated renderer payloads and
  renderer-license manifests when present. The Android workflow is configured
  to publish this inventory with its APK verification reports.
- The third-party inventory helper now detects Git LFS pointer files and
  reports the payload OID and declared byte size instead of hashing the
  pointer text as though it were the native binary.
- The privacy policy now records what the static source review confirms and
  what still requires dependency, runtime-network, retention, and deletion
  testing.

The commits are source/config/documentation changes only. The full Git-history
scan, four-ABI Android build, final APK renderer check, inventory generation,
and runtime privacy tests remain **pending until a successful CI run or test
evidence is available**.

## Blocking items before public visibility or binary redistribution

### 1. Third-party license and provenance inventory

The current THIRD_PARTY_LICENSES.md explicitly records unresolved redistribution questions. Examples include:

- Exact source revisions and per-library checksums for extracted renderer binaries.
- Runtime vendor/build provenance and redistribution terms for bundled Java runtimes.
- Missing or unverified license/source mapping for selected JARs, including nide8auth and ResConfHack.
- Required license texts/notices for Caciocavallo, authlib-injector and other bundled dependencies.
- Complete mapping of the tracked JAR, AAR, native library and archive payloads to source, version, license and notices.

Run bash tools/audit-third-party-assets.sh and resolve every entry requiring source/license mapping. Preserve upstream notices and corresponding source where required. A project-level GPL-3.0 license does not relicense third-party payloads.

### 2. Secrets and Git history

- Run the complete secrets scan against the current tree and all reachable Git history.
- Review historical commits for credentials, tokens, signing material, private endpoints and personal data.
- If a credential was ever committed, revoke/rotate it; deleting it from the current tree is not sufficient.
- Do not rewrite Git history as part of this preparation without explicit authorization.

### 3. CI and build verification

- Confirm the EGL provider and ELF SONAME native C harnesses pass in GitHub Actions. The latest runs for the current `backup` head failed; logs were unavailable through the current GitHub log endpoint, so the cause remains undetermined.
- Confirm Android NDK native compilation succeeds for arm64-v8a, armeabi-v7a, x86 and x86_64.
- Added a standalone ELF SONAME patch module and malformed-input host regression fixtures on `backup`. The latest associated APK and secrets-scan workflow runs failed; the test execution result is therefore not verified. Retrieve actionable CI logs and obtain a green run before public visibility.
- Exercise both memfd and fallback temporary-file paths on Android and verify descriptor/file cleanup.
- Confirm final APK native dependency closure and renderer payload audits.
- Inspect APK contents and signatures. Do not equate a successful compile with a successful Minecraft launch.

### 4. Runtime and renderer verification

- Exercise real EGL provider loading with and without namespace bypass on Android.
- Test EGL/OSMesa context creation, current, swap, destroy, resize and Activity surface recreation.
- Test sequential launch/shutdown and ensure provider handles remain valid while consumers may retain function pointers.
- Keep VirGL disabled until its vtest server, host-EGL, socket and swap lifecycle are implemented and tested.
- Publish a renderer/device support matrix that distinguishes implemented, experimental, unsupported and untested combinations.

### 5. Repository settings and publication

- Verify branch protections, Actions permissions, issue/reporting settings and release-secret handling.
- Confirm that no private or generated build artifacts are tracked unintentionally.
- Review all public-facing documentation and attribution.
- Only the repository owner should change visibility. This checklist does not authorize or perform that change.

## Latest CI evidence (2026-12-23)

- `SJ Launcher Full Git History Secrets Scan`: run [51312330015](https://github.com/SJLauncherDev/SJLauncher/actions/runs/51312330015), commit `fc5508de30e9302c97746dcb9feb30580c9b4e56`, completed with failure.
- Job metadata returned a failed job but no step details; the log endpoint returned `BlobNotFound`. The failure cause and whether Gitleaks executed are unknown.
- Zalith asset import run [51311908547](https://github.com/SJLauncherDev/SJLauncher/actions/runs/51311908547) also failed; step details and logs were unavailable. Do not assume the import succeeded.
- Earlier APK workflow run [51300519032](https://github.com/SJLauncherDev/SJLauncher/actions/runs/51300519032) failed; APK build and packaging remain unverified.
- Repository was confirmed private during this review. Open PR #21 targets `main`; this preparation does not merge, retarget, or modify `main`.

## Public-preparation work order

1. **Secrets:** obtain a complete successful full-history scan. Review findings privately and rotate exposed credentials.
2. **Licenses:** close every unresolved item in `THIRD_PARTY_LICENSES.md`, especially Caciocavallo, authlib-injector, nide8auth, ResConfHack, JNA, renderer binaries and Java runtimes.
3. **Workflow safety:** keep least-privilege permissions, restrict write workflows to `backup`, pin third-party Actions to reviewed immutable commit SHAs, and verify fork/PR behavior.
4. **Build:** get green native tests and Android builds; inspect the actual APK for intended native libraries, ABI folders, signatures and checksums.
5. **Privacy:** verify `PRIVACY_POLICY.md` against actual network requests, authentication flows, analytics, diagnostics and data retention.
6. **Publication review:** inspect tracked files and reachable history for personal data, private logs, generated artifacts, credentials and internal endpoints. Recheck branch protections and release permissions.

Do not mark an item complete based only on a workflow being queued or started. Record the exact successful run and commit for each verified check.

## CI result after these changes (2026-12-23)

- Secrets scan run [51313618638](https://github.com/SJLauncherDev/SJLauncher/actions/runs/51313618638) for commit `45a1ef83d5daf80431f4b5d8828141ae8f3f446c` completed with failure. Its job reports `runner_id=0` and an empty step list; the log download endpoint is unavailable. This does **not** establish that Gitleaks executed or found a secret.
- Android build run [51313624865](https://github.com/SJLauncherDev/SJLauncher/actions/runs/51313624865) was cancelled during rapid successive pushes; its job also has no assigned runner and no executed steps. It provides no build or APK evidence.
- Earlier Android run [51313408328](https://github.com/SJLauncherDev/SJLauncher/actions/runs/51313408328) and secrets scan run [51313408208](https://github.com/SJLauncherDev/SJLauncher/actions/runs/51313408208) failed with no runner assignment/step records; log downloads returned `BlobNotFound`.
- The latest CI metadata therefore points to a GitHub Actions runner/job-start problem or unavailable job logs, not a diagnosed source/test failure. Do not claim the scan, build, renderer check, or tests passed. Investigate Actions runner availability/usage and obtain a run with actual step records before relying on CI evidence.
- Repository metadata still reports `private: true`. No visibility change, release, or `main` branch modification was made.

## Decision

**Keep the repository private for now.** Documentation and source-level hardening have progressed, but unresolved third-party license/provenance entries and incomplete security/build/device verification remain publication blockers. Reassess this checklist after those items are closed.

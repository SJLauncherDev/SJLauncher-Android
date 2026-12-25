# SJ Launcher — Security & Supply-Chain Audit

**Branch:** `backup`  
**Audited HEAD:** `908cbb36d5bbc10a48b58b933c2f14fc79bc97d5`  
**Scope:** Gradle dependency resolution, Maven repositories, external downloads, JAR/native asset integrity, GitHub Actions permissions, and software-supply-chain controls.  
**Method:** Read-only inspection of tracked repository files and workflow definitions. No workflow was executed; no dependency vulnerability database, binary payload, APK, or device was tested.

## Executive summary

The repository has several useful baseline controls: exact versions for declared Gradle dependencies, a content filter for the Microsoft Azure Maven feed, a SHA-256-pinned Zalith renderer APK, generated asset manifests, and mostly read-only workflow permissions with write access isolated to jobs that need it.

The supply-chain posture is **partially controlled, not yet release-grade**. The most important gaps are the absence of Gradle dependency locking and artifact verification metadata, mutable GitHub Action/toolchain references, incomplete integrity checks for imported assets, and an AI-review workflow that installs an unpinned Python package while receiving a repository secret.

## Findings

### S1 — High: AI review workflow executes an unpinned package with an API secret in scope

**Evidence**
- `.github/workflows/ai-agents.yml` installs `openai-agents` without a version pin after upgrading pip.
- The workflow passes `secrets.OPENAI_API_KEY` into the job environment.
- The workflow runs on pushes to `backup` and accepts manually supplied task and file-path inputs.

**Risk**
A package update or compromised dependency could alter code executed in a job where the API key is available. The agent receives repository source text, so repository contents should also be treated as untrusted prompt input. The workflow's `contents: read` permission and lack of repository write tools reduce impact, but do not remove secret-exposure risk.

**Recommended control**
Pin the SDK and its transitive dependency set (or install from a hash-locked requirements file); pin pip/bootstrap tooling; use a dedicated, narrowly scoped API credential; avoid exposing secrets to untrusted pull-request contexts; and keep the agent's read-only design. Consider running the model call in a separate job after source collection, with no checkout scripts or repository code executed in that secret-bearing job.

### S2 — High: Gradle dependency locking and dependency verification are not present

**Evidence**
- `settings.gradle`, root `build.gradle`, and `app/build.gradle` declare plugin and Maven repositories and direct dependency versions.
- The tracked tree contains no `gradle/verification-metadata.xml`, dependency lockfiles, or version catalog.
- Dependencies include AndroidX, Gson, exp4j, MSAL, ByteHook, Commons Compress, XZ, and test libraries.

**Risk**
Exact direct versions do not freeze the complete transitive graph or verify downloaded artifact bytes. A changed transitive resolution or compromised repository artifact could enter a future build without a reviewed source change.

**Recommended control**
Enable Gradle dependency locking for resolvable configurations and Gradle dependency verification with reviewed SHA-256 checksums/signatures. Generate and commit verification metadata from a trusted, reviewed dependency resolution. Add an update procedure for dependency versions and verification metadata.

### S3 — High: GitHub Actions and Rust toolchain references are mutable tags/channels

**Evidence**
- Workflows reference actions by tags such as `actions/checkout@v4`, `actions/setup-java@v4`, `actions/cache@v4`, `actions/upload-artifact@v4`, `actions/download-artifact@v4`, `android-actions/setup-android@v3`, and `gitleaks/gitleaks-action@v3`.
- Rust workflows use `dtolnay/rust-toolchain@stable`.
- The Android NDK, SDK platform, build-tools, CMake, and JDK major are specified, but action implementations and the Rust stable compiler are not immutable.

**Risk**
A tag or channel can move to a different implementation/toolchain between builds, reducing reproducibility and increasing exposure to upstream account or release compromise.

**Recommended control**
Pin third-party Actions to reviewed full commit SHAs, retain a comment with the corresponding release tag, and update pins through a documented review process. Pin Rust to an explicit toolchain version and record the complete build environment.

### S4 — Medium: Imported runtime asset checksums are generated from the imported files themselves

**Evidence**
- `.github/workflows/import-zalith-assets.yml` checks out a fixed Zalith source commit and imports Components/Runtime assets.
- It generates `COMPONENTS-MANIFEST.md` and `RUNTIME-MANIFEST.md` by hashing the files after import.
- Runtime `SHA256SUMS` files are generated from the runtime archives in the same workflow.
- The JNA native import path checks a minimum size and ELF magic, but does not compare against an independently pinned per-file digest.

**Risk**
These manifests are useful for detecting later changes, but because expected digests are created from the bytes being imported, they do not independently authenticate those bytes at import time. ELF magic and size checks do not establish provenance, ABI correctness, or file integrity.

**Recommended control**
Maintain a reviewed source-to-destination manifest with independently obtained expected hashes for every imported JAR, archive, and native binary. Verify each file before committing. Record source commit, upstream path, release/version, digest, and license/notice mapping. Keep the generated inventory separate from the trusted expected-hash file.

### S5 — Medium: Renderer APK pinning is good, but extracted native files lack per-file and dependency validation

**Evidence**
- `app/build.gradle` pins Zalith Launcher 2.9.3 renderer APK with SHA-256 `f11724c0d23c81c24c358e8802d178e321b8ee961335058583134296dc01268b`.
- The download is hashed before use and the extracted entries are listed in a generated source manifest.
- Extraction checks non-empty files; CI checks ELF class and machine for imported libraries.
- The workflow does not validate each library's `DT_NEEDED`, SONAME, exported/imported symbols, or compare the extracted set to a separately reviewed allow-list.

**Risk**
The APK digest authenticates the pinned container, but it does not prove each extracted library is compatible with SJ Launcher or safe to load. Architecture checks alone are insufficient for native dependency closure.

**Recommended control**
Keep the APK digest pin; add a reviewed per-ABI native manifest with SHA-256, SONAME, `DT_NEEDED`, and required symbols. Fail the build for unresolved dependencies, unexpected libraries, duplicate SONAMEs, or missing backend requirements.

### S6 — Medium: Broad local JAR inclusion can silently add untracked dependencies

**Evidence**
- `app/build.gradle` uses `implementation fileTree(include: ['*.jar'], dir: 'libs')`.

**Risk**
Any JAR copied into `app/libs` becomes a dependency without an explicit coordinate, version, checksum, or license mapping in the Gradle declaration.

**Recommended control**
Replace broad inclusion with explicit file dependencies and a checked-in inventory containing origin, version, SHA-256, and license. If the fileTree is retained, add a CI allow-list and fail on unknown files.

### S7 — Medium: Import workflow has repository write permission and pushes generated binary assets

**Evidence**
- `.github/workflows/import-zalith-assets.yml` grants `contents: write` to its import job.
- It clones a fixed upstream commit, copies assets, then commits and pushes to `backup`.
- It uses `actions/checkout@v4` and a GitHub-hosted runner.

**Risk**
This is a legitimate write workflow, but it is a high-impact supply-chain path because it can add executable JARs, runtime archives, and native libraries directly to the branch. A compromised action, runner step, or upstream source can change shipped payloads.

**Recommended control**
Keep write permission job-scoped; pin actions by SHA; validate all expected file hashes and source paths before the commit; generate a reviewable inventory; and consider producing an artifact or pull request for human approval rather than automatically pushing executable payloads.

### S8 — Low/Medium: Maven repository boundaries are mostly explicit but need ongoing enforcement

**Evidence**
- Plugin repositories are Google, Maven Central, and Gradle Plugin Portal.
- Dependency repositories include Google, Maven Central, and the Microsoft Azure Duo feed.
- The Azure feed has a content filter restricting it to `com.microsoft.device.display` in `settings.gradle`.

**Assessment**
The Azure feed group filter is a positive control. There is no evidence in the inspected configuration of repository content verification, dependency signature enforcement, or a policy preventing future repository additions from broadening trust.

**Recommended control**
Preserve the narrow content filter, centralize repository declarations, and require review for new repositories or group filters. Verify artifacts through Gradle dependency verification.

### S9 — Low/Medium: Build outputs are signed and checked, but provenance/attestation is not established

**Evidence**
- `.github/workflows/rust-android-ffi.yml` separates build and publish jobs; the publish job receives `contents: write`.
- APKs are checked with `apksigner` and `zipalign` before and after signing.
- The signing keystore is decoded into a runner-temporary file with restrictive umask and removed after signing.
- No build provenance attestation, SBOM publication, or signed source-to-binary manifest is defined in the inspected workflow.

**Risk**
APK signing proves possession of the signing key and protects package integrity, but it does not independently prove which exact source, dependencies, and build environment produced the APK.

**Recommended control**
Generate an SBOM for each release, attach build provenance/attestation, record source commit and toolchain versions, and publish SHA-256 digests for both APKs. Keep signing secrets limited to the isolated publish job.

## Positive controls observed

- Declared direct Gradle dependency versions are explicit.
- The Microsoft Azure Maven repository is restricted to a specific dependency group in settings.
- Renderer APK downloads are verified against a fixed SHA-256 before extraction.
- Native renderer extraction uses temporary files and rejects empty output.
- CI checks ELF class and machine for imported renderer binaries across four ABIs.
- Most workflows declare `contents: read`; write permissions are scoped to the asset-import and release-publish jobs.
- The secrets scan checks the complete `backup` history with `fetch-depth: 0` and disables comment/artifact upload.
- Release signing occurs in a separate job after build artifacts are transferred.

## Recommended remediation order

1. Pin Actions to full commit SHAs and pin Rust/Python tooling.
2. Add Gradle dependency locking and dependency verification metadata.
3. Remove unpinned `openai-agents` installation from the secret-bearing workflow; use a hash-locked dependency set and isolate the API call.
4. Add independently reviewed per-file hashes for imported Components, Runtime, and renderer libraries.
5. Replace broad `app/libs` JAR inclusion with explicit declarations or a strict allow-list.
6. Add native dependency/symbol checks, SBOM generation, and build provenance attestations.

## Scope limitations

- This is a source-configuration audit, not a live vulnerability scan.
- No Maven artifacts, Python packages, GitHub Action commits, runtime archives, JAR payloads, native ELF payloads, or APKs were downloaded and inspected as part of this audit.
- No GitHub Actions run, Gradle build, unit test, signing operation, or device launch was performed.
- Findings describe the inspected `backup` source at the audited HEAD only; they do not establish current upstream vulnerability status or legal clearance.


## Remediation update — 2026-12-23

The following source-level fixes were applied on `backup` after the original audit:

- All `uses:` references in the six tracked workflows were changed from mutable version tags to full 40-character Git commit SHAs. A release-tag comment is retained beside each action pin.
- Both Rust workflows now pin the Rust toolchain to `1.100.1` and pin the `dtolnay/rust-toolchain` action implementation to a full commit SHA.
- The Gradle dependency verification workflow, AI workflow, asset import workflow, APK build/release workflow, and full-history secrets scan also use immutable action commit references.
- The Gradle dependency locking bootstrap changes are documented separately in `docs/GRADLE_DEPENDENCY_LOCKING.md`.

### Verification boundary

A source scan of all six tracked workflow files found no remaining tag/channel-based `uses:` references. The action SHAs were read from the corresponding upstream GitHub tag/branch references at the time of this change. Rust 1.100.1 is the explicit compiler toolchain selected for reproducibility.

These are source-level checks only. The workflows have not yet been executed after pinning, so action compatibility, Rust build compatibility, and end-to-end CI success remain unverified. The original audit findings S1, S2, S4, S5, S6, S8, and S9 are not resolved by this action-pinning change. S3 is remediated for the six currently tracked workflow files, subject to periodic reviewed updates.

# Third-party Runtime and Components Integrity Audit

**Audit date:** 2026-12-23  
**Audited branch:** `backup`  
**Audited source HEAD:** `ed7d5010b5ff6cdbc23809929917f635aba91582`  
**Scope:** bundled Zalith-derived Components and Runtime assets, import provenance, manifests, archive/native integrity controls, and third-party licensing evidence.

## Executive result

The repository contains real bundled asset paths and SHA-256 manifests, and the import workflow now checks out an immutable Zalith source commit. However, the current tracked manifests do not reflect that workflow's pinned source commit, and the available checksums are generated from the imported payload itself. They therefore detect later accidental changes only when compared with a separately trusted baseline; they do not independently prove upstream authenticity.

This is a source/configuration audit. Binary contents, upstream release signatures, JAR internals, ELF dependencies, and final APK payloads were not downloaded or executed in this audit.

## Inventory observed in the Git tree

| Area | Tracked paths observed |
|---|---:|
| Components files | 51 |
| Component JAR files | 37 |
| Runtime files | 104 |
| JNA native `.so` files | 28 |
| Java runtime `.tar.xz` archives | 19 |
| Java runtime families | 8, 17, 21, 25 |
| JNA version directories | 5.13.0 through 5.19.1 |

The Runtime tree contains four ABI directories for JNA: `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`. Java 25 has no x86 archive in the tracked tree; the other listed Java families contain the four ABI archives.

## Findings

### T1 — High: tracked source manifests are stale and contradict the current importer

The tracked `Components/COMPONENTS-MANIFEST.md`, `Components/SOURCE-INFO.txt`, `Runtime/RUNTIME-MANIFEST.md`, and asset README files identify ZalithLauncher2 `main` as the source and record the 2026-12-22 import timestamp.

The current `.github/workflows/import-zalith-assets.yml` instead fetches and checks out immutable source commit `8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f`. The tracked manifests therefore do not describe the importer currently in the repository. The importer should regenerate and commit manifests after its pinned import, and the README/SOURCE-INFO text should consistently record the exact commit.

### T2 — High: self-generated checksums are not independent authenticity proofs

The import workflow computes runtime `SHA256SUMS` directly from the downloaded/copied `.tar.xz` files. It also computes Components and Runtime manifests from the resulting local asset directories.

This is useful for detecting later corruption relative to a committed manifest, but it does not independently establish that the first imported bytes match a trusted upstream checksum or signed release. A compromised or incorrect import can produce matching self-generated hashes.

Required improvement: obtain upstream-published checksums or signed release attestations from a trusted source, verify them before copying, and preserve the provenance record. If upstream does not publish checksums, explicitly label the hash as an SJ import digest and document the independent verification method (for example, a separately reviewed source commit plus reproducible source-to-payload mapping).

### T3 — High: JNA per-file integrity enforcement is not demonstrated

The Runtime manifest lists SHA-256 values for all 28 JNA native files, but the inspected runtime installer source does not show a manifest-driven per-file JNA checksum verification path. The manifest alone is not an enforcement mechanism.

Required improvement: verify each selected JNA `.so` against a trusted, parsed manifest before it is copied or loaded; reject missing, duplicate, malformed, unexpected, or mismatching entries. Add tests for tampering and missing ABI files.

### T4 — High: Component JAR install-time digest enforcement is not demonstrated

The Components manifest lists hashes for the 37 JARs, but the audited Components documentation and installer path do not establish that every JAR is checked against that manifest at install/use time. A file can be changed after import without the install flow necessarily detecting it.

Required improvement: add a strict manifest parser and verify every JAR before installation/use. Ensure the manifest covers exactly the intended files and rejects unlisted extra JARs and missing files. Include tests for altered, truncated, missing, and unexpected files.

### T5 — Medium: upstream commit pinning exists in workflow but is not yet reflected in the asset provenance

The importer pins Zalith source commit `8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f` and fetches LFS content for that commit. This is materially better than following a moving branch. The tracked manifests currently retain old branch-based provenance, so an auditor cannot reliably connect the checked-in payloads to the pinned importer commit.

Required improvement: regenerate manifests from the exact pinned import, record the commit and import workflow run/commit, and verify the generated manifest is committed atomically with the payload.

### T6 — Medium: license and binary-source mapping remains incomplete

`THIRD_PARTY_LICENSES.md` correctly warns that the SJ Launcher GPL-3.0 project license does not automatically relicense third-party payloads. It also records unresolved source/license mapping for several JARs and native dependencies.

Required improvement: create a file-level inventory mapping each JAR, runtime archive, JNA native, and imported native library to project, version, exact source URL/commit or release, license, notice file, and redistribution/source-offer obligations. Keep source code or corresponding-source instructions where the applicable license requires them.

### T7 — Medium: runtime archive structural checks do not establish full binary compatibility

The runtime installer performs archive and ELF header/architecture checks for key runtime files. Those checks do not establish ELF `DT_NEEDED` resolution, SONAME consistency, exported-symbol compatibility, or successful Android linker loading. JAR presence likewise does not prove loader/runtime compatibility.

Required improvement: add per-ABI ELF dependency/symbol validation and Java/JNA runtime smoke tests in CI. Validate the final APK contents, not only the source asset directories.

### T8 — Low/Medium: no automated repository-wide asset integrity gate is established

The repository has manifests, but this audit did not find a dedicated CI gate that compares every tracked asset against its manifest and fails on missing, extra, or changed files. The manifest generation workflow can create a new baseline; it should not silently bless arbitrary changes.

Required improvement: add a read-only verification job that checks manifest coverage and hashes without regenerating or rewriting expected hashes. Run it on pull requests and manual dispatch.

## Positive controls observed

- The importer fetches a specific ZalithLauncher2 commit rather than an unpinned branch.
- Git LFS is initialized and fetched for the selected source commit.
- JNA native payloads are fetched from the raw URL for the same pinned source commit and checked for ELF magic and a minimum size during import.
- Runtime archive checksums and complete asset manifests are generated and committed with the imported payload.
- Runtime extraction code includes archive path containment checks and runtime ELF header/architecture checks.
- The license register explicitly warns that the initial inventory is not legal clearance.

## Required remediation order

1. Regenerate all tracked asset manifests from the pinned Zalith commit and update stale source descriptions.
2. Implement strict manifest-based runtime/JNA and Components/JAR verification in the application.
3. Add an independent upstream checksum/signature verification step where upstream evidence exists; clearly distinguish independent hashes from local import hashes.
4. Add a read-only CI integrity gate for missing, extra, and mismatching assets.
5. Complete file-level license/source mapping and per-ABI native dependency checks.
6. Inspect the built APK and run runtime/JAR smoke tests on supported ABIs.

## Verification boundary

No source files were modified as part of this audit. No APK was built or inspected; no JAR or native payload was executed; no ELF dependency or symbol table was inspected; no device test was performed. This report records findings from repository tree and source/configuration inspection only.

# SJ Hybrid Core Engine Audit

Date: 2026-12-23
Audited branch: `backup`
Baseline commit: `1dd77dc272cd9412a866bb23f85a01fbbd8abc55`

## Scope

Static source review of the Java orchestration facade, launch validation and dispatch, runtime and component asset installation, native launch bridge, renderer preflight, Minecraft native-library validation, and JNI launcher entry point.

This is a source audit. It is not an Android build, APK inspection, ELF dependency/symbol audit, or device launch test.

## Architecture observed

The authoritative launch path is:

`SJHybridCore.launch -> SJLaunchEngine.launch -> NativeLaunchBridge.launch -> SJNativeLauncher.cpp -> JNI_CreateJavaVM / game main class`.

The Java engine remains authoritative. The Rust launch-contract snapshot is diagnostic/shadow validation only and does not replace or gate the Java launch path. Renderer preflight runs before JVM startup. Native launch uses a process-wide mutex to reject concurrent launch requests and rejects switching to a different JVM path while an existing JVM handle remains active.

## Findings

| ID | Severity | Finding | Status |
| --- | --- | --- | --- |
| CE-01 | High | Components and JNA files were copied from APK assets without checking their committed manifest SHA-256 entries. The manifest was installed but not enforced for those files. | Fixed in this change |
| CE-02 | Medium | Minecraft native validation checks ELF magic, class, endianness and machine, but does not recursively resolve DT_NEEDED, SONAME or exported-symbol compatibility. | Open; validation boundary documented |
| CE-03 | Medium | VirGL, Freedreno and Panfrost are registered but RendererLoader explicitly rejects them because the required OSMesa-to-EGL/context bridge is not present. | Safe rejection; backend not launch-ready |
| CE-04 | Medium | Rust contract validation is optional shadow validation; it is not the production launch contract and does not invoke the JVM. | Intentional architecture; do not describe as Rust-owned launch |
| CE-05 | Medium | Source-level checks cannot establish successful JVM creation, renderer activation, or Minecraft startup on physical devices. | Requires CI/device validation |

## Integrity fix CE-01

`SJBundledAssetInstaller` now:

1. Copies the Components and Runtime manifests into the staging area before copying payload files.
2. Checks every bundled component payload selected for installation against the exact manifest path and SHA-256.
3. Checks every device-ABI JNA `libjnidispatch.so` copied into staging against the Runtime manifest.
4. Rejects missing manifest entries, duplicate manifest paths, unsafe relative paths, missing files, and digest mismatches.
5. Performs these checks before replacing the installed Components and JNA directories.

The existing Java runtime archive checksum validation remains in place.

The manifest hashes are local import integrity baselines. They are not independent upstream-published checksums or cryptographic signatures. APK signing protects the shipped manifest and payload as a package; it does not prove upstream origin.

## Remaining verification

- Run Java unit tests and Android compilation for all supported source ABIs.
- Exercise successful and deliberately corrupted component/JNA asset installs.
- Inspect renderer and runtime ELF DT_NEEDED / SONAME / symbol compatibility for each ABI.
- Build and inspect the final APK to confirm renderer and launcher native payload packaging.
- Run launch smoke tests on physical devices and capture JVM, renderer and game startup logs.

## Audit conclusion

The launch architecture has a clear Java-to-JNI path and explicit runtime/renderer preflight. The manifest enforcement gap for installed Components and JNA payloads is fixed at source level. This does not certify the full hybrid engine as production-ready: renderer bridge completeness, native dependency compatibility, APK contents and device launch behavior still require separate validation.

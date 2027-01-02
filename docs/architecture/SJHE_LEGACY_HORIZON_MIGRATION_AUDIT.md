# SJHE Legacy Horizon Integration Migration Audit

Branch: `sjhe-native-host-migration`

## Scope

This audit covers the Android application integration under `app/src/main`.
It does not classify the vendored `third_party/starling` Horizon codebase as
legacy: that tree is an upstream engine dependency and must not be deleted as
part of cleaning the old Android integration.

## Current files and disposition

| File | Current responsibility | Disposition |
| --- | --- | --- |
| `com/eka/sjlauncher/HorizonInstaller.java` | Extracts the bundled `engine-data.zip` resource bundle and verifies resource markers/files such as `attributes.json` and `registries.json`. | Keep for now. This is a game-resource installer, not the new version/ABI native runtime installer. Migrate its resource-bundle responsibility separately before removal. |
| `com/eka/sjlauncher/HorizonEngineSupport.java` | Android device checks, native library checks, backend policy and runtime readiness gate. | Keep and migrate incrementally. It is still the central compatibility boundary. |
| `com/eka/sjlauncher/HorizonInstanceStorage.java` | Engine home/cache, per-instance directories and session directory paths. | Keep until all callers use an SJHE-owned storage API and path migration is tested. |
| `com/eka/sjlauncher/HorizonSessionManager.java` | Builds the account session file consumed by the Horizon launch path. | Keep until the replacement launch/session contract is implemented and tested. |
| `com/eka/sjlauncher/HorizonInstallerDialog.java` | Progress UI for the resource installer flow. | Keep until the resource installation UI is migrated. |
| `dev/horizon/android/HorizonInstaller.java` | Deprecated compatibility facade for the retired native installer. | Candidate for removal only after a complete branch-wide reference check confirms no callers or reflection-based use. |
| `io/github/juanluci/starling/HorizonImport.java` | Imports worlds/resource packs from the separate Horizon Android documents provider into Starling. | Keep. This is Starling interoperability, not the retired native installer. |

## New SJHE runtime installation boundary

The new `SJHERuntimeInstallationManager` handles a different responsibility:
installing a staged, exact-version and exact-ABI native runtime profile under
the SJHE runtime root. It validates the manifest before and after copying,
publishes through a temporary directory, and refuses to overwrite an existing
destination.

The current bundled profiles for Horizon 26.3, 26.4 and 26.4.1 are metadata-only
(`files.count=0`). Therefore, no native payload can currently be installed
from those profiles and native launch must remain disabled.

## Safe migration order

1. Keep the existing resource-bundle installer separate from native runtime installation.
2. Define the SJHE-owned engine-resource and native-runtime directory contracts.
3. Migrate resource installation callers and progress UI without changing the user-facing screens.
4. Migrate instance storage and session creation only after their consumers use the replacement contracts.
5. Run branch-wide reference checks, Android compilation and relevant unit tests.
6. Remove the deprecated compatibility facade only after zero references are proven.
7. Remove any remaining legacy files individually, with a separate commit and verification.

## Deletion decision

No legacy Java source file is deleted by this audit. A name containing
`Horizon` is not sufficient evidence that a file is obsolete. In particular,
removing `HorizonInstaller.java` now would remove the existing resource-bundle
installation path, which the new native runtime manager does not replace.

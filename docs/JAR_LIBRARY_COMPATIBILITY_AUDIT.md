# SJ Launcher JAR & Library Compatibility Audit

Status: **Source and manifest audit; artifact execution/build verification pending**  
Target branch: `backup`

## 1. Scope

Reviewed `app/build.gradle`, `MinecraftClasspathBuilder.java`, `LibraryComponents.java`, `SJComponentInstaller.java`, `SJBundledAssetInstaller.java`, `Components/COMPONENTS-MANIFEST.md`, `Runtime/RUNTIME-MANIFEST.md`, and root `THIRD_PARTY_LICENSES.md`.

## 2. Bundled component inventory

- The Components manifest records SHA-256 values for the imported JAR assets and identifies the immediate source as `SJLauncherDev/ZalithLauncher2` branch `main`; it does not pin the upstream commit used at import time.
- The installer explicitly copies authlib-injector, nide8auth, ResConfHack, Caciocavallo 8/17 JARs, launcher helper JARs, and selected LWJGL 3.3.3/3.4.1 modules from APK assets into app-private storage.
- The installer checks that copied assets are non-empty, but it does not compare each copied JAR against the SHA-256 in `COMPONENTS-MANIFEST.md`. The manifest therefore documents expected hashes but is not an enforced install-time integrity check.
- LWJGL module lists are explicit in the installer. A future upstream module addition will not automatically be copied unless the Java list is updated.
- The manifest includes `lwjgl-vulkan.jar` and several optional modules. Their presence does not prove that the matching native implementation or runtime support is available for every device/renderer.

## 3. LWJGL compatibility

- Both LWJGL 3.3.3 and 3.4.1 component sets are bundled.
- The manifest records hashes for the merged-modules JAR and individual module JARs, but exact Maven Central/upstream artifact coordinates and release provenance are not pinned in the component manifest.
- No source-level compatibility matrix was found mapping Minecraft version / loader / Java major to a single supported LWJGL version and module set.
- The launcher should choose one coherent LWJGL release set per game profile; mixing 3.3.3 and 3.4.1 modules can cause class duplication or native/API mismatch.
- LWJGL native binaries are distinct from Java module JARs. This audit does not establish that every required LWJGL native library is present, ABI-correct, or compatible with the selected renderer.

## 4. Classpath construction

- `MinecraftClasspathBuilder` uses an insertion-ordered set to deduplicate classpath entries and appends the Minecraft client JAR.
- It applies `MinecraftLibraryRules` before adding libraries and prefers explicit `downloads.artifact.path` metadata.
- Classifier-only native artifacts are intentionally excluded from the ordinary Java classpath, which is appropriate when they are handled by native extraction separately.
- Legacy coordinate-to-path fallback exists for metadata without an explicit artifact path.
- Canonical-path validation prevents a resolved library path from escaping the libraries directory.
- Missing required JARs fail classpath construction rather than silently being ignored.
- This source audit did not establish that every loader-specific metadata shape (Forge, NeoForge, Fabric, Quilt, OptiFine) produces a complete and ordered classpath. Dedicated fixture tests are needed.

## 5. Gradle dependency and reproducibility observations

- `app/build.gradle` pins direct Android/Maven dependencies to explicit versions, including Gson 2.11.0, exp4j 0.4.8, MSAL 5.10.2, ByteHook 1.0.10, Commons Compress 1.27.1, and XZ 1.10.
- The app also uses `fileTree` for every `*.jar` in `app/libs`; this is a broad inclusion rule rather than an explicit per-artifact allow-list.
- No Gradle dependency lock or dependency-verification metadata was established by the files reviewed. Transitive dependency resolution may therefore change independently of the direct version declarations.
- Forge and NeoForge installer agents are generated as assets from project tasks; their exact build inputs and resulting JAR digests should be included in release inventory.
- No Gradle build, dependency report, JAR execution test, or final APK inspection was performed as part of this audit.

## 6. License and source mapping blockers

The root `THIRD_PARTY_LICENSES.md` explicitly identifies the following unresolved items:

1. **Caciocavallo / Caciocavallo 17:** upstream GPL-2.0-only; exact source commit/build mapping is missing and GPL-2.0 text is not in the current bundled license list.
2. **authlib-injector:** AGPL-3.0-or-later with a project-specific exception; preserve the complete exception text and verify the actual use meets its conditions.
3. **nide8auth.jar:** original project, exact version, license, and redistribution permission remain unknown.
4. **ResConfHack.jar:** Pojav-derived source/license scope and modified source mapping remain unresolved.
5. **LWJGL:** BSD-3-Clause is identified, but exact artifact/version mapping and any separately licensed merged-module content still need verification.
6. **JNA:** Apache-2.0 OR LGPL-2.1-or-later is identified for upstream 5.19.1; select and preserve the applicable license/notice and map each native binary to its exact source artifact.
7. **Zalith imports:** current component/runtime manifests use the unpinned `main` branch and lack an immutable upstream commit reference.

These are redistribution blockers, not merely documentation polish. The repository's GPL-3.0 project license does not automatically relicense third-party JARs.

## 7. Readiness classification

- **Bundled JAR manifest with SHA-256 entries:** present.
- **Install-time non-empty checks:** present.
- **Install-time JAR hash verification:** absent in the reviewed installer.
- **LWJGL version sets:** 3.3.3 and 3.4.1 bundled; profile selection compatibility not proven.
- **Classpath path containment and missing-file checks:** present.
- **All loader classpath fixtures:** not verified.
- **Exact binary/source/license mapping:** incomplete; multiple release blockers remain.
- **Build and game execution tests:** not performed.

## 8. Required next checks

1. Add a strict component manifest parser and verify SHA-256 for every copied JAR before installation is committed; fail closed on missing, duplicate, malformed, or mismatched entries.
2. Pin the Zalith upstream source commit for Components and Runtime imports and record it in both manifests.
3. Identify and document the exact LWJGL artifact coordinates and source checksums; define a profile-to-LWJGL-version matrix and prohibit mixed module sets.
4. Add classpath fixture tests for vanilla, Fabric, Forge, NeoForge, Quilt, and OptiFine metadata, including rules, classifiers, duplicate entries, missing files, and path traversal.
5. Add Gradle dependency locking and dependency verification checksums; replace the broad `fileTree` rule with an explicit inventory if local JARs are intended.
6. Record generated Forge/NeoForge agent JAR hashes and source/build inputs.
7. Resolve nide8auth provenance and license, ResConfHack source obligations, Caciocavallo GPLv2 notices, authlib-injector exception text, and JNA license selection before distribution.
8. Build the APK and inspect its asset entries; verify installed component hashes and run representative game launches for each supported loader/Java combination.

## 9. Conclusion

SJ Launcher has a concrete bundled component inventory, explicit installation list, and a classpath builder with useful path and missing-file checks. However, the component hashes are not enforced during installation, LWJGL profile selection is not proven coherent, Gradle dependency reproducibility is incomplete, and several third-party JARs still have unresolved provenance or license obligations. This audit does not mark the JAR stack as release-ready.
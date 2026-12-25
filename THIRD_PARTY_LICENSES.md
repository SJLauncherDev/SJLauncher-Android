# Third-Party Licenses and Notices

SJ Launcher includes, integrates with, or may package components developed
by other projects. Those components are **not automatically relicensed**
under the repository's GPL-3.0 license. Each component remains subject to
its own license, notices, and redistribution conditions.

## Project license

- SJ Launcher project source: GNU General Public License v3.0
- Full license text: [LICENSE](LICENSE)

## Component inventory

The following is an initial tracking register, not a completed legal or
redistribution audit. Do not assume a component is cleared for
redistribution merely because it is listed here.

| Component / project | Intended role | License / status |
|---|---|---|
| Zalith Launcher 2 | Launcher code and imported components/runtime source | Upstream GPL-3.0 license has been identified. The current Components and Runtime manifests identify the upstream `main` branch and import timestamp, but do not record an immutable upstream commit SHA. The import is therefore branch-based rather than commit-pinned; record the exact upstream commit used for each import when available. This provenance gap does not by itself prove that every imported JAR, native library, runtime archive, or other payload is covered by GPL-3.0. Preserve upstream notices and verify each file's own license and source obligations before redistribution. |
| Starling / Horizon Android Java integration | NativeActivity host, Android/JNI callbacks, storage, keyboard and input bridge | Vendored Java sources under `app/src/main/java/io/github/juanluci/starling/` (including `StarlingActivity.java`, `LauncherActivity.java`, `DiagnosticsActivity.java` and related classes) first appear in SJ's initial upload commit `763b6cf2cd109c7805f4ca823059578501ee480f` (2026-12-06). The imported `StarlingActivity.java` is modified and is not byte-identical to the current upstream file; the exact donor commit and per-file provenance are not recorded, so the applicable historical license is **unverified**. Current Starling's license says code already present at commit `97dd36553a67cbd7af3038603464f7725b9efaa0` remains under MIT, while later additions are under PolyForm Shield 1.0.0 with Starling Additional Terms 1.0. Do not apply the current license retroactively or assume the SJ copies qualify for MIT without matching them to the historical source. The tracked asset license folder contains a Horizon logo notice but no full MIT-Horizon text. Resolve source lineage and preserve the exact applicable license/NOTICE before redistribution. Separately, current Starling's Sunrise build uses `libsunrise_android.so`, while SJ's activity and manifest still request `libhorizon_android.so`; the native integration is therefore not yet Sunrise-compatible. [Starling source and license](https://github.com/starling-client/starling) · [Horizon Android source](https://github.com/GoyDevv/Horizon-Android). |
| Zalith renderer binary bundle (GL4ES, Krypton/NG-GL4ES, MobileGlues, Kopper/Zink/Mesa, ANGLE and related native dependencies) | Native renderer libraries extracted into `app/src/main/jniLibs/<ABI>/` during Gradle build | **Immediate source is pinned:** `app/build.gradle` downloads the official ZalithLauncher2 `2.9.3` universal APK from the GitHub release URL and verifies SHA-256 `f11724c0d23c81c24c358e8802d178e321b8ee961335058583134296dc01268b` before extraction. The build task extracts every non-SJ-owned `.so` entry for `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64`; this happens at build time, not on app launch. The current Gradle task explicitly says SJLibraries is not used. The generated `RendererLicenses/ZALITH-RENDERER-SOURCE-MANIFEST.md` records release, APK digest, ABI and extracted filenames/sizes, but it is generated during build and is not currently present in the tracked source tree; it also does not record per-library hashes. The source tree's `jniLibs` entries are Git LFS pointer files (for example `libhorizon_android.so` points to a 118,430,088-byte LFS object), not ordinary 132-byte native binaries. The 45 tracked `.so` paths consist of 28 JNA native files and 17 JNI library paths; the latter are LFS pointers. The renderer APK digest pins the immediate package source, but exact per-library upstream source revisions and all transitive third-party notices still need mapping. Keep the full upstream APK license/notice inventory and per-library source/hash manifest with each release. Do not assume every extracted `.so` shares one license. [Zalith 2.9.3 release](https://github.com/ZalithLauncher/ZalithLauncher2/releases/tag/2.9.3) · [Zalith license and component inventory](https://github.com/ZalithLauncher/ZalithLauncher2/blob/main/README_EN_US.md). |
| GL4ES | OpenGL compatibility renderer | Upstream project identifies MIT licensing and the corresponding license text is present at `app/src/main/assets/licenses/GL4ES-LICENSE.txt`. The current native payload is imported from the pinned ZalithLauncher2 2.9.3 universal APK described above; exact GL4ES binary revision within that APK and its per-file SHA-256 are not yet independently mapped. |
| MobileGlues | Renderer | **LGPL-2.1 license text is present** at `app/src/main/assets/licenses/MOBILEGLUES-LICENSE.txt`. Exact binary/source mapping and applicable LGPL source/relink obligations remain to be verified. |
| ANGLE | Graphics translation layer | A BSD-style ANGLE license file is present at `app/src/main/assets/licenses/ANGLE-LICENSE.txt`. Each versioned ANGLE binary must retain its own upstream license and third-party dependency notices. |
| RANGLE | ANGLE packaging / automation | `RANGLE-LICENSE.txt` states MIT applies to packaging/automation only; it does **not** replace ANGLE's own BSD-style license or third-party notices. |
| Kopper / Zink / Mesa | Graphics stack components | `KOPPER-ZINK-LICENSE.txt` identifies MIT scope for specified original source areas; its own scope excludes a Zalith-derived GPL-3.0-or-later patch and Minecraft screenshots. `KOPPER-ZINK-THIRD-PARTY-NOTICES.txt` identifies Mesa and component-specific licensing. Do not treat every packaged renderer binary as MIT. |
| Mesa | Graphics stack | A base MIT text and a third-party notice are present. Mesa is a large distribution with file/component-specific licenses; map every shipped library to its source and applicable SPDX/license notices. |
| Krypton Wrapper | Renderer integration | **MIT license text is present** at `app/src/main/assets/licenses/KRYPTON-WRAPPER-LICENSE.txt`. Exact upstream revision and binary mapping remain to be verified. |
| Mojo AWT / Forge installer | Installer integration | `forge_installer/UPSTREAM_NOTICE.md` identifies MojoLauncher and LGPL-3.0 for the adapted installer flow. Both GPL-3.0 and LGPL-3.0 Mojo AWT license texts are present under renderer notices; exact file-to-license scope must be reconciled before redistribution. |
| Zalith Launcher 2 imported components | Launcher components / runtime payloads | GPL-3.0 upstream license text is bundled. Component and runtime manifests contain file hashes, but record the exact imported upstream commit and map each JAR/native/runtime archive to its own license before release. |
| LWJGL | Java native/game library | Upstream project identifies LWJGL 3 under BSD-3-Clause. The bundled Components manifest lists LWJGL 3.3.3 and 3.4.1 modules. Preserve the full BSD-3-Clause notice for binary redistribution and map each bundled module JAR to its exact upstream artifact/checksum. Verify whether any bundled merged/modified modules contain separately licensed code or notices; this entry does not cover unrelated native libraries. Source/license: [LWJGL repository](https://github.com/LWJGL/lwjgl3) and [official license](https://www.lwjgl.org/license). |
| JNA (Java Native Access) | JNI bridge used by the runtime | Upstream JNA 5.19.1 `LICENSE` declares `Apache-2.0 OR LGPL-2.1-or-later` and explicitly allows the distributor to choose either license. The Runtime manifest records native `libjnidispatch.so` for JNA directories 5.13.0, 5.14.0, 5.15.0, 5.16.0, 5.17.0, 5.18.0 and 5.19.1, with all four Android ABIs. The 5.17.0, 5.18.0 and 5.19.1 native SHA-256 values are identical per ABI, so the directory labels do not independently prove distinct upstream builds. Preserve the selected license and notices; verify each native binary against its exact upstream artifact/source and record the chosen license before release. [JNA source](https://github.com/java-native-access/jna) · [JNA 5.19.1 LICENSE](https://github.com/java-native-access/jna/blob/5.19.1/LICENSE). |
| Caciocavallo (Java 8-era) | AWT / Java2D compatibility | Upstream `PojavLauncherTeam/caciocavallo` repository identifies **GPL-2.0-only** and contains the GPLv2 license text. The bundled Components manifest lists `cacio-androidnw-1.10-SNAPSHOT.jar` and `cacio-shared-1.10-SNAPSHOT.jar`. Exact source commit/build mapping for these two Cacio JARs is not recorded. `ResConfHack.jar` is tracked separately below. GPL-2.0 text is not currently listed among the bundled license files; add the required notice/source materials and map each JAR before redistribution. [Pojav Caciocavallo source](https://github.com/PojavLauncherTeam/caciocavallo) · [upstream LICENSE](https://github.com/PojavLauncherTeam/caciocavallo/blob/master/LICENSE). |
| Caciocavallo 17 | AWT / Java2D compatibility for newer Java | Upstream `PojavLauncherTeam/caciocavallo17` repository identifies **GPL-2.0-only** and contains the GPLv2 license text. The bundled Components manifest lists `cacio-agent.jar`, `cacio-shared-1.19.1-SNAPSHOT.jar` and `cacio-tta-1.19.1-SNAPSHOT.jar`. The exact source commit/build mapping and any local modifications are not recorded. GPL-2.0 text is not currently listed among the bundled license files; add the required notice/source materials and map each JAR before redistribution. [Pojav Caciocavallo 17 source](https://github.com/PojavLauncherTeam/caciocavallo17) · [upstream LICENSE](https://github.com/PojavLauncherTeam/caciocavallo17/blob/master/LICENSE). |
| authlib-injector | External Yggdrasil authentication via Java agent | **AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception.** Upstream README states that unaltered binary bundling without static/dynamic linking, or loading it as a Java Agent, is covered by the exception. SJ's JAR is byte-identical to the file at the current ZalithLauncher2 `main` tree (Git blob `eeda97c2afac93cbec44c8a7ffe3016232148b2e`; SHA-256 in the Components manifest: `9c7f4343e6c82034958ffb48c14a2cb0c85928be7283103ce17da00c6d5a7b10`). Zalith history includes an explicit 1.2.7 update and a later `bump auth_libs version` commit; the exact version embedded in this imported JAR still needs verification. Preserve the full AGPL-with-exception text and verify the launcher uses the binary under the exception's conditions. [Upstream project/license](https://github.com/yushijinhun/authlib-injector) · [license terms](https://github.com/yushijinhun/authlib-injector/blob/develop/AGPLv3-with-authlib-injector-exception.txt). |
| nide8auth | External Nide8 authentication integration | **Unverified license and version.** SJ's JAR is byte-identical to the current ZalithLauncher2 `main` asset (Git blob `5d8afca88c648f92943d8fc9128731a25fd387e6`; SHA-256 in the Components manifest: `4ebfebc5b35acc489cef5ca4dc62659f58b94d01b5c2c14a41aef898a4b28dc4`). HMCL-PE also bundles a differently sized/different-blob `nide8auth.jar`, so that older copy cannot establish this file's version or license. Identify the original Nide8Auth project, exact release/source commit, license text and redistribution terms before release. |
| ResConfHack | Resolver compatibility helper used with Caciocavallo | SJ's JAR is byte-identical to the current ZalithLauncher2 asset and to a PojavLauncher asset (Git blob `1564aa64de2090601332050f5db59479d287290e`; SHA-256 in the Components manifest: `9b9e0df90d3555dfbe12b01f5fe0ec4f68ae116a35bc1d0c5a1ba327dd6e2d26`). PojavLauncher is identified as LGPL-3.0 at repository level, and its release notes describe a modified ResConfHack resolver change. However, the exact source commit, file-specific license scope and corresponding modified source are not yet mapped. Treat as Pojav-derived and **not cleared for redistribution** until the source and applicable LGPL obligations are verified. [PojavLauncher repository](https://github.com/PojavLauncherTeam/PojavLauncher) · [resolver change notes](https://github.com/PojavLauncherTeam/PojavLauncher/releases). |
| Java runtimes (Internal-8 / 17 / 21 / 25) | Bundled OpenJDK-compatible runtime archives | **Vendor, build provenance and redistribution license remain unverified; do not treat as cleared for redistribution.** Runtime version files identify: Java 8 `1.8.0_482`; Java 17 `17.0.21.1`; Java 21 `21.0.13.1`; Java 25 `25.0.6`. Each runtime directory contains a `SHA256SUMS` file (not a single root-level checksum file). The SJ runtime archives and version files have Git blob identities matching the corresponding files in ZalithLauncher2's current `main` assets tree; this confirms the immediate import source, not the original JDK vendor or the upstream build's license. Runtime README records an import timestamp but no immutable source commit. The current upstream snapshot is ZalithLauncher2 commit `8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f`; the JRE 25 `25.0.6` version update is recorded in upstream commit `45fbac80b158802a249428f0585b9b3a8cdc27c4`. The upstream release notes previously listed JRE 25 as `25.0.5.1`, while the current source tree now contains `25.0.6`; the JRE 25 x86 archive is absent (arm, arm64 and x86_64 archives are present). JRE 8/17/21 include arm, arm64, x86 and x86_64 archives. SHA-256 values are recorded in each runtime's checksum file, but the binary payloads have not been independently downloaded and re-hashed in this audit. No runtime-specific vendor license, build metadata, source revision, or redistribution permission has been established. Obtain the exact vendor/build identity and applicable license/NOTICE/source obligations for each runtime before release. The root Zalith GPL-3.0 license does **not** automatically establish the license of bundled JDK binaries. [Zalith runtime release notes](https://github.com/ZalithLauncher/ZalithLauncher2/releases) · [current upstream runtime tree](https://github.com/SJLauncherDev/ZalithLauncher2/tree/main/ZalithLauncher/src/main/assets/runtimes). |
| Other JAR, AAR, and native shared-library files | Dependencies and packaged payloads | **Not yet fully inventoried.** The current tree contains 38 JAR files and 45 shared objects; match each file's SHA-256 to its source, version, license, notices, and redistribution conditions. |


## Starling v0.9.1 Sunrise compatibility audit

The exact Starling release tag reviewed for the Sunrise integration is
`v0.9.1`, resolving to upstream commit
`8eb271b31629aa7941618596b70ca93fc576fcb5`. This is distinct from the
moving `sync-sunrise-1` branch; integration decisions must use the release
tag or another explicitly pinned commit, not an unpinned branch.

The v0.9.1 Android package uses the native library name
`libsunrise_android.so`: its Android manifest declares
`android.app.lib_name=sunrise_android`, and its
`StarlingActivity.java` calls
`System.loadLibrary("sunrise_android")`. SJ's current manifest,
`StarlingActivity.java`, and `DiagnosticsActivity.java` still refer to
`horizon_android`. Renaming a file alone is not a compatibility fix; the
Android entry point, JNI exports, runtime behavior, and library dependencies
must all match.

The v0.9.1 native source exports
`StarlingActivity.nativeDocumentResult(int,int,String)` in addition to
the shared `onStorage`, `onImeHeight`, `onSafeInsets`, and
`onPointerCaptureLost` callbacks, and exports callbacks for
`TextMirror` and `DiagnosticsActivity.makeReport`. SJ's current
`StarlingActivity.java` does not declare or call
`nativeDocumentResult`; its diagnostics class still loads
`horizon_android`. The current Java files therefore are not a drop-in
match for the v0.9.1 Sunrise JNI contract. Compare the exact pinned source
before adapting the activity, file-picker flow, and diagnostics.

Sunrise v0.9.1 initializes its own `SUNRISE_HOME` and
`SUNRISE_PRIVATE` directories in its Android startup path and uses
`STARLING_GAME_LIBRARY` for its selected native game build. SJ currently
sets legacy `IRONBRIDGE_HORIZON_*` and `HORIZON_*` variables. Sunrise
contains compatibility handling for older Horizon directory names, but
that does not establish that SJ's custom environment-variable contract is
supported. A deliberate adapter and storage/profile mapping are required.

Finally, the current SJ `app/src/main/jniLibs/<ABI>/` entries for
`libhorizon_android.so`, `libstarling_java.so`,
`libstarling_javac.so`, `libsj_horizon_installer.so`, and
`libc++_shared.so` are Git LFS pointer text files (roughly 129–134
bytes), not verified ELF payloads. This applies to the tracked ABI folders
and is not evidence that a working Sunrise library is packaged. Do not
rename or copy these pointers as native libraries. Obtain/build the actual
v0.9.1-compatible native payloads, verify ELF machine and exported symbols
for each ABI, and inspect the final APK before claiming integration.

This audit is source-level only. No Sunrise native binary was built or
loaded, no APK was inspected, and no device test was performed. The
PolyForm Shield 1.0.0 and Starling Additional Terms clearance remains a
separate release blocker; this technical audit does not grant permission
to copy, modify, build, or redistribute the v0.9.1 code or binaries.

## License files currently present

The source tree currently contains the following relevant notices and license
texts:

- `app/src/main/assets/licenses/ANGLE-LICENSE.txt`
- `app/src/main/assets/licenses/GL4ES-LICENSE.txt`
- `app/src/main/assets/licenses/KOPPER-ZINK-LICENSE.txt`
- `app/src/main/assets/licenses/KOPPER-ZINK-THIRD-PARTY-NOTICES.txt`
- `app/src/main/assets/licenses/KRYPTON-WRAPPER-LICENSE.txt`
- `app/src/main/assets/licenses/MESA-LICENSE.txt`
- `app/src/main/assets/licenses/MOBILEGLUES-LICENSE.txt`
- `app/src/main/assets/licenses/RANGLE-LICENSE.txt`
- `app/src/main/assets/licenses/LICENSE-mojoawt-GPL-3.0.txt`
- `app/src/main/assets/licenses/LICENSE-mojoawt-LGPL-3.0.txt`

The current license-text list does not yet include the GPL-2.0 text required for the
bundled Caciocavallo JARs, a selected JNA dual-license notice, or the AGPLv3-with-
AUTHLIB-INJECTOR-exception text for the bundled authlib-injector JAR. These are
open release blockers. The nide8auth license is still unknown, and the ResConfHack
source/license mapping remains incomplete.
- `forge_installer/UPSTREAM_NOTICE.md`
- `app/src/main/assets/Components/UPSTREAM-LICENSE-GPL-3.0.txt`

A license file's presence is not proof that it covers every binary in the APK.
The exact binary-to-source-to-license mapping remains a release blocker.

## Git LFS and binary hash interpretation

Some native-library paths in `app/src/main/jniLibs/` are stored as Git LFS
pointers. A SHA-256 hash of the small pointer text is **not** the hash of the
native library payload. The inventory helper now detects pointer files and
records the LFS object's declared SHA-256 and byte size, marking the row
`GIT_LFS_PAYLOAD_NOT_MATERIALIZED`. That status identifies the expected
payload digest but does not prove that the object is available, valid ELF,
or correctly licensed. Run the inventory with LFS objects materialized to
inspect the actual binary and embedded notices.

## Reproducible binary inventory

Run the repository inventory helper from the project root:

```bash
bash tools/audit-third-party-assets.sh
```

It writes `build/reports/third-party-asset-inventory.tsv` with file paths,
SHA-256 hashes, and possible embedded license/NOTICE filenames for bundled
archives. It does not determine which license governs a binary, validate
source correspondence, or grant redistribution permission. Every
`BINARY_SOURCE_AND_LICENSE_MAPPING_REQUIRED` and
`NOTICE_CANDIDATE_VERIFY_SCOPE` entry still requires manual review.

At the reviewed tree snapshot, the repository contains 38 JAR files, 45
shared objects, and 21 archive files. Counts can change as components are
updated; regenerate the report against the exact release commit.

## Required audit fields

Before publishing or redistributing a release, record for every bundled
third-party item:

1. Component name and exact version.
2. Upstream source URL and immutable revision or release identifier.
3. File names and SHA-256 checksums for packaged binaries.
4. Exact license identifier and a copy of the applicable license text.
5. Required copyright, attribution, and NOTICE files.
6. Whether modifications were made and where corresponding source is
   available, when required by the license.
7. Any redistribution restrictions, patent terms, or additional notices.

## Notices and source

Do not remove upstream copyright headers, license files, attribution,
or warranty disclaimers. Where a license requires corresponding source
or installation information, provide it in the manner required by that
license.

Unknown or unverified entries must remain marked as unverified until
checked against the actual files and upstream release. This document
does not grant permission to redistribute any third-party component.

## Reporting corrections

If you identify a missing, incorrect, or outdated license entry, open an
issue or contact the repository maintainers privately with the component
name and a link to its authoritative upstream license.


## Starling v0.9.1 / Sunrise license eligibility audit

The exact upstream Starling tag reviewed is `v0.9.1`
(commit `8eb271b31629aa7941618596b70ca93fc576fcb5`). Its
`LICENSE` combines PolyForm Shield 1.0.0 with Sunrise Additional Terms
1.0. The companion `LICENSING.md` is explanatory only; the license text
controls if they differ. The following is a source-level compliance
assessment, not legal advice.

### Scope and provenance

- The v0.9.1 license excludes code already present at Horizon/ari-fork
  commit `de8b4e2526df9d7f611515b78123a26a3914176f`; that earlier code
  retains its prior MIT or third-party license.
- Sunrise additions after that commit are under PolyForm Shield 1.0.0
  plus Sunrise Additional Terms 1.0, except later imported code listed
  in `LICENSES/IMPORTS`, which retains its own license.
- Therefore, do not label the whole Starling tree as MIT or assume every
  file is under the same license. File-level provenance is required.

### Free-fork permission: mandatory conditions

Sunrise Additional Terms section 3 creates a narrow permission to make a
competing fork or port only while **all** of these conditions remain true:

1. **Public source:** every part of the fork that is Sunrise software or
   based on it, including changes, must be offered under the same
   PolyForm Shield + Sunrise Additional Terms. Complete source for each
   released build must be public, free, and available without sign-up
   starting on that build's release day.
2. **Free distribution and operation:** the fork, builds, updates, and
   features must cost nothing. Downloads cannot be gated by ads, sign-ups,
   or payment. The fork and its offer/download page cannot advertise,
   sell, or unlock paid items: no ads, sponsor placements, shops, paid
   cosmetics, pay-to-win, tiers, or early access. The group must not take
   payment for the fork or anything in it, and must not sell or trade
   users' data.
3. **Donations only in the permitted form:** a plain link or button is
   allowed only if it never interrupts, gates anything, or gives donors
   in-product benefits.
4. **Whole-product rule:** the free/no-ad/no-payment rules also apply to
   everything the group ships the fork in or with, and to the group's
   client, launcher, or installer that installs, starts, or updates it.
   The terms define group attribution broadly, including fork branding,
   publishing account/organization, signing key, or controlled domain.
   A launcher wrapper does not avoid this condition.
5. **Own identity and attribution:** the fork must say it is based on
   Sunrise and link to `https://github.com/sunrise-org/sunrise`.
   It must not use Sunrise's logo or icon as its own, or Sunrise sign-in,
   update, telemetry, or signing services unless Sunrise's published
   policy permits that use. If the product name contains "Sunrise", it
   must also say "unofficial" beside the name on the download/store page
   and title/about screen.

The Additional Terms section 4 also requires recipients to receive the
Sunrise software under these same terms; packaging it inside a product
that has another project license does not relicense the Sunrise portion.
The upstream license includes a `Required Notice:` line and a
`Licensor Line of Business:` line; preserve both exactly with the
license when distributing covered code.

### SJ Launcher status against those conditions

| Requirement | Current assessment |
|---|---|
| Public complete source | **Not met at present:** SJLauncher repository is private. The user's public-readiness work does not itself change repository visibility. |
| No paid features, ads, sponsors, or gated downloads | **Not verified:** must be confirmed for SJ Launcher, its download page, installer, and every product shipped with the fork before any distribution. |
| No sale/trade of user data | **Not verified:** privacy audit remains incomplete; do not claim compliance until data flows and policies are checked. |
| Public source from each release day | **Not met for a release made while source remains private.** |
| Sunrise attribution/link and separate identity | **Not implemented/verified in SJ UI or release materials.** |
| No Sunrise logo/services | **Not verified.** |
| Required notice and same terms downstream | **Not yet bundled for a Sunrise integration.** |

Because the license explicitly identifies Sunrise's line of business as a
Minecraft-compatible game client, server, and launcher, SJ Launcher must
not assume that using Sunrise as a separate native launch path avoids the
competition restriction. The safe reading is that a competing launcher
must satisfy every Free Fork condition or obtain separate written
permission from the relevant rights holders. A public repository alone
would not be sufficient.

### Decision

**BLOCKED — do not copy, modify, build, bundle, or redistribute Sunrise
v0.9.1 additions or binaries in SJ Launcher yet.** The Free Fork route
could be evaluated again only after the repository and every released
build's complete source are public, the whole-product no-monetization and
privacy conditions are verified, attribution/identity requirements are
implemented, and all required license notices are preserved. The
alternative is written permission covering SJ Launcher and its intended
distribution model from the appropriate copyright holders/contributors.

This assessment does not establish that the current SJLauncher project
qualifies for the Free Fork exception, and it does not alter repository
visibility, project licensing, or any third-party code.

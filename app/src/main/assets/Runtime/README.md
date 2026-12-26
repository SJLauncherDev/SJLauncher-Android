# SJ Launcher Runtime Assets

These runtime payloads are bundled in the SJ Launcher source tree and packaged as APK assets. The installer copies the required JNA library and Java runtime archive from APK assets into app-private storage; normal installation and launch do not download Zalith assets from GitHub.

- Immediate upstream source snapshot: https://github.com/SJLauncherDev/ZalithLauncher2
- Pinned source commit: `8b4ce4466a736f1afb8d5d3b0d28434a0df23f1f`.
- The import workflow checks out that immutable commit.
- The manifest lists SHA-256 digests calculated locally after import. These detect changes relative to the committed manifest; they are **not** independently published upstream checksums.
- JNA versions: `5.13.0`–`5.19.1`, with `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` payloads.
- Java 8, 17, 21 and 25 archives are included where available; Java 25 x86 is absent from the imported source payload.

## Runtime and JNA licensing

See [RUNTIME-LICENSE-MAP.md](../licenses/RUNTIME-LICENSE-MAP.md) for the file-by-file inventory of all 28 JNA native libraries and 19 JRE archives.

- JNA's upstream license offers Apache-2.0 or LGPL-2.1-or-later from JNA 4.0 onward. SJ selects Apache-2.0 for the JNA component and bundles the upstream JNA license statement and Apache 2.0 text under `app/src/main/assets/licenses/`. Exact binary-to-release mapping remains to be verified.
- The Android OpenJDK runtime build project identified by the packaging metadata is FCL-Team/Android-OpenJDK-Build. The expected OpenJDK runtime license is GPL-2.0-only with the Classpath Exception. Both full license texts are bundled under `app/src/main/assets/licenses/`.
- The exact OpenJDK `SOURCE=` commit, vendor/build metadata, embedded `legal/` notices and corresponding-source package have not yet been verified inside each archive. **Do not treat any JRE archive as cleared for redistribution until those checks and GPL source obligations are completed.**

The import workflow refreshes the payload and regenerates the inventory and digests. Per-file digest enforcement at install time is a separate follow-up fix.

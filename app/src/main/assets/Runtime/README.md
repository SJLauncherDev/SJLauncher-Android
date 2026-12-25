# SJ Launcher Runtime Assets

These runtime payloads are bundled in the SJ Launcher source tree and packaged as APK assets. The installer copies the required JNA library and Java runtime archive from APK assets into app-private storage; normal installation and launch do not download Zalith assets from GitHub.

- Upstream source: https://github.com/SJLauncherDev/ZalithLauncher2
- The import workflow checks out a fixed upstream commit (recorded in the runtime manifest).
- The manifest lists SHA-256 digests calculated locally after import. These detect changes relative to the committed manifest; they are **not** independent upstream-published checksums.
- JNA versions: `5.13.0`–`5.19.1`, with `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` payloads.
- Java 8, 17, 21 and 25 archives are included where available; Java 25 x86 is absent from the imported source payload.

The import workflow refreshes the payload and regenerates the inventory and digests. Per-file digest enforcement at install time is a separate follow-up fix.

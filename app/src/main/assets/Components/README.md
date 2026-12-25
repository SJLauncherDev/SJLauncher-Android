# SJ Launcher Components

These component payloads are bundled in the SJ Launcher source tree and packaged as APK assets. The installer copies them from APK assets into app-private storage; it does not fetch Zalith assets at install time.

- Upstream source: https://github.com/SJLauncherDev/ZalithLauncher2
- The import workflow checks out a fixed upstream commit (recorded in `SOURCE-INFO.txt` and `COMPONENTS-MANIFEST.md`).
- The manifest lists SHA-256 digests calculated locally after import. These detect changes relative to the committed manifest; they are **not** independent upstream-published checksums.
- Included directories: `auth_libs/`, `caciocavallo/`, `caciocavallo17/`, `launcher/`, and `lwjgl3/`.

The import workflow refreshes the payload and regenerates the inventory and digests. The Zalith APK and launcher UI are not included.

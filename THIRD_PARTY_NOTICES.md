# Third-party notices

SJ Launcher's own source is licensed under GPL-3.0. Third-party components keep their own licenses.

The detailed register, including unresolved items, is [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md). It is not a completed redistribution audit.

Correction to that register: the current `app/build.gradle` extracts only an explicit allowlist of renderer libraries from the ZalithLauncher2 2.9.3 APK, not every non-SJ library.

Unverified components must not be treated as cleared for redistribution.

## Runtime and renderer license files

- Renderer file-level register: `app/src/main/assets/RendererLicenses/RENDERER-LIBRARY-LICENSE-MAP.md`.
- Runtime/JNA file-level register: `app/src/main/assets/licenses/RUNTIME-LICENSE-MAP.md`.
- JNA license choice and text: Apache-2.0 selected from the upstream Apache-2.0 OR LGPL-2.1-or-later dual license; see `JNA-LICENSE.txt` and `JNA-APACHE-2.0.txt`.
- Android OpenJDK expected license texts: `OPENJDK-GPL-2.0-ONLY.txt` and `CLASSPATH-EXCEPTION-2.0.txt`.
- These notices do not themselves establish exact binary/source provenance. Any entry marked unverified or not cleared remains a release blocker.

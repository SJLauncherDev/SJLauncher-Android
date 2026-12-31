# SJ Launcher

**SJ Launcher** is an independent Android launcher project for **Minecraft: Java Edition**. It is being developed to bring Java runtime management, Minecraft instance management, graphics backends and configurable controls together in an Android app.

> [!WARNING]
> **SJ Launcher is NOT complete. This project is still under active development and is NOT a stable or production-ready launcher.** Some features are unfinished, partially implemented, unavailable, or not yet tested. Builds may contain bugs, fail to install, or fail to launch Minecraft. Do not assume the feature list below describes what currently works. Use development builds for testing only.

## Project identity and design inspiration

SJ Launcher is an independently maintained open-source project. It is **not a fork of any single existing Minecraft Launcher project**. SJ Launcher has its own project identity, development roadmap and implementation.

Its interface and feature planning are informed by useful ideas from the Minecraft launcher community. These references are inspirations, not claims of ownership or official affiliation:

- **MJLauncher (MojoLauncher):** The primary reference for SJ Launcher's UI design direction and interface concepts.
- **Zalith Launcher:** Reference for launcher experience, interface ideas and selected technical components.
- **FCL (Fold Craft Launcher):** Reference for useful launcher features and interface concepts.
- **PojavLauncher:** Reference for Minecraft Java launching concepts and technical approaches.
- **Other Minecraft launchers:** Additional ideas that help inform usability and feature planning.

SJ Launcher aims to bring together useful ideas from different launchers while developing its own visual identity, interface and systems. Design inspiration does not mean copying or claiming ownership of another project's code, artwork or branding.

### Independent development and third-party material

SJ Launcher is developed and maintained as a separate project. At the same time, some third-party source code, libraries, runtime components and other materials may be incorporated where permitted. Such material is **not merely design inspiration**: it remains subject to its original license, copyright notices, attribution and redistribution conditions.

For example, Zalith Launcher 2 is an upstream source of imported material in this repository. See the licensing and attribution requirements below and [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for component-specific information.

## Development status

**Overall status: Incomplete — active development.**

SJ Launcher is not yet finished. The launcher UI, hybrid launch engine, runtime and native-library integration, renderer support, controls and compatibility work are still being developed and tested. Some parts may work while other parts are incomplete or not integrated.

There is currently no claim that all Minecraft versions, Java runtimes, mod loaders, renderers, account providers, devices or Android architectures are supported. A feature should be considered available only when it is implemented in the current source, included in the APK and verified through testing.

The following are ongoing development areas and project goals, not a list of guaranteed working features:

- Minecraft instances, versions and game-library management.
- Java runtime discovery, installation, selection and JVM launch.
- JNI, native-library and classpath setup.
- Forge, NeoForge, Fabric, Quilt and OptiFine integration, subject to Minecraft and loader version compatibility.
- Renderer selection and OpenGL/EGL graphics integration.
- Touch controls, GLFW input and gamepad support.
- Game-process monitoring, diagnostics, crash handling and log sharing.
- Account management and supported authentication methods.
- Modpack browsing and installation.

**Testing status:** A successful source-code change or Gradle compilation does not mean the launcher is complete. Each release candidate still needs APK inspection, installation tests and real Minecraft launch tests on supported devices.

## SJ Hybrid Core Engine

The planned **SJ Hybrid Core Engine** combines launcher and runtime capabilities in these areas:

| Area | Responsibility |
| --- | --- |
| Java Runtime | Runtime discovery, validation and selection |
| JVM / JNI | JVM startup and native integration |
| Classpath | Game and dependency classpath preparation |
| Native Libraries | ABI-aware native-library loading |
| Version Manager | Minecraft version metadata and libraries |
| Instance Manager | Separate game instances and configuration |
| Mod Loaders | Loader installation and launch configuration |
| Renderer | Graphics backend selection and initialization |
| Input | GLFW, touch controls and gamepad lifecycle |
| Diagnostics | Process monitoring, crash information and logs |

The engine is being developed incrementally. Do not assume that a listed subsystem is complete without a matching implementation and release test.

## Android ABI support

The source and native build configuration are intended to support all four Android ABIs:

| ABI | Architecture |
| --- | --- |
| `arm64-v8a` | 64-bit ARM |
| `armeabi-v7a` | 32-bit ARM |
| `x86` | 32-bit x86 |
| `x86_64` | 64-bit x86 |

Planned APK variants:

- **Universal APK** — intended to include native libraries for all four supported ABIs.
- **ARM64 APK** — intended to include only `arm64-v8a` native libraries.

The actual APK contents must be inspected after each build. ABI support in the source does not mean every Java runtime, renderer or Minecraft version is available on every device architecture.

## Graphics and controls

Graphics work includes OpenGL/EGL integration and evaluation or integration of backends such as GL4ES, MobileGlues, ANGLE and Mesa/Zink-related components. Availability and compatibility depend on the actual packaged libraries and device support.

Custom controls are being integrated with the SJ input path. The project goal is to retain the SJ GLFW input bridge; third-party control UI code must not be confused with or assumed to include a separate native input bridge.

## Build

The active development branch is `main`.

Clone the current repository:

```bash
git clone https://github.com/SJLauncherDev/SJLauncher-Android.git
cd SJLauncher-Android
git switch main
```

The project uses Gradle and the Android Gradle Plugin. GitHub Actions workflows under `.github/workflows/` are the intended CI build path. Use the Gradle and Android SDK versions configured by the project, and inspect the resulting APK before installing or publishing it.

Before calling a build verified, check at least:

- The build workflow completed successfully.
- APK signing is valid and uses the intended release key.
- The APK package and version information are correct.
- The APK contains the expected native libraries for its target ABI.
- The APK installs on a supported Android device.
- Runtime, renderer and Minecraft launch paths have been tested.

Exact workflow names and output asset names are defined by the current workflow configuration. A successful compile alone does not prove that Minecraft launches correctly.

## Downloads

Release builds, when published, will be available from:

**[SJ Launcher Android Releases](https://github.com/SJLauncherDev/SJLauncher-Android/releases)**

Development builds may be unstable. Back up game data before testing. Do not assume a development APK can safely update or replace another installation.

## Repository documentation

The following documents describe project rules and distribution requirements:

- [License (GPL-3.0)](LICENSE)
- [Third-party licenses and notices](THIRD_PARTY_LICENSES.md)
- [Copyright information](COPYRIGHT)
- [Trademark policy](TRADEMARKS.md)
- [Project rules](RULES.md)
- [Distribution policy](DISTRIBUTION.md)
- [Modification policy](MODIFICATION_POLICY.md)
- [Release policy](RELEASE_POLICY.md)
- [Privacy policy](PRIVACY_POLICY.md)
- [Security policy](SECURITY.md)
- [Native library FD and ELF SONAME audit](docs/NATIVE_LIBRARY_FD_ELF_SONAME_AUDIT.md)
- [Public repository readiness checklist](docs/PUBLIC_REPOSITORY_READINESS.md)

The privacy document is a preliminary policy framework and must be checked against the app's actual data flows, SDKs, network endpoints and retention practices before being treated as a complete description of the released app.

## Licensing and attribution

The SJ Launcher project source is licensed under **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE).

Third-party libraries, runtimes, assets, renderer binaries and imported project code keep their own applicable licenses. The root GPL license does not replace or override those licenses. Before redistributing a build:

- Preserve required copyright, license and attribution notices.
- Follow the applicable source-distribution and modification requirements.
- Verify the exact version and license of every bundled component.
- Clearly identify modified or unofficial components where required.
- Do not imply that upstream projects endorse SJ Launcher.

The third-party component inventory is maintained in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md). Renderer and JRE license maps are maintained under `app/src/main/assets/`. **Some tracked binary payloads still have unresolved source/license provenance and are not cleared for redistribution.** Making this repository public would also expose those tracked files; do not change visibility until the unresolved items are either verified and documented or the affected payloads are removed from public distribution.

Zalith Launcher 2 is an upstream source of imported material. Its published GPL-3.0 terms include additional conditions for modified distributions: use a reasonably distinct name/version, clearly identify the build as an “Unofficial Modified Version” on the startup screen or main interface, and retain upstream copyright notices. SJ Launcher must verify that its branding and in-app attribution satisfy these conditions before distributing modified Zalith-derived material. See the upstream [Zalith Launcher 2 license and additional terms](https://github.com/ZalithLauncher/ZalithLauncher2/blob/main/README.md).

## Security and bug reports

Never commit signing keystores, passwords, access tokens, API keys, private credentials or personal data. Store build secrets in GitHub Actions Secrets or another secure secret store. Never include secret values in bug reports or diagnostic logs.

For a useful bug report, include:

- Device model and Android version.
- SJ Launcher version or build identifier.
- Minecraft version and mod-loader version, if applicable.
- Selected Java runtime and renderer.
- Steps to reproduce and the relevant diagnostic log.

Remove usernames, account details, tokens and other private information from logs before sharing. For security-sensitive reports, follow [SECURITY.md](SECURITY.md) rather than posting exploitable details publicly.

## Contributing

Bug reports, testing feedback and code contributions are welcome. Please read [RULES.md](RULES.md), [MODIFICATION_POLICY.md](MODIFICATION_POLICY.md) and the applicable license requirements before contributing or redistributing modified builds.

## Disclaimer

SJ Launcher is an independent, unofficial project. It is not an official Minecraft, Mojang or Microsoft product and is not endorsed by them. Minecraft and related names are trademarks of their respective owners. Third-party project names, assets and logos belong to their respective owners.

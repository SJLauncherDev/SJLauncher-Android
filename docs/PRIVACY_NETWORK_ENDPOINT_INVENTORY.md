# SJ Launcher Network Endpoint Inventory

**Audit basis:** static source inspection of the `backup` branch at commit
`5e636a9032795f4a5c9081f95ae5db1a805c3fcb`. This is not packet capture or a
complete runtime traffic certification.

## Explicit endpoints found

| Service / purpose | Endpoint or host | Operation and privacy note |
|---|---|---|
| Microsoft identity | `https://login.microsoftonline.com/consumers` | OAuth/MSAL sign-in; SDK may use additional Microsoft endpoints. |
| Xbox Live | `https://user.auth.xboxlive.com/user/authenticate` | Xbox token exchange. |
| Xbox XSTS | `https://xsts.auth.xboxlive.com/xsts/authorize` | XSTS authorization token exchange. |
| Minecraft login | `https://api.minecraftservices.com/authentication/login_with_xbox` | Receives Xbox-derived credential data. |
| Minecraft profile | `https://api.minecraftservices.com/minecraft/profile` | Bearer-authorized profile lookup. |
| Minecraft entitlements | `https://api.minecraftservices.com/entitlements/mcstore` | Bearer-authorized entitlement lookup. |
| Ely.by | `https://authserver.ely.by/auth/authenticate` | Account authentication; login/password sent to HTTPS service. |
| Modrinth | `https://api.modrinth.com/v2/search` | Content search query and filters. |
| CurseForge | `https://api.curseforge.com/v1/mods/search` | Content search; API-key handling needs separate runtime config review. |
| mclo.gs | `https://api.mclo.gs/1/log` | POSTs full diagnostic log text; resulting links are public. |
| Minecraft assets | `https://resources.download.minecraft.net/` | Hash-addressed asset downloads. |
| Minecraft libraries | `https://libraries.minecraft.net/` | Maven library downloads. |
| Mojang metadata | `https://piston-meta.mojang.com/mc/game/version_manifest_v2.json` | Version metadata; response supplies further artifact URLs. |
| Forge | `https://maven.minecraftforge.net/` | Installer and artifact downloads. |
| NeoForge | `https://maven.neoforged.net/releases/` | Installer and artifact downloads. |
| OptiFine | `https://optifine.net/` | Installer page and dynamic download resolution. |
| Zalith renderer APK | `https://github.com/ZalithLauncher/ZalithLauncher2/releases/download/2.9.3/ZalithLauncher-2.9.3.apk` | Build-time pinned APK; not an app runtime request. |
| Microsoft Maven feed | `https://pkgs.dev.azure.com/MicrosoftDeviceSDK/DuoSDK-Public/_packaging/Duo-SDK-Feed/maven/v1` | Build dependency resolution only. |

## Dynamic and transitive destinations

- Minecraft version metadata supplies version JSON, client JAR, asset-index,
  libraries, and native artifact URLs; these are not one fixed host list.
- Runtime and component sources need a full manifest and redirect walk.
- MSAL and other SDKs can contact endpoints not explicitly constructed in
  launcher source.
- User-selected download URLs and imported content can introduce destinations.
  The generic download activity accepts HTTP and HTTPS at input validation;
  per-caller and redirect downgrade behavior needs further review.
- Android system and browser/broker traffic is outside this static list.

## Privacy and transport findings

1. mclo.gs receives the complete diagnostic log as JSON; the resulting link is
   publicly accessible and requires informed user consent.
2. Ely.by receives account credentials over its configured HTTPS endpoint.
3. Microsoft/Xbox/Minecraft endpoints exchange authentication credentials.
4. Some downloader paths check HTTPS after redirects; generic download input
   accepts HTTP, so every call path needs verification.
5. No runtime traffic capture has been performed. This inventory does not
   prove that no other destination is contacted.

## Diagnostic redaction coverage

The redactor covers common credential key/value assignments, Bearer values,
and sensitive URL query parameters. Unit tests were added for JSON-style token
assignments, Bearer headers, URL query parameters, passwords, API keys, and
null/empty input. Tests have not yet been run in CI or on a device.

## Remaining verification

- Trace every `McLogsApi.upload` call site and verify a warning plus explicit
  user action on every upload path.
- Resolve all runtime/component manifests and record hosts, redirects,
  checksums, and provenance.
- Inspect resolved dependency graph for SDK network behavior.
- Capture device traffic during sign-in, content search, downloads, launch,
  diagnostics, and sharing.
- Verify redirect downgrade rejection for all download clients.
- Run `./gradlew :app:testDebugUnitTest` and retain the CI report.

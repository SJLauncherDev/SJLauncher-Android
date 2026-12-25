# Privacy Policy — Review Required Before Release

## Status

This document is an initial privacy-policy framework, not a completed
description of the app's actual data flows. The maintainers must audit the
current application code, SDKs, authentication providers, crash reporting,
network requests, and release configuration before treating this policy
as final or publishing it to users.

Do not assume that SJ Launcher collects no data, or that data remains only
on the device, until that audit has been completed.

## Source-reviewed implementation details

The following details were confirmed from the launcher source during the
2026-12-23 review. They describe inspected code paths, not a complete
runtime/network capture of every feature or third-party library.

- Microsoft sign-in is initiated through MSAL using the Microsoft consumer
  authority at `https://login.microsoftonline.com/consumers`. The launcher
  requests the `XboxLive.signin` scope. MSAL manages its own authentication
  flow and token cache.
- The Microsoft sign-in flow exchanges credentials with
  `https://user.auth.xboxlive.com/user/authenticate` and
  `https://xsts.auth.xboxlive.com/xsts/authorize`, then calls Minecraft
  Services for entitlements and the Java profile. The inspected code sends
  the Minecraft access token in an HTTPS Bearer authorization header.
- Ely.by sign-in sends the entered username and password by HTTPS POST to
  `https://authserver.ely.by/auth/authenticate`. The inspected launcher code
  does not write the entered password to its account preferences. The
  resulting access token is stored using AES-GCM with an Android Keystore key.
- Microsoft and Ely.by account profile identifiers and display/login names
  are stored in app-private preferences. Minecraft access tokens are stored
  separately in app-private preferences as AES-GCM ciphertext protected by
  Android Keystore. The unused Ely.by client-token field is no longer saved.
- Diagnostic capture writes a local file in the app cache. The user must
  explicitly choose the Android share action to send it to another app.
  Diagnostic output applies token and Bearer-string redaction, but redaction
  is best-effort and cannot guarantee that every personal detail is removed.
- Android app backup is disabled and explicit legacy, cloud-backup, and
  device-transfer exclusion rules are configured for app-private data.

The launcher also makes network requests to download game versions, assets,
libraries, components, and Java runtimes. Their exact destinations can vary
with the selected Minecraft version, loader, and configured component.
The shipped dependency graph and runtime network traffic must be reviewed
before this policy is treated as complete.

## Information the app may process

Depending on enabled features and the services configured in a particular
build, the app may process information such as:

- Account identifiers and authentication tokens needed for sign-in.
- Minecraft profile, game version, instance, mod, and launcher settings.
- Device model, Android version, CPU ABI, and graphics capability information
  used for compatibility and troubleshooting.
- Diagnostic logs and crash details when a user chooses to share them or
  when a configured diagnostic service processes them.
- Network request data exchanged with authentication, game asset, library,
  runtime, or update services.

The exact categories, purposes, destinations, and retention periods must
be confirmed against the shipped build. This list is not a claim that every
build collects every category.

## Purpose and handling

Information should be processed only for the feature or service that needs
it. Authentication secrets must not be written to ordinary logs or included
in public bug reports. Diagnostic sharing should avoid passwords, tokens,
and unnecessary personal information.

The launcher manifest no longer declares the `RECORD_AUDIO` permission.
The reviewed launcher feature set has no documented microphone-capture
workflow. This avoids requesting microphone access for ordinary launcher
operation. If a future feature or optional voice-chat integration needs
microphone input, it must add a clearly explained, user-initiated permission
flow and be reviewed separately before release.

Diagnostic files are stored under the app's private cache diagnostics folder.
The launcher maintains a latest log and a previous-log fallback; Android may
clear cache files. Sending a diagnostic file requires the user to choose a
receiving app in the Android share sheet.

## Third-party services

Authentication providers, game services, download hosts, and other
integrated services may process information under their own privacy terms.
Before release, maintainers must identify the actual services used by the
build and link to their authoritative privacy policies.

## Storage, retention, and deletion

Before this policy is finalized, maintainers must document what information
is stored locally, what is transmitted off-device, how long it is retained,
and how users can remove locally stored account data or request deletion
from applicable third-party services.

## Children's privacy

The project must not knowingly design features to collect children's
personal information unnecessarily. Applicable age and privacy requirements
depend on the user's location and the services used.

## Changes and contact

This policy must be updated when app behavior, SDKs, authentication,
diagnostics, or data-sharing practices materially change. For questions,
contact the maintainers through the official SJ Launcher GitHub repository.

## Static source audit record — 2026-12-23

This section records the limits of the current source review. It is not a
runtime traffic capture, SDK certification, or final privacy assessment.

### Confirmed from inspected launcher code

- Microsoft and Ely.by authentication flows and local token handling are
  described above. Authentication providers receive the information needed
  to perform those sign-in and game-service operations.
- Account profile metadata is held in app-private preferences. Access tokens
  are stored separately as encrypted values protected by Android Keystore.
- Diagnostic files are created locally in app cache. Sharing requires a
  confirmation explaining that logs can contain personal details and that
  secret redaction is best-effort. The user then chooses a receiving app in
  Android's share sheet; the launcher does not select the recipient.
- The source tree also contains an mclo.gs HTTPS log-upload client. The
  inspected upload method posts log text to that service, whose resulting
  links are public. Its complete call-site and user-consent behavior still
  require repository-wide and runtime verification; do not describe this
  path as private or assume it is unreachable.
- Microsoft authentication error handling avoids displaying or logging raw
  MSAL exception messages and stack traces; only a stable error code and
  generic guidance are shown.
- Game assets, libraries, components, and Java runtimes are downloaded from
  external services. Destinations depend on the selected version, loader,
  runtime, and component configuration.

### Not yet verified; do not make a "no collection" claim

- A complete resolved dependency/SKD inventory, including transitive
  libraries and their network behavior.
- All runtime network destinations and request metadata, using an instrumented
  test build and representative sign-in, download, launch, and diagnostics
  flows.
- Whether any optional or transitive component performs analytics, telemetry,
  crash upload, or background update checks.
- Exact retention periods at Microsoft, Xbox/Minecraft services, Ely.by,
  download hosts, and any other third-party service.
- Whether sign-out and account removal erase every locally cached credential
  and profile field in all supported account states. Local account deletion
  calls the encrypted token-store delete method, but the MSAL token cache and
  generated Horizon session files need explicit lifecycle verification.
- The final diagnostic redaction behavior across native logs, Java exceptions,
  third-party downloader output, and user-provided file paths.

### Required evidence before publication

1. Export the resolved Gradle dependency graph and review every SDK and
   transitive dependency for data collection and network behavior.
2. Enumerate source-level network clients and endpoints, then compare them
   with observed requests from a clean test installation.
3. Test Microsoft, Ely.by, offline mode, downloads, game launch, crash/log
   creation, log sharing, sign-out, and local account removal.
4. Document each data category, purpose, recipient, storage location,
   retention period, and user deletion control.
5. Update this policy only when the implementation and observed behavior
   support the wording. Keep unknown items explicitly marked as unknown.

## Publication checklist for maintainers

Before calling this policy final, verify and document:

- All network endpoints and authentication flows.
- All analytics, advertising, crash-reporting, and telemetry SDKs, if any.
- Local storage locations and data categories.
- Data recipients, purposes, and retention periods.
- User controls for sign-out, local data removal, and diagnostic sharing.
- Applicable contact details and jurisdiction-specific disclosures.

# Security Policy

## Reporting a vulnerability

Please do not publish access tokens, passwords, signing keys, account data, or an exploitable vulnerability in a public issue.

Until a dedicated private vulnerability-reporting channel is enabled for this repository, contact the repository owner privately through the GitHub account [@SJLauncherDev](https://github.com/SJLauncherDev). Include the affected commit or release, a concise impact description, and safe reproduction details. Do not attach real credentials or private user data.

## Credential handling

- Never commit Android signing keystores, private keys, passwords, OAuth client secrets, access tokens, or production credentials.
- Store CI credentials only in GitHub Actions Secrets or an approved secret manager.
- Do not print secret values in workflow logs or pass them as command-line arguments where they may be exposed in process listings.
- If a credential may have entered a commit, log, artifact, or release, revoke or rotate it immediately. Deleting the file in a later commit does not remove it from Git history.
- Keep local signing files and environment-specific configuration outside version control.

## Local account data and diagnostics

- Android Auto Backup is disabled for launcher app data. Legacy backup,
  Android cloud backup, and device-transfer rules explicitly exclude the
  app-private data domains because Android Keystore keys are device-bound.
- Minecraft access tokens are encrypted with AES-GCM using a key held by
  Android Keystore. Do not move these values into ordinary account JSON.
- Diagnostic logs must redact bearer credentials and token-like values.
  Redaction is best-effort; review a log before sharing it and never include
  real credentials in a public issue.
- Do not display or log raw authentication-service response bodies. They
  can contain account-related or other sensitive data.

## Release integrity

- Build and test jobs run with read-only repository permissions and do not
  receive release-signing secrets. A separate release job receives signing
  secrets only after build artifacts are produced; it does not check out or
  execute project source code.

- Release APKs must be signed with the intended persistent release key.
- CI must fail closed if release signing credentials are unavailable; debug-signed APKs must not be published as releases.
- Verify APK signatures, package identity, native-library ABI contents, and checksums before distribution.
- Do not treat a successful workflow start as proof that an APK is installable or works on a device.

## Third-party components

Third-party runtimes, renderer libraries, and launcher components retain their upstream license terms. Their license texts, notices, source availability, and modification obligations must be reviewed before public redistribution. The SJ Launcher project source is licensed under GNU GPL v3.0; see [LICENSE](LICENSE). Third-party components retain their own upstream license terms. See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for the initial inventory and items that still require verification.

## Supported versions

This policy applies to the active development branch and published SJ Launcher releases. Development builds may contain unfinished code and should not be used as trusted production builds.

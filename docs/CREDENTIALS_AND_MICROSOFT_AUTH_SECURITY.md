# Credential and Microsoft Authentication Security

## Microsoft MSAL application type

SJ Launcher is an Android-installed application and therefore an OAuth **public client**. The value in `app/src/main/res/raw/msal_config.json` named `client_id` is the public Application (client) ID; it is not a password or client secret. The Android package must never contain a `client_secret`, client assertion, certificate private key, or service credential.

MSAL uses the registered redirect URI and the public-client authorization flow. Keep the redirect URI in the MSAL JSON configuration synchronized with the `BrowserTabActivity` intent filter in `AndroidManifest.xml`. The Gradle task `verifyMicrosoftPublicClientConfiguration` rejects secret-like credential fields and checks the redirect scheme before build.

Reference: [Microsoft public and confidential client applications](https://learn.microsoft.com/en-us/entra/identity-platform/msal-client-applications).

## Token and account data

- Microsoft sign-in is handled by MSAL. Do not manually persist MSAL access or refresh tokens.
- The Minecraft access token saved by `SecureTokenStore` is encrypted with AES/GCM using an Android Keystore key. The encrypted value is stored in app-private SharedPreferences.
- The app manifest sets `android:allowBackup="false"`; the legacy backup and Android 12+ cloud/device-transfer rules exclude private app data domains.
- Account names, UUIDs, XUIDs and MSAL account identifiers are account-related personal data. Do not write them, access tokens, refresh tokens, passwords, authorization headers, or provider response bodies to logs.
- Authentication error UI and logs should expose only stable error codes and generic messages, never raw provider exceptions or token-bearing response data.
- Removing an account must also remove its encrypted Minecraft token and MSAL account from the MSAL cache.

## Repository and CI credential handling

- Keep signing keystores, passwords, private keys, access tokens, service-account files and local secrets outside Git. Use GitHub Actions Secrets for CI-only signing values.
- Root `.gitignore` excludes common signing files, environment files, token/credential files, and service-account JSON files. Ignore rules do not remove files already committed.
- `.github/workflows/secrets-scan.yml` runs Gitleaks against the checked-out files and all fetched Git history/refs on main pushes, pull requests to main, and manual dispatch. Gitleaks redaction is enabled.
- If a real credential is ever exposed, revoke/rotate it at its issuer immediately. Deleting the text or rewriting Git history does not invalidate a credential.

## Verification boundary

The MSAL configuration currently contains a client ID and public-client redirect settings, not a client secret. Source review found the Minecraft token encryption path and backup exclusions. GitHub code search did not return matches for several common secret patterns, but that is not a substitute for a successful Gitleaks scan of all refs and historical commits. A scanner run is only considered passed after its GitHub Actions job completes successfully.

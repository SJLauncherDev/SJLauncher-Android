# Release Policy

## Release channels

The project may publish the following channels when maintainers have
prepared them:

- **Stable:** intended for general use after release checks.
- **Beta:** feature-complete or near-complete testing builds that may
  still contain defects.
- **Alpha / Development:** experimental builds that may be incomplete
  and are not recommended for important data or routine use.

A channel label must accurately reflect the actual maturity of the build.

## Required release checks

Before publishing an official release, maintainers should:

1. Identify the exact source commit and build workflow.
2. Confirm the Android application ID, version name, and version code.
3. Verify the APK signature and ensure the intended release key was used.
4. Confirm the expected native libraries and ABI folders are packaged.
5. Check package installation and launch on representative supported devices.
6. Test Java runtime discovery and renderer initialization where applicable.
7. Review crash logs for exposed credentials or personal information.
8. Review third-party license notices and source obligations.
9. Publish SHA-256 checksums and release notes.
10. Record known issues and supported configurations.

If a required signing credential is unavailable, do not publish a debug-signed
APK as an official release.

## Release notes

Each release should state the version, source revision, build variants,
important changes, known issues, and any compatibility or migration notes.
Do not describe untested features as working.

## Withdrawals and corrections

If a release has a serious security, integrity, licensing, or installation
problem, maintainers should publish a correction or withdraw the affected
download where practical. Explain the reason without exposing sensitive
information.

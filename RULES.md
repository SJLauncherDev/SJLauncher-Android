# SJ Launcher Project Rules

These rules govern contributions and project activity in the SJ Launcher
repository. They supplement, and do not replace, the applicable software
licenses and GitHub terms.

## 1. Project integrity

- Do not claim that an unofficial fork or modified build is an official
  SJ Launcher release.
- Keep project documentation accurate and identify unfinished features.
- Do not remove required copyright, license, attribution, or warranty notices.
- Do not commit passwords, access tokens, signing keys, keystores, or private
  account data.

## 2. Development

- Use the designated development branch and follow repository maintainer
  instructions for branch and review workflow.
- Keep changes focused; avoid unrelated rewrites.
- Explain behavior changes and include test evidence where practical.
- Do not report a build or device test as successful unless it was actually run.
- Preserve compatibility across the ABIs and Android versions that the
  project declares as supported.

## 3. Dependencies and assets

- Review the license and redistribution terms before adding or packaging
  third-party code, binaries, runtimes, fonts, images, or other assets.
- Record the exact version, upstream source, license, notices, and checksum
  where applicable in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
- Do not silently replace dependencies with unverified downloads.

## 4. Security and user data

- Never publish credentials or private user information in issues, logs,
  commits, screenshots, or test artifacts.
- Report vulnerabilities using [SECURITY.md](SECURITY.md).
- Avoid collecting or logging data that is not needed for the feature.

## 5. Releases

- Follow [RELEASE_POLICY.md](RELEASE_POLICY.md) and [DISTRIBUTION.md](DISTRIBUTION.md).
- Verify signatures, package identity, ABI contents, checksums, and installation
  before describing an APK as a tested release.

## 6. Enforcement

Project maintainers may request changes, close contributions, or restrict
repository access when these rules are repeatedly or seriously violated.
Any enforcement must respect applicable law and the licenses governing
the affected material.

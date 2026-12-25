# Gradle Dependency Locking and Verification

## Current controls

The root `build.gradle` enables dependency locking for every project and every configuration through `lockAllConfigurations()`.

Gradle lock state is stored in project-level `gradle.lockfile` files. The repository does not yet contain generated lockfiles or `gradle/verification-metadata.xml`; these files must be generated from a trusted dependency resolution before the controls can be considered active and complete.

## Generate candidate files

1. Open GitHub Actions and run **Generate Gradle Dependency Locks and Verification Metadata** on the `backup` branch.
2. Download the workflow artifact named `sjlauncher-gradle-locks-verification-<run number>`.
3. Review every lockfile and the SHA-256 entries in `gradle/verification-metadata.xml`. Confirm that the resolved coordinates and repositories are expected.
4. Commit the reviewed `gradle.lockfile` files and `gradle/verification-metadata.xml` to `backup`.

The workflow does not commit generated trust data automatically. This prevents an unreviewed first resolution from silently becoming the repository's trusted baseline.

## After verification metadata is committed

Gradle automatically applies dependency verification when `gradle/verification-metadata.xml` is present. The generated SHA-256 checksums then verify downloaded artifacts. Keep verification strict; do not add broad trusted-artifact patterns or disable verification to work around mismatches.

## Updating dependencies

When intentionally updating a dependency:

1. Make the version change in a reviewed source commit.
2. Run the generation workflow on `backup`.
3. Review the dependency graph changes and new checksums against trusted upstream release information.
4. Commit the updated lockfiles and verification metadata with the dependency change.
5. Run the normal CI build and tests.

## Scope and limitation

This change enables locking and adds a safe bootstrap path. It does **not** claim that dependency lockfiles or verification checksums are already generated, committed, or enforced. Those steps require a successful dependency-resolution workflow run and review of its artifact. Maven artifacts and plugin artifacts must be represented in the generated verification metadata before claiming full coverage.

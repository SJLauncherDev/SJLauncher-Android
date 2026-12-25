# Building SJ Launcher

These versions come from `app/build.gradle` and `.github/workflows/rust-android-ffi.yml`. These instructions have not been verified by a local build.

## Requirements

- JDK 17
- Android SDK platform 35 and build-tools 35.0.0
- Android NDK 29.0.14206865
- CMake 3.22.1
- Rust 1.100.1 with the Android targets you need (for the optional Rust library)
- Git and Git LFS

## Get the source

```bash
git clone --recurse-submodules --branch backup https://github.com/SJLauncherDev/SJLauncher.git
cd SJLauncher
git lfs pull
```

## Build a debug APK

```bash
./gradlew :app:assembleDebug
```

For ARM64 only:

```bash
./gradlew :app:assembleDebug -Psj.targetAbi=arm64-v8a
```

The build downloads the official ZalithLauncher2 2.9.3 APK, checks its SHA-256 and extracts an allowlist of renderer libraries.

The Rust library is copied into the APK only if it has already been built with `cargo build --release --target <triple>`.

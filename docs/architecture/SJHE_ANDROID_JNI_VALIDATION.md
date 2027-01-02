# SJHE Android JNI Validation

## Purpose

The Android instrumentation test at
`app/src/androidTest/java/com/eka/sjlauncher/engine/sjhe/host/SJHEHostInstrumentedTest.java`
validates the Android-side JNI boundary for `SJHEHost`.

It checks that:

1. `libsjhe_core.so` loads before `libsjhe_host.so`.
2. JNI_OnLoad can find `com/eka/sjlauncher/engine/sjhe/host/SJHEHost`
   and register all five native methods.
3. The host and core report ABI version 1.
4. Host initialization and shutdown return success and expose the expected states.

The test does not launch the Minecraft runtime, create a renderer context,
start the launcher UI, or change production startup behavior.

## Run on an Android device or emulator

Connect an Android device (API 26+) or start an emulator, then run:

```bash
./gradlew :app:connectedDebugAndroidTest
```

To inspect the instrumentation report, see:

```
app/build/reports/androidTests/connected/
```

The normal SJHE native CI currently builds and audits the four Android ABIs
and runs host-native contract tests. It does not provision an Android emulator,
so this instrumentation test is a separate device/emulator validation step.
Do not treat successful cross-compilation or ELF auditing as proof that JNI
registration has passed on Android.

## Expected result

The test should pass only when the packaged core and host libraries for the
device ABI load successfully, JNI registration succeeds, and the host lifecycle
returns the expected ABI and state values.

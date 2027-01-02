# SJHE Android Platform Probe Instrumentation Tests

## Test class

`app/src/androidTest/java/com/eka/sjlauncher/engine/sjhe/SJHEPlatformProbeInstrumentedTest.java`

The AndroidJUnit4 suite checks:

1. The probe returns a snapshot with the running Android API level.
2. Display dimensions and refresh rate are valid and finite.
3. OpenGL ES availability agrees with the reported major version.
4. Vulkan availability and version metadata are internally consistent.
5. `toConfig()` forwards measured values without inventing native-window
   attachment, renderer compatibility, or a selected backend.
6. A null Context is rejected explicitly.
7. Repeated probing does not start the SJHE coordinator.

## Run on an Android device or emulator

From the repository root:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.eka.sjlauncher.engine.sjhe.SJHEPlatformProbeInstrumentedTest
```

For a single ABI device/build:

```bash
./gradlew :app:connectedDebugAndroidTest -Psj.targetAbi=arm64-v8a \
  -Pandroid.testInstrumentationRunnerArguments.class=com.eka.sjlauncher.engine.sjhe.SJHEPlatformProbeInstrumentedTest
```

## Interpretation

These tests validate Android API integration and snapshot consistency. They do
not prove Vulkan device/queue creation, GLES context creation, native-window
surface creation, frame rendering, or Minecraft compatibility. A successful
probe is not a renderer certification.

The suite has been added to source control; it must still be run on an actual
device/emulator before device validation can be claimed.

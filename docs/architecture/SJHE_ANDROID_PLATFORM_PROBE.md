# SJHE Android Platform Capability Probe

## Purpose

Module 12 adds an explicit Java-side capability probe for Android startup
preparation. It supplies a measured snapshot to
`SJHERuntimeCoordinator.Config`; it does not start SJHE or Minecraft.

## Probed values

- Android API level from `Build.VERSION.SDK_INT`.
- OpenGL ES version from Android's `ActivityManager` device configuration.
- EGL display initialization availability using a short-lived EGL probe.
- Vulkan hardware version and level feature declarations from
  `PackageManager.getSystemAvailableFeatures()`.
- Display pixel dimensions and refresh rate when a default display is exposed.

## Important boundaries

- The EGL probe initializes and terminates only the default EGL display. It
  does not create an EGL context, window surface, swapchain, or render a frame.
- Vulkan feature declarations are platform capability metadata, not proof that
  a Vulkan device/queue can be created or that a renderer works.
- Android's reported GLES version is platform metadata, not a successful
  context-creation test.
- Native-window availability is never inferred. The caller must pass
  `nativeWindowAttached` from the real surface owner.
- Compatibility-backend availability remains an explicit caller policy input.
- The probe is opt-in and does not run during application startup.

## Usage

```java
SJHEPlatformProbe.Capabilities capabilities =
        SJHEPlatformProbe.probe(context);

SJHERuntimeCoordinator.Config config = capabilities.toConfig(
        "26.4.1",
        0,       // AUTO renderer
        false,   // compatibility backend availability must be decided separately
        false,   // no real native window attached yet
        false,
        0
);

// Only call start when the owning launch flow is ready and all inputs are valid.
int status = SJHERuntimeCoordinator.start(config);
```

## Validation status

The source is added as an Android Java integration layer. The native four-ABI
CI does not compile Java or validate Android graphics probing. An Android Gradle
build and device/emulator instrumentation test remain required before treating
the probe as device-verified.

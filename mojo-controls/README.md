# SJLauncher Mojo Controls Port

This root-level folder is the isolated Mojo Controls port workspace.

## Upstream source

- Upstream: https://github.com/MojoLauncher/MojoLauncher
- Reference fork used: https://github.com/SJLauncherDev/MojoLauncher-Reference
- Source ref: `v3_openjdk`
- License: GNU LGPL-3.0; see [licenses/LGPL-3.0.txt](licenses/LGPL-3.0.txt).

## Imported source snapshot

The first import batch contains the Mojo controls core and supporting code under:

- `src/main/java/git/artdeell/mojo/input/` — layout models, controls, editor handles, keyboard, mouse gestures and gamepad mapping
- `src/main/java/git/artdeell/mojo/game/` — touch and in-game / GUI event processors
- `src/main/java/git/artdeell/mojo/CustomControlsActivity.java` and `ImportControlActivity.java`
- `src/main/res/` — selected control editor, button, gamepad and remapper resources
- `licenses/` — upstream LGPL-3.0 license text

The imported Java files retain their upstream package names in this isolated workspace so the original class relationships remain traceable while adapters are developed.

## Integration status

**Imported source is not yet a completed SJ integration and is not enabled in the Android build.**

Known Mojo-only dependencies that still require SJ-native replacements or deliberate resource migration include:

- `git.artdeell.mojo.game.GameView` / `GameActivity`
- `git.artdeell.mojo.game.platform.Platform` and its backend
- `git.artdeell.mojo.Tools`
- `git.artdeell.mojo.prefs.LauncherPreferences`
- Mojo `R` resources, base activities, cropper and lifecycle helpers
- Mojo native bridge library loading in the upstream `CallbackBridge`

Do not load Mojo's native callback bridge in SJ Launcher. SJ already owns its GLFW surface and input bridge; virtual controls must be adapted to that path and each input event must be delivered exactly once.

## Required completion gates

1. Finish the source/resource dependency audit and bring in every control-specific drawable, layout, value, menu and preference resource that is actually referenced.
2. Implement SJ-native adapters for the game surface, GLFW platform, preferences and file/storage helpers.
3. Migrate activity/editor entry points into SJ's navigation and overlay model.
4. Add this source/resource directory to Gradle only after package/resource collisions and dependencies are resolved.
5. Remove the old controls only after the Mojo port compiles and is functionally verified.
6. Run the ARM64 GitHub Actions build and test button, joystick, multitouch, editor save/load, keyboard, mouse and gamepad on device.

All port work is intended for the `backup` branch. Keep `main` untouched until review and validation are complete.

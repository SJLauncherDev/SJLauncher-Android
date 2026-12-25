# Mojo Controls Port

This directory is the isolated destination for the Mojo Launcher controls port.

## Porting rules

- Port the Mojo controls implementation here in small, reviewable groups.
- Keep the existing SJ-native controls outside this directory until the Mojo port is integrated and verified.
- Replace Mojo-only launcher services with SJ-native adapters; do not copy Mojo GameActivity or launcher infrastructure wholesale.
- Route virtual input through the SJ GLFW bridge exactly once. Avoid duplicate touch-to-mouse dispatch.
- Preserve upstream Mojo Launcher LGPL-3.0 notices and applicable attribution/license files.
- Do not remove the Gradle exclusion for the legacy `Controls/source/**` tree until required dependencies, resources, and adapters have been resolved and the port compiles.

## Planned modules

- `input/` — control models, buttons, joysticks, layout and touch processing
- `game/` — SJ game-surface and GLFW integration adapters
- `keyboard/` — virtual keyboard and text input
- `mouse/` — touchpad, pointer and mouse gestures
- `gamepad/` — gamepad mapping and emulation
- `editor/` — control layout editor and handles
- `prefs/` — controls-specific settings

This README creates the destination directory only. It does not claim that the Mojo implementation has been ported or built.

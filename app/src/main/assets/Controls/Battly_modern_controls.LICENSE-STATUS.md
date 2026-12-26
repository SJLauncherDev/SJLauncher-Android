# Battly Mobile Modern Controls — License and Source Status

- Asset: `app/src/main/assets/Controls/Battly_modern_controls.json`
- Upstream project: https://github.com/BattlyLauncher/BattlyMobile2
- Upstream source file: `app_pojavlauncher/src/main/assets/default_new.json`
- Upstream branch: `v3_openjdk`
- Upstream revision: `4061eb664fa9d96974711596a0adad5272bbc000`
- Upstream Git blob: `bcc0d5fa308ce9edec8b43d511ba434b5d774ada`
- Upstream project license: **GNU Lesser General Public License v3.0 (LGPL-3.0)**, confirmed by the repository's LICENSE file and GitHub license metadata.
- License text: the exact LGPL-3.0 text is already included in this repository at `app/src/main/assets/licenses/LICENSE-mojoawt-LGPL-3.0.txt` (same Git blob as the upstream Battly LICENSE); no duplicate license text was added.
- Asset integrity: copied without modification; JSON parse check passed. Format version: 8; control entries: 14; joystick entries: 1.
- Scope: **Modern profile only**. Battly's Classic `default.json` was not copied.
- Compatibility: this is Battly's modern profile using the Pojav/Amethyst-derived `ControlData` JSON schema. The profile asset is present, but SJ's independent Controls loader/parser has not yet been verified against this schema. Do not claim the profile is selectable or functional until adapter integration and runtime testing are complete.
- Redistribution note: preserve LGPL-3.0 notices and the upstream source reference. This status records source/license identification; it is not a substitute for checking all applicable upstream notices and source obligations for a release.

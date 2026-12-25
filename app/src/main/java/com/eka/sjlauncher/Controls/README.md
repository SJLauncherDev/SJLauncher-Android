# SJ Launcher Controls

This directory contains the active SJ controls editor and preserved source
reference snapshots.

## Android resources

All usable SJ Controls XML resources are placed under
`app/src/main/res/`.

- `layout/activity_custom_controls.xml` is the active SJ runtime/editor
  layout. It retains the IDs consumed by `CustomControlsActivity` and
  `SJCustomControlsOverlay`; the old Mojo DrawerLayout XML was not copied
  over it because it references Mojo-only custom views.
- Other adapted control dialogs and controller row layouts are in
  `app/src/main/res/layout/`.
- Control drawables are in `app/src/main/res/drawable/`.
- The adapted preference screen is
  `app/src/main/res/xml/sj_controls_preferences.xml`.

The old Mojo XML snapshots have been migrated or removed from this reference
folder. Preference settings are resource definitions only; they are not
claimed to be wired to a PreferenceFragment in the current UI.

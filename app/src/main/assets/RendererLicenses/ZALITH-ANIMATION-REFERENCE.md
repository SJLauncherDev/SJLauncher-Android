# Zalith Launcher 2 animation reference

SJ Launcher includes an independently implemented Android View motion helper in
`ZalithAnimationPort.java`. Its staggered bottom-to-top entrance and short
press feedback are inspired by the screen-transition style visible in the
Zalith Launcher 2 splash/navigation UI.

Reference project: https://github.com/SJLauncherDev/ZalithLauncher2

Reference file:
`ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/splash/SplashScreen.kt`

Upstream project notice:
- Project: Zalith Launcher 2
- Copyright: Copyright (C) 2025-2026 MovTery and contributors
- Upstream license: GNU General Public License v3.0 (GPL-3.0-or-later)
- License text: https://www.gnu.org/licenses/gpl-3.0.txt

No Zalith source code, artwork, animation assets, or binary files are copied by
this implementation. The SJ helper is an independent implementation of a
general motion treatment; this notice records the upstream design reference
and does not claim that the upstream project endorses SJ Launcher.

The SJ animation helper only animates launcher UI Views. It does not modify or
interact with the Minecraft game Surface, EGL, renderer loading, JNI, or GLFW.

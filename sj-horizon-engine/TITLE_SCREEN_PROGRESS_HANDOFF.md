# SJ Horizon Title Screen Ready and Launch Progress Contract

## Goal

Keep the SJ launch progress UI visible until the native Horizon game has actually rendered its Minecraft title screen. Then hand off directly to the game window. Never treat Activity start, JNI library load, NativeActivity startup, or the first rendered frame as title-screen readiness.

## Verified Starling v0.9.0 source points

- `crates/horizon-client/src/game.rs` first-frame path logs `Horizon: first frame after ...` and calls `platform_first_frame()` at the first rendered frame (around lines 10654-10664). This is explicitly earlier than a guaranteed title screen.
- The same rendered-frame path tracks `self.title.is_some()` and calls `self.perf.title_shown()` (around lines 10663-10665).
- Title rendering is performed in the `self.title.is_some()` branch around lines 5030-5056, where `draw_title_screen_with_pre_hook` is called and the title UI is drawn.
- Android JNI entry points are centralized in `crates/horizon-client/src/android_lib.rs`; current v0.9.0 exposes first-frame and platform callbacks, but no dedicated title-screen-ready callback.
- SJ's Java `StarlingActivity.firstFrame()` only reveals the native window. It is not a title-ready signal.
- SJ `LaunchActivity` currently dismisses its progress dialog when the Java launch call returns, and its success message explicitly says rendering is not confirmed. This is too early for the requested UX.

## Required native event

Add a one-shot native-to-Java callback named:

```java
public void onHorizonTitleScreenReady()
```

The event must be emitted on the first successfully rendered frame for which the game is in the title-screen state, not merely when `self.title` becomes non-null during setup. The preferred source location is the rendered-frame accounting path near the existing `self.title.is_some()` check, after confirming that the frame was actually rendered. Guard it with a per-run one-shot flag to prevent duplicate callbacks.

The Rust Android bridge should attach to the existing NativeActivity Java object and invoke the instance method on the UI thread (or have Java marshal it to the UI thread). Keep the callback optional/failure-safe so a missing launcher callback cannot crash the game. Do not call it from `platform_first_frame()`.

## Launch progress states

Use explicit states, not a percentage that pretends to measure unknown native work:

1. `PREPARING` — instance/session/environment validation.
2. `NATIVE_STARTING` — NativeActivity and native library startup.
3. `LOADING_GAME` — game resources and client initialization.
4. `FIRST_FRAME` — native window has a rendered frame; keep progress visible.
5. `WAITING_FOR_TITLE` — wait for the native title-ready event; keep progress visible.
6. `TITLE_READY` — dismiss progress and reveal the game.
7. `FAILED` — show diagnostics and allow returning to the launcher.

Display an indeterminate progress indicator during native phases. Optional percentage can only be shown for stages that report real measured progress. Do not fabricate a percentage or use a timer to infer readiness.

## Android activity handoff

The current launch path starts `HorizonGameActivity` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`, which clears the launcher task. A dialog owned by `LaunchActivity` cannot be a reliable cross-activity progress surface.

Implement a dedicated launch coordinator/overlay owned by the Horizon host task, or move the progress UI into `HorizonGameActivity` itself. It should:
- show the progress surface before native startup;
- receive the one-shot title-ready callback;
- dismiss only after title-ready;
- show a bounded startup failure/timeout state with a diagnostics action;
- handle Activity recreation and process death without reporting false success.

Do not keep a dialog attached to a finishing `LaunchActivity`, and do not use a background timer as a substitute for a native event.

## Failure handling

- If native startup throws before the host is ready, show the captured launch error.
- If no title-ready callback arrives within a configurable diagnostic threshold, show "Still loading / diagnostics available"; do not claim title screen is ready and do not automatically kill the game.
- If the game exits before title-ready, return to the launcher with the captured diagnostic reason.
- A callback must be scoped to the current launch session to avoid stale events from a previous launch.

## Scope

This is an implementation contract based on inspected v0.9.0 source. It does not itself implement the Rust callback or Activity UI because the Starling native source is not currently part of the SJ repository's editable source tree. The current vendored Java host alone cannot truthfully detect the title screen. No source code or binary is modified by this document.

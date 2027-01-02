# SJHorizonBridge JNI Contract Audit

Audit basis:
- SJLauncher `backup` HEAD: `e062b4da4e1a77387371813ba69a74ac78a03102`
- Starling upstream tag: `v0.9.0` (commit `ff303502a4f7982551a0e0d3622d9268efe9e829`)
- Compared files:
  - upstream `crates/horizon-client/src/android_lib.rs`
  - upstream `packaging/android/java/io/github/juanluci/starling/StarlingActivity.java`
  - SJ `app/src/main/java/io/github/juanluci/starling/StarlingActivity.java`
  - SJ `app/src/main/java/com/eka/sjlauncher/HorizonGameActivity.java`
  - SJ `app/src/main/java/com/eka/sjlauncher/HorizonLaunchManager.java`
  - SJ `app/src/main/AndroidManifest.xml`

## 1. NativeActivity entry contract

| Contract | Starling v0.9.0 | SJ backup | Finding |
|---|---|---|---|
| Native library | `horizon_android` | `horizon_android` | Name matches |
| NativeActivity function | `starling_on_create` exported by Rust | Manifest value `starling_on_create` | Name matches |
| Activity superclass | `android.app.NativeActivity` | SJ StarlingActivity extends NativeActivity; HorizonGameActivity extends SJ StarlingActivity | Compatible inheritance |
| Rust Android entry | `android_main(AndroidApp)` | Bundled native payload not inspected as ELF | Not binary-verified |

Both the legacy `dev.horizon.android.HorizonActivity` and `.HorizonGameActivity` are declared with the same library/function metadata. The current SJ launch manager starts `.HorizonGameActivity`; the legacy activity remains separately declared and should not be treated as the active route.

## 2. JNI symbol contract

Starling v0.9.0 `android_lib.rs` exports these Java native method symbols:

- `Java_io_github_juanluci_starling_StarlingActivity_onStorage`
- `Java_io_github_juanluci_starling_StarlingActivity_nativeDocumentResult`
- `Java_io_github_juanluci_starling_StarlingActivity_onImeHeight`
- `Java_io_github_juanluci_starling_StarlingActivity_onSafeInsets`
- `Java_io_github_juanluci_starling_StarlingActivity_onPointerCaptureLost`
- `Java_io_github_juanluci_starling_TextMirror_onMirrorEdit`
- `Java_io_github_juanluci_starling_TextMirror_onMirrorAction`
- `Java_io_github_juanluci_starling_TextMirror_onMirrorKey`
- `Java_io_github_juanluci_starling_DiagnosticsActivity_makeReport`

The SJ StarlingActivity source declares `onStorage`, `onImeHeight`, `onSafeInsets`, and `onPointerCaptureLost`. The fetched SJ class does not declare `nativeDocumentResult`, while the upstream Rust export remains part of the v0.9.0 contract. This is a **verified Java-side declaration omission** in the compared file; whether it breaks a currently reachable feature depends on whether SJ's copied file-picker path invokes that callback. Do not remove the Rust export. Restore the matching declaration/callback only after tracing the SJ picker call path.

The upstream Java source also declares `nativeDocumentResult(int, int, String)`; this is the exact JNI signature expected by the Rust export. The other four listed activity callbacks have matching method names and parameter shapes in SJ.

## 3. Startup and environment contract

SJ adds `configureSJEnvironment()` before `loadGame()` and `super.onCreate()`. It forwards intent extras into:
- `IRONBRIDGE_HORIZON_HOME`
- `IRONBRIDGE_HORIZON_GAME_DIR`
- `IRONBRIDGE_HORIZON_SESSION`
- `HORIZON_SESSION_FILE`
- `IRONBRIDGE_HORIZON_RENDERER`
- `HORIZON_PLAYER_NAME`

SJ HorizonLaunchManager supplies engine-home, game-directory and session-file extras. This is an SJ-specific extension, not a method or environment contract present in upstream Starling's shown Android entry file.

Upstream `android_lib.rs` reads `HORIZON_PRIVATE` for native-mod discovery. The SJ wrapper does not set `HORIZON_PRIVATE` in the inspected method. Do not assume `IRONBRIDGE_HORIZON_HOME` is an alias: verify the SJ native integration layer and the actual runtime environment before changing either side.

## 4. First-frame versus title-ready

The upstream Java host's `drawn`/first-frame gate is a window-visibility safeguard. It is not proof that Minecraft's title screen is ready. The SJ progress UI must not treat this callback or the return from `startActivity()` as title-ready. A dedicated native title-screen-ready event is still required for that UX.

## 5. Safe next changes

1. Trace the SJ file-picker Java path and decide whether `nativeDocumentResult(int, int, String)` must be restored.
2. Trace native reads of every `IRONBRIDGE_*`, `HORIZON_SESSION_FILE`, `HORIZON_PRIVATE`, and `HORIZON_PLAYER_NAME` key.
3. Inspect the actual four-ABI payloads as ELF files and verify exported JNI symbols; Git LFS pointer text is not a usable native library.
4. Add a title-screen-ready callback only when the native Horizon source has a real, reliable signal.
5. Keep Java Edition JVM launch separate and leave renderer/GLFW ownership with the SJ bridge.

## Scope and limitations

This is a source-contract audit, not a build or runtime test. It does not certify the native binaries, ELF exports, all four ABIs, runtime behavior, or the title-screen-ready lifecycle. No JNI source, native binary, manifest, or Java file was modified by this audit.

## Migration follow-up (2027-01-02)

The migration branch now contains these source-level corrections:

- Added `PICK_DOCUMENT = 4101`, the instance native method
  `nativeDocumentResult(int, int, String)`, the document-result dispatch in
  `onActivityResult`, and `pickDocument()` to the SJ `StarlingActivity`.
  These match the pinned Starling Android Java and Rust JNI contract.
- Updated `LauncherActivity.play()` to launch
  `SJHorizonNativeActivity`; this was a stale reference to the removed
  `HorizonGameActivity` and would otherwise prevent compilation.
- The active native entry remains `libhorizon_android.so` /
  `starling_on_create`, and the JNI symbols still resolve against the
  `io.github.juanluci.starling.StarlingActivity` class. The new SJHE activity
  inherits that class intentionally.

Still unverified:
- No Android Gradle build or device launch has been completed for this migration.
- Native ELF exports and all four ABI payloads remain to be inspected.
- `HORIZON_PRIVATE` is required by `android_lib.rs` for native-mod discovery;
  its runtime value must be traced and explicitly set before claiming native-mod
  support. The Java `NativeMods` manager stores builds below
  `Context.getFilesDir()/native`, while the Rust private root also owns
  prepared resources, caches and import inbox.
- A separate, independently implemented JNI host has not replaced Starling's
  lifecycle implementation. The current SJHE Activity is a new launch owner
  over the retained Starling NativeActivity bridge.

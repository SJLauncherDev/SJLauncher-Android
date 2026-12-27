# APK Packaging and Renderer Integration Audit

**Reviewed branch:** `main`  
**Reviewed HEAD after renderer packaging fix:** `4b8ed3114ca837e4608be74fa294338243d08115`  
**Scope:** Static source/configuration review. No APK was downloaded, extracted, or inspected in this audit.

## Summary

| Check | Result | Evidence / limitation |
|---|---|---|
| Renderer extraction is connected to Android build | Pass (source-level) | `preBuild` depends on `syncZalithRendererLibraries`. |
| Renderer payload is copied into `jniLibs` | Pass (source-level) | Task extracts non-SJ-owned `.so` entries from the pinned Zalith universal APK into each ABI directory. |
| Four ABI directories configured | Pass (source-level) | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`. |
| Universal build ABI selection | Pass (configuration-level) | No ABI filter is set unless `sj.targetAbi` is supplied. |
| Dedicated ARM64 packaging excludes other ABI folders | Pass (configuration-level) | `packaging.jniLibs.excludes` excludes the other three ABIs when `sj.targetAbi=arm64-v8a`. |
| Required renderer filename coverage is checked during build | Pass (source-level) | `syncZalithRendererLibraries` now requires all 10 native files used by the operational GL4ES, Krypton, MobileGlues, Kopper/Zink and ANGLE backends for each of the four ABIs. |
| Renderer names match source-level loader expectations | Partial | Java and native loader use matching names for GL4ES, Krypton, MobileGlues, Kopper/Zink and ANGLE. Actual upstream APK entry presence was not inspected. |
| VirGL / Freedreno / Panfrost operational | **Not supported** | Java loader intentionally returns status `-30` because the OSMesa-to-EGL/context bridge is absent. |
| License files included in Android assets source set | Pass (source-level) | Notices are under `app/src/main/assets/licenses/`, the standard main assets directory. Actual APK asset entries were not inspected. |
| Actual released APK contains renderer binaries and notices | **Not verified** | Requires inspecting the exact APK. Source configuration alone is not proof of final APK contents. |

## Findings

### 1. Build-time extraction

`app/build.gradle` pins ZalithLauncher2 release `2.9.3` and defines SHA-256:

`f11724c0d23c81c24c358e8802d178e321b8ee961335058583134296dc01268b`

The `syncZalithRendererLibraries` task downloads the APK if the cache is absent or has a mismatched digest, verifies the downloaded digest, then extracts non-SJ-owned `.so` files from all four `lib/<ABI>/` directories into `app/src/main/jniLibs/<ABI>/`. The task is attached to `preBuild`.

The task now compares the extracted allowlisted entries against the complete required operational renderer payload for each ABI. It fails with the ABI name and missing filenames before Gradle packages the APK, rather than silently producing an APK with a partial renderer set. The generated renderer manifest also records the required payload list.

### 2. Java/native loader filename contract

The Java `RendererLoader` checks these files in Android's `nativeLibraryDir`:

- GL4ES: `libgl4es_114.so`
- Krypton: `libng_gl4es.so`
- MobileGlues: `libmobileglues.so`
- Kopper/Zink: `libEGL_mesa.so`, `libgallium_dri.so`, `libglxshim.so`, `libcutils.so`, `libhardware.so`
- ANGLE: `libEGL_angle.so`, `libGLESv2_angle.so`

The native loader also resolves sibling libraries beside `libsjlaunch.so` and uses the same primary filenames for these backends. However, this audit did not inspect the actual contents of the pinned Zalith APK, so the existence of every expected file for every ABI remains unconfirmed.

The Java loader deliberately rejects VirGL, Freedreno and Panfrost before checking their required file lists, returning `-30` because the OSMesa-to-EGL/context bridge is not included. Their presence in a UI/backend list must not be described as working renderer support.

### 3. APK packaging and ABI configuration

The Android Gradle configuration uses legacy JNI packaging. With no `sj.targetAbi` property, no explicit `ndk.abiFilters` is applied, allowing the four configured JNI ABI directories to be considered for the universal APK. The ARM64-only configuration excludes `armeabi-v7a`, `x86` and `x86_64`.

This is configuration-level evidence only. A built APK must still be checked with an archive listing to confirm the final `lib/<ABI>/` entries and their contents.

### 4. License notices

The repository has renderer and third-party license texts under `app/src/main/assets/licenses/`. Android's main assets source set normally packages that directory into the APK's assets tree, and no conflicting source-set override was identified in the reviewed Gradle file.

The presence of a notice in the source tree does not establish that it covers every extracted binary. The existing third-party register already records unresolved exact binary/source/license mappings. The actual APK asset list was not inspected.

### 5. Release artifact limitation

No APK from the fixed `main` HEAD has been built or inspected in this source-only change. A successful source-level assertion is not proof that the exact official Zalith APK contains the complete required payload or that AGP places those files in the final APK.

## Required next checks

1. Add build-time assertions for every renderer filename that is claimed as supported, per ABI.
2. Inspect the exact APK produced from the current `backup` HEAD and list every `lib/<ABI>/*.so` entry.
3. Extract and verify the APK's `assets/licenses/` entries and generated renderer source manifest.
4. Record SHA-256 values for the actual packaged renderer binaries and map each to its exact source release/revision.
5. Keep VirGL, Freedreno and Panfrost labelled unavailable until their context bridge is implemented and tested.

## Audit conclusion

**The source-level partial-payload gap is fixed:** Gradle now rejects any ABI whose Zalith extraction is missing one or more of the 10 operational renderer libraries, and the APK audit script independently checks the same filenames in both source JNI folders and the final APK. Final APK inclusion, native loadability and third-party license clearance remain unverified until a build is run and its exact APK is inspected.

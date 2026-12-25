# SJ Launcher Runtime & Java Compatibility Audit

Status: **Source-level audit; runtime payload, build, and device verification pending**  
Target branch: `backup`

## 1. Scope

Reviewed `JavaRuntimeManager.java`, `RuntimeCompat.java`, `SJRuntimeInstaller.java`, `SJBundledAssetInstaller.java`, and the runtime-related configuration in `app/build.gradle`. This report distinguishes source checks from verification of the actual bundled archives and installed JVMs.

## 2. Runtime selection and ABI findings

- The launcher declares Java 8, 17, 21, and 25.
- `getAndroidAbi()` selects an ABI matching the running Android process bitness, rather than simply taking the device's first advertised ABI. This is the correct direction for matching JNI/JNA/JVM payloads.
- ABI-to-ELF machine mapping is present for arm64-v8a (AArch64/183), armeabi-v7a (ARM/40), x86 (3), and x86_64 (62).
- Runtime archive mapping exists for all four ABIs except Java 25 on x86, which is explicitly rejected by source code. Therefore four-ABI launcher support does not mean every Java version is available on every ABI.
- Automatic runtime order is Java 21, 17, 8, then 25. This prioritizes a modern runtime, but the actual selected Java major must still be compatible with the Minecraft profile.
- `recommendedVersion(requiredMajor)` maps every major greater than 21 to Java 25. This is unsafe for a future profile requiring Java 26 or later: Java 25 cannot execute newer class-file versions. The mapping should reject unsupported required majors rather than silently returning 25.

## 3. ELF and runtime layout validation

- `RuntimeCompat` checks ELF magic, class, little-endian encoding, and `e_machine` against the current Android process ABI when locating `java`, `libjvm.so`, and runtime libraries.
- Runtime installation separately validates ELF class and machine for `java`, `libjvm.so`, `libnet.so`, and `libnio.so`.
- Runtime usability additionally requires `libjava.so`, `libnet.so`, and `libnio.so`; Java 17/21/25 also require a `lib/modules` image.
- Java 8 deliberately does not require `rt.jar` in the final usability check. This is flexible for nonstandard runtime layouts, but it means class-library completeness is not fully proven by this check.
- ELF header validation does not inspect `DT_NEEDED`, SONAME, symbol versions, or whether Android's linker can resolve the complete native dependency graph. A matching ELF machine is necessary, not sufficient, for JVM startup.
- `libjli.so` has a resolver, but the audited runtime usability gate does not require it. Whether it is required by the actual selected launch path should be documented and tested.

## 4. Bundled archive integrity and extraction

- Runtime archives are copied from APK assets; the installer does not download runtimes from the network at runtime.
- The expected runtime asset set includes `universal.tar.xz`, the ABI-specific archive, `version`, and `SHA256SUMS`.
- The cache verifier validates SHA-256 for the universal and ABI-specific archives and checks that both required archives are listed.
- The verifier does not require or validate the `version` marker against the requested Java major. The marker is copied but not used as a compatibility gate.
- The TAR extractor rejects absolute paths and `..` traversal, checks canonical destination paths, and validates symbolic-link targets before creating them.
- The installed runtime is extracted into a temporary directory, validated, then moved into place with backup/restore handling. This is a good transactional installation pattern.
- Runtime payloads, actual SHA-256 values, upstream release provenance, and per-ABI archive contents were not independently inspected in this audit.

## 5. Component/JNA observations

- The bundled asset installer copies the selected ABI's JNA native library and checks that its ELF architecture matches the process.
- The audited copy path checks that component/JNA assets are non-empty, but does not hash every copied JAR or JNA `.so` against a per-file manifest at install time.
- The runtime installer references a runtime manifest, but this source audit does not prove that every runtime archive, JNA binary, and license/source record is mapped to an exact upstream version and digest.

## 6. Readiness classification

- **Source selection and ABI mapping:** present for four Android ABIs.
- **Runtime archive availability:** source maps Java 8/17/21/25; Java 25 x86 is explicitly unavailable.
- **ELF header validation:** present.
- **Archive SHA-256 verification:** present for the two runtime archives selected for installation, based on bundled `SHA256SUMS`.
- **Complete native dependency/symbol validation:** not established.
- **Runtime payload and provenance verification:** pending.
- **Build and device JVM startup tests:** not performed by this audit.

## 7. Required fixes and verification

1. Change `recommendedVersion()` so required majors above 25 return unsupported/null until a compatible runtime is bundled; never silently select Java 25 for a newer class-file target.
2. Validate the `version` marker against the requested major and include it in the integrity manifest/check procedure.
3. Add a per-file SHA-256 manifest for JNA native binaries and critical component JARs, and verify those hashes during asset installation.
4. For each ABI and Java major, inspect `java`, `libjvm.so`, `libjava.so`, `libnet.so`, `libnio.so`, and `libjli.so` using NDK ELF tools; record class, machine, SONAME, `DT_NEEDED`, and required exported symbols.
5. Confirm the full runtime dependency closure can be loaded by Android's linker in the app process; do not treat ELF header checks as proof of launchability.
6. Test Java 8, 17, 21, and 25 separately on supported ABI/device combinations, recording `java -version`, JNI VM creation, runtime library preload, and a minimal Java main-class launch.
7. Test Java 25 x86 selection explicitly and ensure the UI reports it as unavailable rather than beginning an installation.
8. Test Minecraft profile major selection at boundaries: 8, 16/17, 18/21, 22/25, and greater than 25.

## 8. External compatibility context

- Microsoft Build of OpenJDK lists Linux x64 and AArch64 support for Java 17, 21, and 25, but those certified desktop/server Linux targets do not certify Android runtime compatibility: https://learn.microsoft.com/en-us/java/openjdk/support
- Oracle's JDK installation documentation lists Linux x64 and Linux AArch64 archives for JDK 17/21/25. These are Linux distributions, not proof that those archives can run in Android's app linker namespace: https://docs.oracle.com/en/java/javase/21/install/installation-jdk-linux-platforms.html

## 9. Conclusion

The runtime manager has meaningful ABI-aware ELF checks, archive checksum verification, safe extraction, and transactional installation. However, Java 25 is not mapped for x86, future Java majors can be incorrectly mapped to Java 25, the runtime version marker is not validated, and full native dependency/symbol compatibility remains unproven. No runtime is marked device-ready by this audit.
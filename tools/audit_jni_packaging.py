#!/usr/bin/env python3
"""Verify JNI shared-library files are present in the built APK for each target ABI."""
from __future__ import annotations

import argparse
import hashlib
import re
import zipfile
from pathlib import Path

ABIS = ("arm64-v8a", "armeabi-v7a", "x86", "x86_64")

# Required payloads follow the pinned SJLibraries manifest. GL4ES and ANGLE
# cover four ABIs; Krypton, MobileGlues, Mesa and Zink are ARM64-only.
REQUIRED_RENDERER_LIBRARIES_BY_ABI = {
    "arm64-v8a": (
        "libgl4es_114.so",
        "libng_gl4es.so",
        "libmobileglues.so",
        "libEGL_mesa.so",
        "libgallium_dri.so",
        "libglxshim.so",
        "libcutils.so",
        "libhardware.so",
        "libEGL_angle.so",
        "libGLESv2_angle.so",
        "libOSMesa_2121.so",
        "libOSMesa_2300d.so",
        "libOSMesa_8.so",
        "libVkLayer_khronos_timeline_semaphore.so",
        "libshaderconv.so",
        "libvirgl_test_server.so",
        "libvulkan_freedreno.so",
    ),
    "armeabi-v7a": (
        "libgl4es_114.so",
        "libEGL_angle.so",
        "libGLESv2_angle.so",
    ),
    "x86": (
        "libgl4es_114.so",
        "libEGL_angle.so",
        "libGLESv2_angle.so",
    ),
    "x86_64": (
        "libgl4es_114.so",
        "libEGL_angle.so",
        "libGLESv2_angle.so",
    ),
}


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def expected_abis(target_abi: str) -> tuple[str, ...]:
    if target_abi == "universal":
        return ABIS
    if target_abi not in ABIS:
        raise ValueError(f"unsupported target ABI: {target_abi}")
    return (target_abi,)


def audit_jni_packaging(native_root: Path | list[Path], apk_path: Path,
                        target_abi: str) -> tuple[list[str], bool]:
    native_roots = native_root if isinstance(native_root, list) else [native_root]
    report = ["# SJ Launcher JNI APK Packaging Audit", "",
              f"- APK: {apk_path}",
              f"- Target: {target_abi}", ""]
    blocked = False
    with zipfile.ZipFile(apk_path) as apk:
        names = set(apk.namelist())
        for abi in expected_abis(target_abi):
            report += [f"## {abi}", ""]
            source_map = {}
            for root in native_roots:
                directory = root / abi
                if not directory.is_dir():
                    continue
                for path in directory.iterdir():
                    if not path.is_file() or not re.search(r"\.so(?:\.\d+)*$", path.name):
                        continue
                    if path.name in source_map:
                        raise ValueError(
                            f"duplicate JNI library across roots for {abi}: {path.name}")
                    source_map[path.name] = path
            sources = [source_map[name] for name in sorted(source_map)]
            if not sources:
                blocked = True
                report += ["**BLOCKED:** no JNI shared libraries found in the generated source directory.", ""]
                continue
            missing = []
            mismatched = []
            for source in sources:
                entry = f"lib/{abi}/{source.name}"
                if entry not in names:
                    missing.append(source.name)
                    continue
                with apk.open(entry) as packaged:
                    digest = hashlib.sha256()
                    for chunk in iter(lambda: packaged.read(1024 * 1024), b""):
                        digest.update(chunk)
                if digest.hexdigest() != sha256_file(source):
                    mismatched.append(source.name)
            report += [f"- Source JNI libraries: {len(sources)}",
                       f"- APK JNI entries found: {len(sources) - len(missing)}",
                       f"- Missing APK entries: {', '.join(missing) if missing else 'none'}",
                       f"- Content mismatches: {', '.join(mismatched) if mismatched else 'none'}"]
            if missing or mismatched:
                blocked = True
                report.append("**BLOCKED:** JNI source files were omitted or changed during APK packaging.")
            else:
                report.append("**PACKAGING CHECK PASS**")
            report.append("")

        unexpected = sorted(
            entry for entry in names
            if entry.startswith("lib/") and entry.endswith(".so")
            and len(entry.split("/")) >= 3
            and entry.split("/")[1] not in expected_abis(target_abi)
        )
        if unexpected:
            blocked = True
            report += ["## Unexpected ABI entries", "",
                       *[f"- {entry}" for entry in unexpected],
                       "**BLOCKED:** APK contains native libraries for an ABI outside the selected target.", ""]
    report += ["## Overall status", "",
               "**BLOCKED** — JNI packaging checks failed." if blocked
               else "**PASS** — all generated JNI shared libraries are present byte-for-byte in the APK for the selected ABI set.",
               "", "This verifies APK packaging only; it does not prove that native libraries load or render correctly.", ""]
    return report, blocked


def audit_required_renderer_payloads(native_roots: list[Path], apk_path: Path,
                                     target_abi: str) -> tuple[list[str], bool]:
    """Require every operational renderer payload in source and in the APK."""
    report = ["## Required renderer payload coverage", ""]
    blocked = False
    with zipfile.ZipFile(apk_path) as apk:
        apk_names = set(apk.namelist())
        for abi in expected_abis(target_abi):
            source_names = set()
            for root in native_roots:
                directory = root / abi
                if directory.is_dir():
                    source_names.update(
                        path.name for path in directory.iterdir()
                        if path.is_file() and path.name.endswith(".so")
                    )
            missing_source = sorted(set(REQUIRED_RENDERER_LIBRARIES_BY_ABI[abi]) - source_names)
            missing_apk = sorted(
                name for name in REQUIRED_RENDERER_LIBRARIES_BY_ABI[abi]
                if f"lib/{abi}/{name}" not in apk_names
            )
            report += [f"### {abi}",
                       f"- Required renderer libraries: {len(REQUIRED_RENDERER_LIBRARIES_BY_ABI[abi])}",
                       f"- Missing from native source: {', '.join(missing_source) if missing_source else 'none'}",
                       f"- Missing from APK: {', '.join(missing_apk) if missing_apk else 'none'}"]
            if missing_source or missing_apk:
                blocked = True
                report.append("**BLOCKED:** at least one operational renderer payload is absent.")
            else:
                report.append("**RENDERER PAYLOAD PASS**")
            report.append("")
    return report, blocked


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--native-root", required=True, type=Path, action="append")
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--target-abi", choices=("universal", *ABIS), default="universal")
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()
    if not args.apk.is_file():
        parser.error(f"APK does not exist: {args.apk}")
    lines, blocked = audit_jni_packaging(args.native_root, args.apk, args.target_abi)
    renderer_lines, renderer_blocked = audit_required_renderer_payloads(
        args.native_root, args.apk, args.target_abi)
    lines += renderer_lines
    blocked = blocked or renderer_blocked
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines), encoding="utf-8")
    print("\n".join(lines))
    return 1 if blocked else 0


if __name__ == "__main__":
    raise SystemExit(main())

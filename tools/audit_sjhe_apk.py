#!/usr/bin/env python3
"""Verify SJHE shared libraries and their in-APK dependency closure."""
from __future__ import annotations

import argparse
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

ABI_IDENTITY = {
    "arm64-v8a": ("ELF64", "AArch64"),
    "armeabi-v7a": ("ELF32", "ARM"),
    "x86": ("ELF32", "Intel 80386"),
    "x86_64": ("ELF64", "Advanced Micro Devices X86-64"),
}
ABIS = tuple(ABI_IDENTITY)
SJHE_LIBRARIES = (
    "libsjhe_core.so",
    "libsjhe_host.so",
    "libsjhe_runtime.so",
    "libsjhe_renderer.so",
    "libsjhe_platform.so",
    "libsjhe_exec.so",
    "libsjhe_resource.so",
    "libsjhe_compat.so",
)
# sjhe_exec is a thin adapter over the existing execution implementation.
REQUIRED_SUPPORT_LIBRARIES = ("libsjexec.so", "libc++_shared.so")
ANDROID_SYSTEM_LIBRARIES = frozenset((
    "libc.so", "libm.so", "libdl.so", "liblog.so", "libandroid.so",
    "libEGL.so", "libGLESv1_CM.so", "libGLESv2.so", "libvulkan.so",
    "libz.so", "libjnigraphics.so", "libnativewindow.so",
))


def inspect(readelf: str, path: Path, *args: str) -> str:
    result = subprocess.run([readelf, *args, str(path)], text=True,
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                            check=False)
    if result.returncode:
        raise RuntimeError(result.stdout.strip() or f"llvm-readelf failed: {path.name}")
    return result.stdout


def parse_identity(output: str) -> tuple[str | None, str | None]:
    cls = re.search(r"^\\s*Class:\\s*(ELF32|ELF64)\\s*$", output, re.M)
    machine = re.search(r"^\\s*Machine:\\s*(.+?)\\s*$", output, re.M)
    return (cls.group(1) if cls else None, machine.group(1) if machine else None)


def parse_soname(output: str) -> str | None:
    match = re.search(r"Library soname: \\[([^]]+)\\]", output)
    return match.group(1) if match else None


def parse_needed(output: str) -> tuple[str, ...]:
    return tuple(dict.fromkeys(re.findall(r"Shared library: \\[([^]]+)\\]", output)))


def expected_abis(target: str) -> tuple[str, ...]:
    if target == "universal":
        return ABIS
    if target not in ABI_IDENTITY:
        raise ValueError(f"unsupported ABI: {target}")
    return (target,)


def audit(apk_path: Path, target: str, readelf: str) -> tuple[list[str], bool]:
    report = ["# SJHE APK Packaging Audit", "", f"- APK: {apk_path}",
              f"- ABI target: {target}", ""]
    blocked = False
    with zipfile.ZipFile(apk_path) as apk, tempfile.TemporaryDirectory() as temp:
        names = set(apk.namelist())
        for abi in expected_abis(target):
            report += [f"## {abi}", ""]
            required = (*SJHE_LIBRARIES, *REQUIRED_SUPPORT_LIBRARIES)
            extracted: dict[str, Path] = {}
            for name in required:
                entry = f"lib/{abi}/{name}"
                if entry not in names:
                    report.append(f"- **MISSING:** {entry}")
                    blocked = True
                    continue
                output = Path(temp) / abi / name
                output.parent.mkdir(parents=True, exist_ok=True)
                output.write_bytes(apk.read(entry))
                extracted[name] = output

            records: dict[str, tuple[str | None, tuple[str, ...]]] = {}
            for name, path in extracted.items():
                try:
                    header = inspect(readelf, path, "-h")
                    identity = parse_identity(header)
                    expected = ABI_IDENTITY[abi]
                    dynamic = inspect(readelf, path, "-d")
                    soname = parse_soname(dynamic)
                    needed = parse_needed(dynamic)
                    records[name] = (soname, needed)
                    if identity != expected:
                        blocked = True
                        report.append(f"- **ABI MISMATCH:** {name}: {identity}, expected {expected}")
                    elif soname != name:
                        blocked = True
                        report.append(f"- **SONAME MISMATCH:** {name}: {soname or 'missing'}")
                    else:
                        report.append(f"- PASS: {name} ({identity[0]}, {identity[1]}, SONAME {soname})")
                except (OSError, RuntimeError) as exc:
                    blocked = True
                    report.append(f"- **INSPECTION FAILED:** {name}: {exc}")

            aliases = {name: name for name in records}
            for name, (soname, _) in records.items():
                if soname:
                    aliases[soname] = name
            for name, (_, needed) in records.items():
                missing = sorted(dep for dep in needed
                                 if dep not in ANDROID_SYSTEM_LIBRARIES and dep not in aliases)
                if missing:
                    blocked = True
                    report.append(f"- **UNRESOLVED DT_NEEDED:** {name}: {', '.join(missing)}")
            if not blocked:
                report.append("- ABI-local SJHE dependency closure: PASS")
            report.append("")

    report += ["## Overall status", "",
               "**BLOCKED** — missing libraries or ELF/dependency checks failed."
               if blocked else
               "**PASS** — all eight SJHE libraries and the SJExec support library are present, ABI-correct, and have resolvable bundled dependencies.",
               "", "This is a static APK audit. It does not prove Android runtime loading, JNI execution, GPU initialization, or gameplay.", ""]
    return report, blocked


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--target-abi", choices=("universal", *ABIS), default="universal")
    parser.add_argument("--readelf", required=True)
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()
    if not args.apk.is_file():
        parser.error(f"APK does not exist: {args.apk}")
    lines, blocked = audit(args.apk, args.target_abi, args.readelf)
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\\n".join(lines), encoding="utf-8")
    print("\\n".join(lines))
    return 1 if blocked else 0


if __name__ == "__main__":
    raise SystemExit(main())

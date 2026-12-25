#!/usr/bin/env python3
"""Audit JNI ELF class/machine and ABI-local DT_NEEDED dependency closure."""
from __future__ import annotations

import argparse
import re
import subprocess
from pathlib import Path

ABI_ELF = {
    "arm64-v8a": ("ELF64", "AArch64"),
    "armeabi-v7a": ("ELF32", "ARM"),
    "x86": ("ELF32", "Intel 80386"),
    "x86_64": ("ELF64", "Advanced Micro Devices X86-64"),
}
ANDROID_SYSTEM_LIBRARIES = frozenset((
    "libc.so", "libm.so", "libdl.so", "liblog.so", "libandroid.so",
    "libEGL.so", "libGLESv1_CM.so", "libGLESv2.so", "libvulkan.so",
    "libz.so", "libjnigraphics.so", "libmediandk.so", "libnativewindow.so",
    "libsync.so", "libOpenSLES.so", "libaaudio.so", "libcamera2ndk.so",
    "libbinder_ndk.so",
))


def run_readelf(readelf: str, *args: str) -> str:
    result = subprocess.run([readelf, *args], check=False, text=True,
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    if result.returncode:
        raise RuntimeError(result.stdout.strip() or "llvm-readelf failed")
    return result.stdout


def parse_elf_identity(output: str) -> tuple[str | None, str | None]:
    elf_class = re.search(r"^\s*Class:\s*(ELF32|ELF64)\s*$", output, re.M)
    machine = re.search(r"^\s*Machine:\s*(.+?)\s*$", output, re.M)
    return (elf_class.group(1) if elf_class else None,
            machine.group(1) if machine else None)


def parse_needed(output: str) -> tuple[str, ...]:
    return tuple(dict.fromkeys(re.findall(r"Shared library: \[([^]]+)\]", output)))


def parse_soname(output: str) -> str | None:
    match = re.search(r"Library soname: \[([^]]+)\]", output)
    return match.group(1) if match else None


def build_index(records: dict[str, tuple[str | None, tuple[str, ...]]]
                ) -> tuple[dict[str, tuple[str, ...]], dict[str, str], set[str]]:
    graph: dict[str, tuple[str, ...]] = {}
    aliases: dict[str, str] = {}
    collisions: set[str] = set()
    for filename, (soname, needed) in records.items():
        graph[filename] = needed
        for alias in {filename, soname} - {None}:
            previous = aliases.get(alias)
            if previous is not None and previous != filename:
                collisions.add(alias)
            else:
                aliases[alias] = filename
    return graph, aliases, collisions


def resolve_closure(root: str, graph: dict[str, tuple[str, ...]],
                    aliases: dict[str, str]) -> set[str]:
    missing: set[str] = set()
    visited: set[str] = set()
    pending = [root]
    while pending:
        requested = pending.pop()
        if requested in ANDROID_SYSTEM_LIBRARIES:
            continue
        current = aliases.get(requested)
        if current is None:
            missing.add(requested)
            continue
        if current in visited:
            continue
        visited.add(current)
        pending.extend(graph.get(current, ()))
    return missing


def audit_roots(native_roots: list[Path], readelf: str) -> tuple[list[str], bool]:
    report = ["# JNI ELF Architecture and Dependency Closure Audit", ""]
    blocked = False
    for abi, expected in ABI_ELF.items():
        report += [f"## {abi}", ""]
        files: dict[str, Path] = {}
        for root in native_roots:
            directory = root / abi
            if not directory.is_dir():
                continue
            for path in sorted(directory.iterdir()):
                if not path.is_file() or not re.search(r"\.so(?:\.\d+)*$", path.name):
                    continue
                if path.name in files:
                    report.append(f"- **BLOCKED:** duplicate library filename across roots: {path.name}")
                    blocked = True
                else:
                    files[path.name] = path
        if not files:
            report += ["- No shared libraries found.", ""]
            continue

        records: dict[str, tuple[str | None, tuple[str, ...]]] = {}
        for name, path in files.items():
            try:
                identity = parse_elf_identity(run_readelf(readelf, "-h", str(path)))
                dynamic = run_readelf(readelf, "-d", str(path))
                records[name] = (parse_soname(dynamic), parse_needed(dynamic))
                actual_class, actual_machine = identity
                class_ok = actual_class == expected[0]
                machine_ok = actual_machine == expected[1]
                report.append(f"### {name}")
                report.append(f"- ELF class: {actual_class or 'unknown'} (expected {expected[0]})")
                report.append(f"- Machine: {actual_machine or 'unknown'} (expected {expected[1]})")
                if not class_ok or not machine_ok:
                    blocked = True
                    report.append("- **BLOCKED:** ELF architecture does not match directory ABI.")
                else:
                    report.append("- Architecture check: PASS")
                report.append(f"- SONAME: {parse_soname(dynamic) or 'not declared'}")
                report.append(f"- DT_NEEDED: {', '.join(parse_needed(dynamic)) or 'none'}")
                report.append("")
            except (OSError, RuntimeError) as exc:
                blocked = True
                report += [f"### {name}", f"- **BLOCKED:** ELF inspection failed: {exc}", ""]
        graph, aliases, collisions = build_index(records)
        if collisions:
            blocked = True
            report.append(f"- **BLOCKED:** duplicate SONAME aliases: {', '.join(sorted(collisions))}")
        for name in records:
            missing = resolve_closure(name, graph, aliases)
            if missing:
                blocked = True
                report.append(f"- **BLOCKED:** {name} unresolved dependencies: {', '.join(sorted(missing))}")
        if not collisions and all(not resolve_closure(name, graph, aliases) for name in records):
            report.append("- ABI-local dependency closure: PASS")
        report.append("")

    report += ["## Overall status", "",
               "**BLOCKED** — one or more architecture, inspection, duplicate, or dependency checks failed."
               if blocked else
               "**STATIC AUDIT PASS** — all discovered JNI libraries match their ABI and resolve bundled dependencies.",
               "", "This is a static ELF audit; it does not prove Android linker namespace compatibility, runtime loading, or rendering.", ""]
    return report, blocked


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--native-root", required=True, action="append", type=Path)
    parser.add_argument("--readelf", required=True)
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()
    lines, blocked = audit_roots(args.native_root, args.readelf)
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines), encoding="utf-8")
    print("\n".join(lines))
    return 1 if blocked else 0


if __name__ == "__main__":
    raise SystemExit(main())

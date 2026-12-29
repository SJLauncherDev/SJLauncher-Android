#!/usr/bin/env python3
"""Audit OSMesa payloads, exports, and ABI-local ELF dependency closure."""
from __future__ import annotations

import argparse
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

ABIS = ("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
REQUIRED_SYMBOLS = (
    "OSMesaCreateContextExt", "OSMesaMakeCurrent", "OSMesaDestroyContext",
    "OSMesaGetColorBuffer", "OSMesaGetDepthBuffer", "OSMesaGetProcAddress",
)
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


def parse_defined_osmesa_exports(output: str) -> set[str]:
    exported = set()
    for line in output.splitlines():
        fields = line.split()
        if len(fields) < 8 or fields[6] == "UND":
            continue
        # dlsym() can resolve only externally visible dynamic symbols.
        # Ignore LOCAL and HIDDEN/INTERNAL entries even if their names match.
        if fields[4] not in ("GLOBAL", "WEAK") or fields[5] not in ("DEFAULT", "PROTECTED"):
            continue
        match = re.match(r"(OSMesa[A-Za-z0-9_]+)(?:@.*)?$", fields[7])
        if match:
            exported.add(match.group(1))
    return exported


def is_osmesa_shared_object(entry_name: str, abi: str) -> bool:
    prefix = f"lib/{abi}/"
    if not entry_name.startswith(prefix):
        return False
    name = entry_name[len(prefix):]
    return "osmesa" in name.lower() and re.search(r"\.so(?:\.\d+)*$", name) is not None


def parse_needed_libraries(output: str) -> tuple[str, ...]:
    return tuple(dict.fromkeys(re.findall(r"Shared library: \[([^]]+)\]", output)))


def parse_soname(output: str) -> str | None:
    match = re.search(r"Library soname: \[([^]]+)\]", output)
    return match.group(1) if match else None


def build_dependency_index(records: dict[str, tuple[str | None, tuple[str, ...]]]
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


def resolve_dependency_closure(root: str, graph: dict[str, tuple[str, ...]],
                               aliases: dict[str, str] | None = None) -> tuple[set[str], set[str]]:
    aliases = aliases or {name: name for name in graph}
    visited: set[str] = set()
    missing: set[str] = set()
    pending = [root]
    while pending:
        requested = pending.pop()
        current = aliases.get(requested)
        if current is None:
            missing.add(requested)
            continue
        if current in visited:
            continue
        visited.add(current)
        for dep in graph.get(current, ()):
            if dep in ANDROID_SYSTEM_LIBRARIES:
                continue
            if dep not in aliases:
                missing.add(dep)
            else:
                pending.append(dep)
    return visited, missing


def inspect_abi_libraries(abi: str, native_root: Path, apk: zipfile.ZipFile,
                          apk_names: set[str], readelf: str, temp_dir: Path,
                          lines: list[str]) -> tuple[dict[str, tuple[str | None, tuple[str, ...]]], set[str]]:
    prefix = f"lib/{abi}/"
    paths: dict[str, Path] = {}
    abi_dir = native_root / abi
    if abi_dir.is_dir():
        for path in abi_dir.iterdir():
            if path.is_file() and re.search(r"\.so(?:\.\d+)*$", path.name):
                paths[path.name] = path

    for entry in sorted(n for n in apk_names if n.startswith(prefix)
                        and re.search(r"\.so(?:\.\d+)*$", n[len(prefix):])):
        name = entry[len(prefix):]
        if name not in paths:
            target = temp_dir / name
            target.parent.mkdir(parents=True, exist_ok=True)
            with apk.open(entry) as source, target.open("wb") as output:
                output.write(source.read())
            paths[name] = target

    records: dict[str, tuple[str | None, tuple[str, ...]]] = {}
    failed: set[str] = set()
    for name, path in paths.items():
        try:
            dynamic = run_readelf(readelf, "-d", str(path))
            records[name] = (parse_soname(dynamic), parse_needed_libraries(dynamic))
        except (OSError, RuntimeError) as exc:
            failed.add(name)
            lines.append(f"- **BLOCKED:** dependency inspection failed for {name}: {exc}")
    return records, failed


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--native-root", required=True, type=Path)
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--readelf", required=True)
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()
    if not args.apk.is_file():
        parser.error(f"pinned APK does not exist: {args.apk}")

    lines = ["# OSMesa Payload / Export / Dependency Audit", "",
             "Checks APK payloads, extracted JNI files, required exports, SONAME aliases, and ABI-local DT_NEEDED closure.",
             "Static ELF checks do not prove Android presentation or Minecraft rendering.", ""]
    blocked = False
    with zipfile.ZipFile(args.apk) as apk:
        apk_names = set(apk.namelist())
        for abi in ABIS:
            lines += [f"## {abi}", ""]
            abi_dir = args.native_root / abi
            extracted = {p.name: p for p in abi_dir.iterdir()
                         if p.is_file() and "osmesa" in p.name.lower()
                         and re.search(r"\.so(?:\.\d+)*$", p.name)} if abi_dir.is_dir() else {}
            archive_entries = sorted(n for n in apk_names if is_osmesa_shared_object(n, abi))
            osmesa_names = sorted(set(extracted) | {n.rsplit("/", 1)[-1] for n in archive_entries})
            if not osmesa_names:
                lines += ["OSMesa is not included for this ABI in the pinned Zalith payload; audit skipped.", ""]
                continue

            with tempfile.TemporaryDirectory(prefix="sj-osmesa-audit-") as temp:
                records, failed = inspect_abi_libraries(
                    abi, args.native_root, apk, apk_names, args.readelf, Path(temp), lines)
                graph, aliases, collisions = build_dependency_index(records)
                if failed:
                    blocked = True
                if collisions:
                    referenced = {dep for _, needed in records.values() for dep in needed}
                    referenced_collisions = collisions & referenced
                    if referenced_collisions:
                        blocked = True
                        lines.append(f"- **BLOCKED:** dependencies reference ambiguous SONAME aliases: {', '.join(sorted(referenced_collisions))}")
                    else:
                        lines.append(f"- SONAME alias note: multiple separately named OSMesa variants declare the same SONAME ({', '.join(sorted(collisions))}); no bundled dependency references that alias.")
                for name in osmesa_names:
                    entry = f"lib/{abi}/{name}"
                    library = extracted.get(name)
                    if library is None:
                        library = Path(temp) / name
                        if entry in archive_entries and not library.is_file():
                            with apk.open(entry) as source, library.open("wb") as output:
                                output.write(source.read())
                    lines += [f"### {name}", "",
                              f"- APK entry: {'present' if entry in archive_entries else 'absent'}",
                              f"- Extracted JNI file: {'present' if name in extracted else 'absent'}"]
                    if not name.endswith(".so"):
                        blocked = True
                        lines.append("- **BLOCKED:** versioned soname; current Gradle importer may not package it.")
                    if name not in extracted:
                        blocked = True
                    try:
                        exports = parse_defined_osmesa_exports(
                            run_readelf(args.readelf, "--dyn-syms", "--wide", str(library)))
                        missing_exports = [symbol for symbol in REQUIRED_SYMBOLS if symbol not in exports]
                        dynamic = run_readelf(args.readelf, "-d", str(library))
                        needed = parse_needed_libraries(dynamic)
                        soname = parse_soname(dynamic)
                        lines += [f"- SONAME: {soname or 'not declared'}",
                                  f"- Size: {library.stat().st_size} bytes",
                                  f"- Required exports: {len(REQUIRED_SYMBOLS) - len(missing_exports)}/{len(REQUIRED_SYMBOLS)}",
                                  f"- Missing exports: {', '.join(missing_exports) if missing_exports else 'none'}",
                                  f"- DT_NEEDED: {', '.join(needed) if needed else 'none'}"]
                        if missing_exports:
                            blocked = True
                            lines.append("**BLOCKED:** required GLFW OSMesa exports are incomplete.")
                        else:
                            lines.append("**SYMBOL CHECK PASS**")
                        _, missing_deps = resolve_dependency_closure(name, graph, aliases)
                        lines.append(f"- Transitive missing dependencies: {', '.join(sorted(missing_deps)) if missing_deps else 'none'}")
                        if missing_deps:
                            blocked = True
                            lines.append("**BLOCKED:** dependency closure is incomplete for this ABI.")
                    except (OSError, RuntimeError) as exc:
                        blocked = True
                        lines.append(f"**BLOCKED:** ELF inspection failed: {exc}")
                    lines.append("")

    lines += ["## Overall status", "",
              "**BLOCKED** — one or more ABI payload, extraction, symbol, or dependency checks failed." if blocked
              else "**STATIC AUDIT PASS** — inspected OSMesa payloads expose required symbols and have no unresolved bundled dependencies.",
              "", "This does not validate ANativeWindow presentation, renderer compatibility, or Minecraft frame output.",
              "Do not enable VirGL/Freedreno/Panfrost based on this report alone.", ""]
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines), encoding="utf-8")
    print("\n".join(lines))
    return 1 if blocked else 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""Audit staged Android shared-library dependency closure for each supported ABI."""
from __future__ import annotations

import argparse
import re
import subprocess
import sys
from collections import defaultdict, deque
from pathlib import Path

ABI_TRIPLES = {
    "arm64-v8a": "aarch64-linux-android",
    "armeabi-v7a": "arm-linux-androideabi",
    "x86": "i686-linux-android",
    "x86_64": "x86_64-linux-android",
}
NEEDED_RE = re.compile(r"Shared library: \[(.*?)\]")
SONAME_RE = re.compile(r"Library soname: \[(.*?)\]")


def fail(message: str) -> None:
    print(f"ERROR: {message}", file=sys.stderr)
    raise SystemExit(1)


def dynamic_info(readelf: Path, library: Path) -> tuple[str, list[str]]:
    result = subprocess.run(
        [str(readelf), "-d", str(library)],
        check=False, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
    )
    if result.returncode:
        fail(f"llvm-readelf failed for {library}: {result.stderr.strip()}")
    soname_match = SONAME_RE.search(result.stdout)
    needed = NEEDED_RE.findall(result.stdout)
    if any("/" in name or "\\" in name or name in ("", ".", "..") for name in needed):
        fail(f"unsafe DT_NEEDED entry in {library}: {needed}")
    return (soname_match.group(1) if soname_match else library.name), needed


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--ndk", required=True, type=Path)
    parser.add_argument("--staged", required=True, type=Path)
    parser.add_argument("--api", type=int, default=26)
    parser.add_argument("--abis", nargs="+", choices=tuple(ABI_TRIPLES), default=list(ABI_TRIPLES))
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()

    readelf = args.ndk / "toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
    sysroot = args.ndk / "toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib"
    if not readelf.is_file():
        fail(f"NDK llvm-readelf not found: {readelf}")

    lines: list[str] = [
        "SJ Launcher staged native dependency-closure audit",
        f"Android minimum API baseline: {args.api}",
        "Resolution policy: unique same-ABI filename/SONAME, otherwise exact NDK API stub.",
        "Duplicate SONAMEs are rejected only when a DT_NEEDED entry requires that ambiguous SONAME.",
        "",
    ]
    errors: list[str] = []

    for abi in args.abis:
        triple = ABI_TRIPLES[abi]
        abi_dir = args.staged / abi
        if not abi_dir.is_dir():
            fail(f"missing staged ABI directory: {abi_dir}")
        libraries = sorted(p for p in abi_dir.glob("*.so") if p.is_file())
        if not libraries:
            fail(f"no staged shared libraries for {abi}")

        platform_dir = sysroot / triple / str(args.api)
        if not platform_dir.is_dir():
            fail(f"NDK API {args.api} platform stubs missing: {platform_dir}")
        platform_names = {p.name for p in platform_dir.glob("*.so") if p.is_file()}
        # Explicit Android system-private runtime dependencies (not NDK app stubs).
        android_private_platform_names = {"libcutils.so", "libhardware.so"}

        soname_providers: dict[str, list[Path]] = defaultdict(list)
        filename_index: dict[str, Path] = {}
        metadata: dict[Path, tuple[str, list[str]]] = {}
        for library in libraries:
            soname, needed = dynamic_info(readelf, library)
            soname_providers[soname].append(library)
            filename_index[library.name] = library
            metadata[library] = (soname, needed)

        lines.append(f"===== ABI {abi} =====")
        lines.append(f"Staged libraries: {len(libraries)}")
        lines.append(f"API {args.api} NDK platform stubs: {len(platform_names)}")
        for soname, providers in sorted(soname_providers.items()):
            if len(providers) > 1:
                lines.append(
                    f"NOTE: duplicate SONAME {soname} is not selected implicitly: "
                    + ", ".join(p.name for p in providers)
                )

        visited: set[Path] = set()
        queue: deque[tuple[Path, tuple[str, ...]]] = deque(
            (library, (library.name,)) for library in libraries
        )
        resolved_edges = 0
        system_edges = 0

        while queue:
            library, chain = queue.popleft()
            if library in visited:
                continue
            visited.add(library)
            soname, needed_names = metadata[library]
            lines.append(f"{library.name} (SONAME={soname})")
            for needed in needed_names:
                # An exact packaged filename is unambiguous even when another
                # library advertises the same SONAME.
                provider = filename_index.get(needed)
                if provider is None:
                    providers = soname_providers.get(needed, [])
                    if len(providers) > 1:
                        errors.append(
                            f"{abi}: ambiguous dependency chain: "
                            + " -> ".join(chain + (needed,))
                            + "; providers: " + ", ".join(p.name for p in providers)
                        )
                        continue
                    if len(providers) == 1:
                        provider = providers[0]

                if provider is not None:
                    resolved_edges += 1
                    lines.append(f"  -> packaged: {needed} [{provider.name}]")
                    if provider not in visited:
                        queue.append((provider, chain + (needed,)))
                elif needed in platform_names:
                    system_edges += 1
                    lines.append(f"  -> Android API {args.api} NDK stub: {needed}")
                elif needed in android_private_platform_names:
                    system_edges += 1
                    lines.append(f"  -> Android system-private runtime dependency: {needed}")
                else:
                    chain_text = " -> ".join(chain + (needed,))
                    errors.append(f"{abi}: unresolved dependency chain: {chain_text}")

        lines.append(f"Resolved packaged edges: {resolved_edges}")
        lines.append(f"Resolved Android platform edges: {system_edges}")
        lines.append("")

    if errors:
        lines.extend(["DEPENDENCY CLOSURE: FAILED", *errors])
    else:
        lines.append("DEPENDENCY CLOSURE: PASSED for all staged ABI libraries.")

    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))
    return 1 if errors else 0


if __name__ == "__main__":
    raise SystemExit(main())

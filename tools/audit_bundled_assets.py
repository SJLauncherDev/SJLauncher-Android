#!/usr/bin/env python3
"""Verify every manifest-listed Components and Runtime asset is present and byte-identical in an APK."""
from __future__ import annotations

import argparse
import hashlib
import re
import sys
import zipfile
from pathlib import PurePosixPath

ASSET_PREFIX = "app/src/main/assets/"
ENTRY_RE = re.compile(r"^([0-9a-fA-F]{64})\\s+(.+?)\\s*$")


def load_manifest(zf: zipfile.ZipFile, manifest_path: str) -> list[tuple[str, str]]:
    apk_manifest = "assets/" + manifest_path.removeprefix(ASSET_PREFIX)
    try:
        raw = zf.read(apk_manifest).decode("utf-8")
    except KeyError as exc:
        raise ValueError(f"APK is missing manifest: {apk_manifest}") from exc

    entries: list[tuple[str, str]] = []
    seen: set[str] = set()
    for line_number, line in enumerate(raw.splitlines(), 1):
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or stripped.startswith(
            ("Source ", "Imported ", "Digest ", "Manifest ")
        ):
            continue
        match = ENTRY_RE.fullmatch(stripped)
        if not match:
            raise ValueError(f"{manifest_path}:{line_number}: malformed manifest row")
        digest, source_path = match.groups()
        if not source_path.startswith(ASSET_PREFIX):
            raise ValueError(f"{manifest_path}:{line_number}: path outside assets tree")
        relative = source_path[len(ASSET_PREFIX):]
        pure = PurePosixPath(relative)
        if pure.is_absolute() or any(part in ("", ".", "..") for part in pure.parts):
            raise ValueError(f"{manifest_path}:{line_number}: unsafe asset path {relative}")
        if relative in seen:
            raise ValueError(f"{manifest_path}:{line_number}: duplicate asset path {relative}")
        seen.add(relative)
        entries.append(("assets/" + relative, digest.lower()))
    if not entries:
        raise ValueError(f"{manifest_path}: no asset entries found")
    return entries


def audit(apk_path: str, manifests: list[str]) -> int:
    checked = 0
    failures: list[str] = []
    with zipfile.ZipFile(apk_path) as zf:
        names = set(zf.namelist())
        for manifest in manifests:
            for entry, expected in load_manifest(zf, manifest):
                if entry not in names:
                    failures.append(f"MISSING: {entry}")
                    continue
                digest = hashlib.sha256()
                with zf.open(entry) as stream:
                    for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                        digest.update(chunk)
                actual = digest.hexdigest()
                checked += 1
                if actual != expected:
                    failures.append(
                        f"SHA-256 mismatch: {entry} expected={expected} actual={actual}"
                    )
    print(f"{apk_path}: checked {checked} manifest-listed bundled assets.")
    if failures:
        print("\\n".join(failures), file=sys.stderr)
        return 1
    print("BUNDLED ASSET AUDIT: PASS")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True)
    parser.add_argument("--manifest", action="append", required=True)
    args = parser.parse_args()
    try:
        return audit(args.apk, args.manifest)
    except (OSError, ValueError, zipfile.BadZipFile) as error:
        print(f"BUNDLED ASSET AUDIT: FAILED: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())

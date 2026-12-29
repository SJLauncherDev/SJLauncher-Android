#!/usr/bin/env python3
"""Regression guard for current OSMesa renderer activation boundaries.

This source-level check verifies the current Java/native dispatch contract. It
does not prove that OSMesa can present frames or that a renderer works in-game.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")


java_loader = read("app/src/main/java/com/eka/sjlauncher/renderer/RendererLoader.java")
native_loader = read("app/src/main/jni/renderer/RendererLoader.cpp")
bridge = read("app/src/main/java/com/eka/sjlauncher/renderer/RendererBridge.java")
launch_engine = read("app/src/main/java/com/eka/sjlauncher/SJLaunchEngine.java")

# VirGL needs a vtest server thread and host EGL lifecycle that are not wired
# into the launcher yet, so Java must reject it before native activation.
if "VirGL requires its vtest server thread and host EGL lifecycle" not in java_loader:
    raise SystemExit("FAIL: VirGL Java preflight no longer explains its missing lifecycle")
if "return new Result(false" not in java_loader:
    raise SystemExit("FAIL: renderer Java preflight rejection path is missing")

# Hardware-specific backends must reject unknown or mismatched GPU families.
for token in ("positively identified", "freedreno && !adrenoGpu", "panfrost && !maliGpu"):
    if token not in java_loader:
        raise SystemExit(f"FAIL: GPU-family preflight check missing: {token}")

# The native OSMesa loader must map each backend to its intended payload and
# retain the loaded provider. VirGL is additionally blocked until its server
# and host-context lifecycle is integrated.
for token in (
    'std::strcmp(rendererId, "gallium_virgl") == 0',
    'std::strcmp(rendererId, "gallium_freedreno") == 0',
    'std::strcmp(rendererId, "gallium_panfrost") == 0',
    "return loadOsMesaBackend(config.id);",
    "VirGL activation blocked: vtest server/EGL host lifecycle is not integrated",
):
    if token not in native_loader:
        raise SystemExit(f"FAIL: native OSMesa dispatch contract changed: {token}")

if "does not activate or replace an EGL driver" not in bridge:
    raise SystemExit("FAIL: RendererBridge diagnostics-only contract changed")
if "No working EGL context bridge is registered for renderer:" not in launch_engine:
    raise SystemExit("FAIL: Java EGL preparation no longer fails closed by default")

print("PASS: VirGL remains blocked until its vtest/EGL lifecycle is integrated.")
print("PASS: Freedreno/Panfrost retain explicit GPU-family preflight checks.")
print("PASS: Native OSMesa backend dispatch and diagnostics-only bridge contracts are present.")
print("NOTE: This source guard does not validate device presentation or Minecraft frame output.")

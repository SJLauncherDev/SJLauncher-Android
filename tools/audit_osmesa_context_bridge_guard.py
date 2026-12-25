#!/usr/bin/env python3
"""Regression guard for renderers that still lack the OSMesa-to-EGL bridge.

This is deliberately a source-level safety check. It does not claim that a
context bridge exists, that renderer binaries are compatible, or that a game
can present frames.
"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]

def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")

java_loader = read("app/src/main/java/com/eka/sjlauncher/renderer/RendererLoader.java")
native_loader = read("app/src/main/jni/renderer/RendererLoader.cpp")
bridge = read("app/src/main/java/com/eka/sjlauncher/renderer/RendererBridge.java")
sjexec_header = read("app/src/main/jni/sjexec/include/sjexec.h")
launch_engine = read("app/src/main/java/com/eka/sjlauncher/SJLaunchEngine.java")

renderers = (
    "SJLaunchEngine.Renderer.VIRGL",
    "SJLaunchEngine.Renderer.FREEDRENO",
    "SJLaunchEngine.Renderer.PANFROST",
)
for renderer in renderers:
    if renderer not in java_loader:
        raise SystemExit(f"FAIL: Java preflight no longer guards {renderer}")

if "required OSMesa-to-EGL/context bridge" not in java_loader:
    raise SystemExit("FAIL: Java preflight no longer explains the missing bridge")
if "positively identified" not in java_loader:
    raise SystemExit("FAIL: unknown GPU hardware is no longer rejected for Gallium backends")
if 'freedreno && !adrenoGpu' not in java_loader or 'panfrost && !maliGpu' not in java_loader:
    raise SystemExit("FAIL: Freedreno/Panfrost GPU-family checks are incomplete")
if "-30" not in java_loader:
    raise SystemExit("FAIL: Java preflight rejection status changed; review required")

native_cases = (
    "case Backend::VIRGL:",
    "case Backend::FREEDRENO:",
    "case Backend::PANFROST:",
)
for case in native_cases:
    if case not in native_loader:
        raise SystemExit(f"FAIL: native activation guard missing {case}")

native_reject = native_loader.split("case Backend::VIRGL:", 1)[1]
native_reject = native_reject.split("case Backend::KOPPER_ZINK:", 1)[0]
if "return -30;" not in native_reject:
    raise SystemExit("FAIL: native OSMesa backends are no longer fail-closed")
if "OSMesa-to-EGL/context bridge" not in native_reject:
    raise SystemExit("FAIL: native rejection reason changed; review required")

if "does not activate or replace an EGL driver" not in bridge:
    raise SystemExit("FAIL: RendererBridge diagnostics-only contract changed")
if "sjexec_acq_egl_handle" not in sjexec_header:
    raise SystemExit("FAIL: expected SJExec EGL provider API not found")
for symbol in ("pojavCreateContext", "pojavMakeCurrent", "pojavSwapBuffers",
               "pojavTerminate", "OSMesaMakeCurrent"):
    if symbol in sjexec_header:
        raise SystemExit(
            f"FAIL: {symbol} appeared in SJExec header; review lifecycle integration"
        )

if "No working EGL context bridge is registered for renderer:" not in launch_engine:
    raise SystemExit("FAIL: Java EGL preparation no longer fails closed by default")

print("PASS: VirGL/Freedreno/Panfrost remain fail-closed in Java and native paths.")
print("PASS: RendererBridge remains diagnostics-only; no OSMesa lifecycle is claimed.")
print("NOTE: This guard is not an implementation, binary, ABI, or device test.")

#!/usr/bin/env python3
"""Tests for JNI APK packaging audit."""
import importlib.util
import tempfile
import unittest
import zipfile
from pathlib import Path

SCRIPT = Path(__file__).with_name("audit_jni_packaging.py")
SPEC = importlib.util.spec_from_file_location("audit_jni_packaging", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)


class JniPackagingAuditTest(unittest.TestCase):
    def test_audit_combines_multiple_native_roots(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            source = root / "source"
            generated = root / "generated"
            apk_path = root / "test.apk"
            for base, filename in ((source, "libsj.so"), (generated, "librenderer.so")):
                (base / "arm64-v8a").mkdir(parents=True)
                (base / "arm64-v8a" / filename).write_bytes(filename.encode())
            with zipfile.ZipFile(apk_path, "w") as apk:
                apk.writestr("lib/arm64-v8a/libsj.so", b"libsj.so")
                apk.writestr("lib/arm64-v8a/librenderer.so", b"librenderer.so")
            report, blocked = MODULE.audit_jni_packaging(
                [source, generated], apk_path, "arm64-v8a")
            self.assertFalse(blocked)
            self.assertIn("Source JNI libraries: 2", "\\n".join(report))

    def test_duplicate_library_across_roots_is_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            roots = [root / "one", root / "two"]
            for directory in roots:
                (directory / "arm64-v8a").mkdir(parents=True)
                (directory / "arm64-v8a" / "libdup.so").write_bytes(b"same")
            apk_path = root / "test.apk"
            with zipfile.ZipFile(apk_path, "w"):
                pass
            with self.assertRaises(ValueError):
                MODULE.audit_jni_packaging(roots, apk_path, "arm64-v8a")

    def test_universal_target_includes_all_four_abis(self):
        self.assertEqual(MODULE.expected_abis("universal"), MODULE.ABIS)

    def test_single_abi_target_is_restricted(self):
        self.assertEqual(MODULE.expected_abis("arm64-v8a"), ("arm64-v8a",))

    def test_invalid_target_is_rejected(self):
        with self.assertRaises(ValueError):
            MODULE.expected_abis("mips")

    def test_audit_detects_missing_and_mismatched_entries(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            native = root / "jni"
            apk_path = root / "test.apk"
            for abi in MODULE.ABIS:
                directory = native / abi
                directory.mkdir(parents=True)
                (directory / "libpresent.so").write_bytes(b"correct-" + abi.encode())
            with zipfile.ZipFile(apk_path, "w") as apk:
                for abi in MODULE.ABIS:
                    if abi == "x86":
                        continue
                    data = b"wrong" if abi == "x86_64" else b"correct-" + abi.encode()
                    apk.writestr(f"lib/{abi}/libpresent.so", data)
            report, blocked = MODULE.audit_jni_packaging(native, apk_path, "universal")
            self.assertTrue(blocked)
            rendered = "\n".join(report)
            self.assertIn("armeabi-v7a", rendered)
            self.assertIn("x86_64", rendered)
            self.assertIn("Content mismatches: libpresent.so", rendered)
            self.assertIn("Missing APK entries: libpresent.so", rendered)

    def test_arm64_target_rejects_foreign_abi_entries(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            native = root / "jni"
            (native / "arm64-v8a").mkdir(parents=True)
            (native / "arm64-v8a" / "libone.so").write_bytes(b"one")
            apk_path = root / "test.apk"
            with zipfile.ZipFile(apk_path, "w") as apk:
                apk.writestr("lib/arm64-v8a/libone.so", b"one")
                apk.writestr("lib/x86/libforeign.so", b"foreign")
            report, blocked = MODULE.audit_jni_packaging(native, apk_path, "arm64-v8a")
            self.assertTrue(blocked)
            self.assertIn("lib/x86/libforeign.so", "\n".join(report))

    def test_renderer_payload_matrix_matches_pinned_zalith_allowlist(self):
        self.assertEqual(
            set(MODULE.REQUIRED_RENDERER_LIBRARIES_BY_ABI["arm64-v8a"]),
            {
                "libEGL_angle.so",
                "libGLESv2_angle.so",
                "libOSMesa_2121.so",
                "libOSMesa_2300d.so",
                "libOSMesa_8.so",
                "libgl4es_114.so",
                "libshaderconv.so",
                "libvulkan_freedreno.so",
                "libvirgl_test_server.so",
                "libVkLayer_khronos_timeline_semaphore.so",
                "libjnidispatch.so",
                "libunpack200.so",
            },
        )
        for abi in ("armeabi-v7a", "x86", "x86_64"):
            self.assertEqual(
                set(MODULE.REQUIRED_RENDERER_LIBRARIES_BY_ABI[abi]),
                {"libgl4es_114.so", "libEGL_angle.so", "libGLESv2_angle.so"},
            )

    def test_required_renderer_payload_audit_passes_only_when_all_files_are_packaged(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            native = root / "jni"
            abi = "arm64-v8a"
            directory = native / abi
            directory.mkdir(parents=True)
            apk_path = root / "test.apk"
            with zipfile.ZipFile(apk_path, "w") as apk:
                for name in MODULE.REQUIRED_RENDERER_LIBRARIES_BY_ABI[abi]:
                    data = name.encode()
                    (directory / name).write_bytes(data)
                    apk.writestr(f"lib/{abi}/{name}", data)
            report, blocked = MODULE.audit_required_renderer_payloads(
                [native], apk_path, abi)
            self.assertFalse(blocked)
            self.assertIn("**RENDERER PAYLOAD PASS**", "\n".join(report))

    def test_required_renderer_payload_audit_blocks_missing_library(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            native = root / "jni"
            abi = "arm64-v8a"
            directory = native / abi
            directory.mkdir(parents=True)
            apk_path = root / "test.apk"
            missing = MODULE.REQUIRED_RENDERER_LIBRARIES_BY_ABI[abi][0]
            with zipfile.ZipFile(apk_path, "w") as apk:
                for name in MODULE.REQUIRED_RENDERER_LIBRARIES_BY_ABI[abi][1:]:
                    data = name.encode()
                    (directory / name).write_bytes(data)
                    apk.writestr(f"lib/{abi}/{name}", data)
            report, blocked = MODULE.audit_required_renderer_payloads(
                [native], apk_path, abi)
            self.assertTrue(blocked)
            self.assertIn(missing, "\n".join(report))

    def test_matching_apk_passes(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            native = root / "jni"
            for abi in MODULE.ABIS:
                directory = native / abi
                directory.mkdir(parents=True)
                (directory / "libsame.so").write_bytes(abi.encode())
            apk_path = root / "test.apk"
            with zipfile.ZipFile(apk_path, "w") as apk:
                for abi in MODULE.ABIS:
                    apk.writestr(f"lib/{abi}/libsame.so", abi.encode())
            report, blocked = MODULE.audit_jni_packaging(native, apk_path, "universal")
            self.assertFalse(blocked)
            self.assertIn("**PASS**", "\n".join(report))


if __name__ == "__main__":
    unittest.main()

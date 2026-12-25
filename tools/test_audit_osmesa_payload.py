#!/usr/bin/env python3
"""Unit tests for OSMesa ELF exports, SONAME aliases, and dependency closure."""
import importlib.util
import unittest
from pathlib import Path

SCRIPT = Path(__file__).with_name("audit_osmesa_payload.py")
SPEC = importlib.util.spec_from_file_location("audit_osmesa_payload", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)


class OSMesaAuditTest(unittest.TestCase):
    def test_defined_exports_exclude_undefined(self):
        output = """
  1: 0000000000001000 12 FUNC GLOBAL DEFAULT 11 OSMesaCreateContextExt
  2: 0000000000000000 0 FUNC GLOBAL DEFAULT UND OSMesaDestroyContext
"""
        self.assertEqual(MODULE.parse_defined_osmesa_exports(output), {"OSMesaCreateContextExt"})

    def test_hidden_and_local_symbols_are_not_dlsym_exports(self):
        output = """
  1: 0000000000001000 12 FUNC GLOBAL DEFAULT 11 OSMesaCreateContextExt
  2: 0000000000001000 12 FUNC GLOBAL HIDDEN 11 OSMesaMakeCurrent
  3: 0000000000001000 12 FUNC LOCAL DEFAULT 11 OSMesaDestroyContext
  4: 0000000000001000 12 FUNC WEAK PROTECTED 11 OSMesaGetProcAddress
"""
        self.assertEqual(
            MODULE.parse_defined_osmesa_exports(output),
            {"OSMesaCreateContextExt", "OSMesaGetProcAddress"},
        )

    def test_required_exports_match_pinned_glfw_osmesa_loader(self):
        self.assertIn("OSMesaCreateContextExt", MODULE.REQUIRED_SYMBOLS)
        self.assertIn("OSMesaGetDepthBuffer", MODULE.REQUIRED_SYMBOLS)
        self.assertNotIn("OSMesaCreateContext", MODULE.REQUIRED_SYMBOLS)

    def test_needed_libraries_are_deduplicated(self):
        output = "Shared library: [libc.so]\nShared library: [libfoo.so]\nShared library: [libc.so]"
        self.assertEqual(MODULE.parse_needed_libraries(output), ("libc.so", "libfoo.so"))

    def test_soname_is_parsed(self):
        self.assertEqual(MODULE.parse_soname("Library soname: [libchild.so.4]"), "libchild.so.4")
        self.assertIsNone(MODULE.parse_soname("No SONAME entry"))

    def test_dependency_index_maps_filename_and_soname(self):
        records = {
            "libchild.so": ("libchild.so.4", ("libbase.so.1",)),
            "libbase.so": ("libbase.so.1", ()),
        }
        graph, aliases, collisions = MODULE.build_dependency_index(records)
        self.assertEqual(aliases["libchild.so.4"], "libchild.so")
        self.assertEqual(aliases["libbase.so.1"], "libbase.so")
        self.assertEqual(collisions, set())
        self.assertEqual(graph["libchild.so"], ("libbase.so.1",))

    def test_dependency_closure_resolves_transitive_sonames(self):
        records = {
            "libroot.so": ("libroot.so.2", ("libchild.so.4",)),
            "libchild.so": ("libchild.so.4", ("libbase.so.1",)),
            "libbase.so": ("libbase.so.1", ()),
        }
        graph, aliases, _ = MODULE.build_dependency_index(records)
        visited, missing = MODULE.resolve_dependency_closure("libroot.so", graph, aliases)
        self.assertEqual(visited, {"libroot.so", "libchild.so", "libbase.so"})
        self.assertEqual(missing, set())

    def test_dependency_closure_reports_transitive_missing(self):
        records = {"libroot.so": ("libroot.so", ("libchild.so.9",))}
        graph, aliases, _ = MODULE.build_dependency_index(records)
        visited, missing = MODULE.resolve_dependency_closure("libroot.so", graph, aliases)
        self.assertEqual(visited, {"libroot.so"})
        self.assertEqual(missing, {"libchild.so.9"})

    def test_dependency_closure_handles_cycles_and_duplicates(self):
        records = {
            "a.so": ("liba.so.1", ("libb.so.1", "libb.so.1")),
            "b.so": ("libb.so.1", ("liba.so.1",)),
        }
        graph, aliases, collisions = MODULE.build_dependency_index(records)
        visited, missing = MODULE.resolve_dependency_closure("liba.so.1", graph, aliases)
        self.assertEqual(visited, {"a.so", "b.so"})
        self.assertEqual(missing, set())
        self.assertEqual(collisions, set())

    def test_soname_collision_is_reported(self):
        records = {
            "first.so": ("libshared.so.1", ()),
            "second.so": ("libshared.so.1", ()),
        }
        _, _, collisions = MODULE.build_dependency_index(records)
        self.assertEqual(collisions, {"libshared.so.1"})

    def test_dependency_closure_is_abi_local(self):
        _, missing = MODULE.resolve_dependency_closure("root.so", {"root.so": ("libotherabi.so",)})
        self.assertEqual(missing, {"libotherabi.so"})

    def test_android_system_dependencies_are_not_reported_missing(self):
        _, missing = MODULE.resolve_dependency_closure(
            "root.so", {"root.so": ("libc.so", "libEGL.so")})
        self.assertEqual(missing, set())

    def test_unversioned_and_versioned_sonames(self):
        self.assertTrue(MODULE.is_osmesa_shared_object("lib/arm64-v8a/libOSMesa.so", "arm64-v8a"))
        self.assertTrue(MODULE.is_osmesa_shared_object("lib/arm64-v8a/libOSMesa.so.8", "arm64-v8a"))
        self.assertTrue(MODULE.is_osmesa_shared_object("lib/x86_64/libOSMesa.so.6.2", "x86_64"))

    def test_rejects_wrong_abi_and_other_libraries(self):
        self.assertFalse(MODULE.is_osmesa_shared_object("lib/x86/libOSMesa.so.8", "arm64-v8a"))
        self.assertFalse(MODULE.is_osmesa_shared_object("lib/arm64-v8a/libEGL.so", "arm64-v8a"))


if __name__ == "__main__":
    unittest.main()

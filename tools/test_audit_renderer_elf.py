#!/usr/bin/env python3
"""Unit tests for JNI ELF identity and dependency closure audit."""
import importlib.util
import unittest
from pathlib import Path

SCRIPT = Path(__file__).with_name("audit_renderer_elf.py")
SPEC = importlib.util.spec_from_file_location("audit_renderer_elf", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)


class RendererElfAuditTest(unittest.TestCase):
    def test_abi_machine_mapping_covers_four_android_abis(self):
        self.assertEqual(MODULE.ABI_ELF["arm64-v8a"], ("ELF64", "AArch64"))
        self.assertEqual(MODULE.ABI_ELF["armeabi-v7a"], ("ELF32", "ARM"))
        self.assertEqual(MODULE.ABI_ELF["x86"], ("ELF32", "Intel 80386"))
        self.assertEqual(MODULE.ABI_ELF["x86_64"], ("ELF64", "Advanced Micro Devices X86-64"))

    def test_parse_elf_identity(self):
        output = "  Class:                             ELF64\n  Machine:                           AArch64\n"
        self.assertEqual(MODULE.parse_elf_identity(output), ("ELF64", "AArch64"))

    def test_parse_needed_deduplicates(self):
        output = "Shared library: [libc.so]\nShared library: [libfoo.so]\nShared library: [libc.so]"
        self.assertEqual(MODULE.parse_needed(output), ("libc.so", "libfoo.so"))

    def test_soname_alias_and_transitive_closure(self):
        records = {
            "root.so": ("libroot.so.2", ("libchild.so.4",)),
            "child.so": ("libchild.so.4", ("libbase.so.1",)),
            "base.so": ("libbase.so.1", ()),
        }
        graph, aliases, collisions = MODULE.build_index(records)
        self.assertFalse(collisions)
        self.assertEqual(MODULE.resolve_closure("root.so", graph, aliases), set())

    def test_missing_transitive_dependency_is_reported(self):
        records = {"root.so": ("root.so", ("libmissing.so.7",))}
        graph, aliases, _ = MODULE.build_index(records)
        self.assertEqual(MODULE.resolve_closure("root.so", graph, aliases), {"libmissing.so.7"})

    def test_cycles_are_valid(self):
        records = {"a.so": ("a.so", ("b.so",)), "b.so": ("b.so", ("a.so",))}
        graph, aliases, collisions = MODULE.build_index(records)
        self.assertFalse(collisions)
        self.assertEqual(MODULE.resolve_closure("a.so", graph, aliases), set())

    def test_duplicate_soname_is_rejected(self):
        records = {"one.so": ("libsame.so.1", ()), "two.so": ("libsame.so.1", ())}
        _, _, collisions = MODULE.build_index(records)
        self.assertEqual(collisions, {"libsame.so.1"})

    def test_system_libraries_are_allowed(self):
        records = {"root.so": ("root.so", ("libc.so", "libEGL.so"))}
        graph, aliases, _ = MODULE.build_index(records)
        self.assertEqual(MODULE.resolve_closure("root.so", graph, aliases), set())


if __name__ == "__main__":
    unittest.main()

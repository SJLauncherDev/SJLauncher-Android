# SJHE Resource Integration — Module 07

## Scope

`libsjhe_resource.so` provides a versioned C ABI for validating resource
identifiers, safe relative paths and descriptor metadata, plus a bounded,
thread-safe in-memory descriptor registry.

## Implemented contract

- ABI version 1; descriptor schema version 1.
- Resource IDs are lowercase ASCII letters, digits, underscore, dash and dot;
  IDs cannot begin with a dot.
- Paths must be relative, use forward slashes, contain no empty, `.` or
  `..` segments, and contain no control characters, backslashes or colon.
- Descriptor types: asset, registry and metadata.
- Registry capacity: 256 descriptors; duplicate IDs are rejected.
- Registry operations are protected by a mutex.

## Explicit limitations

This module does not open files, extract ZIP archives, parse JSON, inspect
resource contents, access Android AssetManager, or implement a disk cache.
The descriptor registry is metadata-only and in-memory. Callers must not treat
successful path validation as proof that a file exists or is authorized.
Existing Java-side resource validation remains authoritative until a shared
schema and parity tests justify migration. No existing launch path is changed.

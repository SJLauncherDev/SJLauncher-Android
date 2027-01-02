# SJHE Resource & Registry Engine

## Scope

This stage adds read-only access to the installed Horizon resource JSON files.
It does not download, extract, modify, or authenticate resource archives and it
does not enable native launch.

## Inputs

The caller supplies the installed resource directory to
`SJHEUnifiedCore.Resolution.getSharedEngineServices(File resourceRoot)`.
The service reads only these files from that directory:

- `registries.json` — registry and entry lookup.
- `attributes.json` — resource attribute lookup.

The resource installer remains responsible for placing these files in the
installed resource directory. The engine does not assume a particular version
directory; the caller must pass the correct installed directory for the
resolved game version.

## API

- `lookup(registryId, entryId)` returns the matching JSON node.
- `lookupAttribute(attributeId)` returns the matching JSON node.
- Namespaced registry and entry identifiers are validated before lookup.
- Both id-keyed JSON objects and objects/arrays carrying an `id` field are
  supported by the generic read-only lookup.
- Parsed JSON documents are cached for subsequent lookups by the service
  instance.

## Safety boundaries

- The service is read-only.
- It rejects missing resource roots, missing files, non-regular files,
  root/file paths resolving outside the supplied directory, malformed JSON,
  and JSON files larger than 8 MiB.
- Recursive traversal is bounded by a maximum depth of 64 and 100,000 visited
  JSON nodes.
- Missing identifiers return `NOT_FOUND`; malformed identifiers return
  `INVALID_ID`.
- A missing resource directory returns `RESOURCE_UNAVAILABLE`.
- A malformed or oversized document returns `INVALID_DATA`.

## Current limitations

The generic JSON lookup has been covered with unit-test fixtures, but the
actual `horizon-resources.zip` JSON schema has not yet been validated against
these lookup rules in an Android runtime test. This stage therefore does not
claim full Horizon registry compatibility.

Gameplay, world, renderer, and network services remain fail-closed. Native
launch remains disabled.

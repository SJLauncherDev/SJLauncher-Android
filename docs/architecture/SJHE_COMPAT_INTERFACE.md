# SJHE Compatibility Bridge — Module 08

## Scope

`libsjhe_compat.so` provides a stable C ABI for exact-version compatibility
profile resolution. It is the boundary where future version-specific adapters
can translate between stable SJHE contracts and game-version-specific data.

## Registered compatibility slots

- Minecraft version 26.3 — `sjhe-compat-26.3`
- Minecraft version 26.4 — `sjhe-compat-26.4`
- Minecraft version 26.4.1 — `sjhe-compat-26.4.1`

Resolution is exact. Unsupported versions are rejected; there is no fallback
to a nearby version. The returned profile has contract revision 1 and flags 0.

## Important implementation status

These are compatibility descriptors/slots, not functional adapters. They do
not parse game data, translate APIs, patch classes, load JVM code, attach to a
game process or provide gameplay compatibility. The runtime module's current
version table is still independent; wiring it to this bridge must be a
separate change with parity tests.

## Validation requirements before an adapter is functional

Each version adapter needs verified input/output fixtures, resource schema
compatibility checks, runtime integration tests and explicit behavior for
unsupported data. A registered version string alone is not evidence of
compatibility.

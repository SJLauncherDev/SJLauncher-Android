# SJHE Minecraft 26.3 compatibility baseline

## Verified source reference

- Source project: Starling
- Exact tag: `v0.9.0`
- Commit: `ff303502a4f7982551a0e0d3622d9268efe9e829`
- Tag license: MIT (see the exact tag's `LICENSE`)
- Protocol source: `crates/horizon-protocol/src/adapter/v26_2.rs`
- That source explicitly identifies the pinned protocol as **777 (26.3)**.
- The `v26_2` adapter is a translation layer for protocol 776 (26.2) against pinned 777 (26.3); it must not be mistaken for the 26.3 current-version protocol implementation.

## SJHE implementation status

This change implements only exact protocol identification for 26.3:

- Protocol 777 -> `COMPATIBLE` (exact protocol identity recognized).
- Other protocol numbers -> `UNKNOWN` (no verified translation is registered).
- The adapter maturity is `COMPATIBILITY_IN_DEVELOPMENT`.

This does **not** claim that packet parsing, login/configuration/play sessions, registry remapping, world loading, gameplay, rendering, or Android runtime execution are complete. Those require separate implementations and tests.

## Attribution and scope

The protocol number and version relationship were verified against Starling v0.9.0. No Starling implementation code or game assets are copied by this baseline. Any later reuse of MIT-licensed source must retain its required copyright and license notice and be reviewed file-by-file.

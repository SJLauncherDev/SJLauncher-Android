# SJHE Module 42 — Chunk Dirty Propagation & Neighbor Rebuild Tracking

## Purpose
Connect voxel edits to Module 41's rebuild scheduler and Module 40's boundary visibility rules without coupling the tracker to Minecraft block-state decoding.

## API
- `sjhe_chunk_dirty_tracker_mark_section(key, priority, &revision)` increments the section's monotonic revision, invalidates its cached mesh, and queues the new revision.
- `sjhe_chunk_dirty_tracker_mark_block_edit(...)` always dirties the owner section. At local coordinate 0 or 15 it also dirties the matching adjacent section on that axis.
- The six neighbor section keys are opaque world-layer identifiers; this module does not encode coordinates into keys.
- `get` reports the latest revision and accumulated SELF / NEIGHBOR flags.
- `clear` cancels tracked pending requests and invalidates tracked cached meshes. Call at world teardown, not during normal edits.

## Failure behavior
- Tracker capacity is bounded at 256.
- Scheduler errors are returned; requests are never silently dropped.
- Boundary propagation is sequential. If a later neighbor enqueue fails, `marked_count_out` reports the accepted prefix so the caller can retry propagation.
- Revision overflow is reported instead of wrapping.
- A missing cache entry is normal; invalidation is best-effort.

## Integration boundary
The world/block update layer supplies the owner key, local voxel coordinates, six adjacent section keys, and priority. A boundary edit marks both sides dirty so Module 40's neighbor face masks are regenerated. Module 41 carries the revision to the mesh worker; the publishing stage must still compare it with the tracker's current revision before caching or uploading.

No Starling or Diamond code is copied into this module. Upstream-inspired integration remains subject to per-file license verification.

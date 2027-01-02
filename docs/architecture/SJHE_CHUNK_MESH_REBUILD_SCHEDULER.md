# SJHE Module 41 — Chunk Mesh Rebuild Scheduler

## Purpose
Schedule only chunk sections whose source data changed. This is a thread-safe CPU-side queue; it does not build meshes, upload GPU buffers, or create worker threads.

## API and scheduling
- `enqueue(section_key, revision, priority)` adds or updates a dirty section.
- `pop(&request)` returns the next request; `cancel(section_key)` removes pending work.
- `clear()` and `count()` support lifecycle and inspection.
- Capacity is bounded at 256. Requests are deduplicated by section key.
- Priority order is urgent, high, normal, background; equal priorities are FIFO.
- Re-enqueue replaces revision and priority and moves the request to the tail.
- Full queues return `SJHE_MESH_REBUILD_FULL`; no pending item is silently dropped.
- Queue operations use a mutex. Mesh building must happen after pop, outside the lock.

## Integration boundary
The world update layer marks a section dirty after voxel data changes. It must also enqueue adjacent sections affected by boundary edits. After a mesh build, the caller compares the request revision with the current section revision before publishing; stale results must be discarded or rescheduled.

The existing greedy mesher and mesh-cache APIs remain unchanged. This module does not decode block states or perform meshing/GPU work.

## Validation
The native test target covers priority order, FIFO ties, deduplication, revision updates, cancellation, invalid arguments, empty queue, and capacity.

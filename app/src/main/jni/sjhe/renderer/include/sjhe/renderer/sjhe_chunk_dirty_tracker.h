#ifndef SJHE_CHUNK_DIRTY_TRACKER_H
#define SJHE_CHUNK_DIRTY_TRACKER_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_chunk_mesh_rebuild_scheduler.h"
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_CHUNK_DIRTY_TRACKER_CAPACITY 256u
typedef enum sjhe_chunk_dirty_status {
 SJHE_CHUNK_DIRTY_OK=0,
 SJHE_CHUNK_DIRTY_INVALID_ARGUMENT=1,
 SJHE_CHUNK_DIRTY_FULL=2,
 SJHE_CHUNK_DIRTY_SCHEDULER_ERROR=3,
 SJHE_CHUNK_DIRTY_NOT_FOUND=4,
 SJHE_CHUNK_DIRTY_REVISION_EXHAUSTED=5
} sjhe_chunk_dirty_status;
typedef enum sjhe_chunk_dirty_flags {
 SJHE_CHUNK_DIRTY_SELF=1u,
 SJHE_CHUNK_DIRTY_NEIGHBOR=2u
} sjhe_chunk_dirty_flags;
/* Keys are opaque section identifiers supplied by the world layer. */
typedef struct sjhe_chunk_dirty_neighbors {
 uint32_t struct_size;
 uint64_t negative_x,positive_x,negative_y,positive_y,negative_z,positive_z;
} sjhe_chunk_dirty_neighbors;
typedef struct sjhe_chunk_dirty_info {
 uint32_t struct_size;
 uint64_t section_key;
 uint64_t revision;
 uint32_t dirty_flags;
} sjhe_chunk_dirty_info;
/* Marks one section dirty, invalidates its cached mesh and queues its revision. */
SJHE_RENDERER_API sjhe_chunk_dirty_status sjhe_chunk_dirty_tracker_mark_section(uint64_t section_key,uint32_t priority,uint64_t* revision_out);
/* Marks the owner and any sections touching an edited boundary voxel. A nonzero
 * marked_count_out reports how many distinct sections were accepted if a later
 * neighbor enqueue fails; callers may retry the edit to finish propagation. */
SJHE_RENDERER_API sjhe_chunk_dirty_status sjhe_chunk_dirty_tracker_mark_block_edit(uint64_t section_key,uint32_t local_x,uint32_t local_y,uint32_t local_z,const sjhe_chunk_dirty_neighbors* neighbors,uint32_t priority,uint32_t* marked_count_out);
SJHE_RENDERER_API sjhe_chunk_dirty_status sjhe_chunk_dirty_tracker_get(uint64_t section_key,sjhe_chunk_dirty_info* info);
SJHE_RENDERER_API void sjhe_chunk_dirty_tracker_clear(void);
SJHE_RENDERER_API uint32_t sjhe_chunk_dirty_tracker_count(void);
#ifdef __cplusplus
}
#endif
#endif

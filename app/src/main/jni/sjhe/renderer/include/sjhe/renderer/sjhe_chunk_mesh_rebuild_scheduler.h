#ifndef SJHE_CHUNK_MESH_REBUILD_SCHEDULER_H
#define SJHE_CHUNK_MESH_REBUILD_SCHEDULER_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_chunk_mesh.h"
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_CHUNK_MESH_REBUILD_QUEUE_CAPACITY 256u
typedef enum sjhe_chunk_mesh_rebuild_priority {
 SJHE_MESH_REBUILD_BACKGROUND=0, SJHE_MESH_REBUILD_NORMAL=1,
 SJHE_MESH_REBUILD_HIGH=2, SJHE_MESH_REBUILD_URGENT=3
} sjhe_chunk_mesh_rebuild_priority;
typedef enum sjhe_chunk_mesh_rebuild_status {
 SJHE_MESH_REBUILD_OK=0, SJHE_MESH_REBUILD_INVALID_ARGUMENT=1,
 SJHE_MESH_REBUILD_EMPTY=2, SJHE_MESH_REBUILD_FULL=3,
 SJHE_MESH_REBUILD_NOT_FOUND=4
} sjhe_chunk_mesh_rebuild_status;
typedef struct sjhe_chunk_mesh_rebuild_request {
 uint32_t struct_size; uint64_t section_key; uint64_t revision; uint32_t priority;
} sjhe_chunk_mesh_rebuild_request;
/* Thread-safe; deduplicates by section key. Re-enqueue updates revision/priority
 * and moves the item to the tail of that priority. Higher priority first, FIFO ties. */
SJHE_RENDERER_API sjhe_chunk_mesh_rebuild_status sjhe_chunk_mesh_rebuild_scheduler_enqueue(uint64_t section_key,uint64_t revision,uint32_t priority);
SJHE_RENDERER_API sjhe_chunk_mesh_rebuild_status sjhe_chunk_mesh_rebuild_scheduler_pop(sjhe_chunk_mesh_rebuild_request* output);
SJHE_RENDERER_API sjhe_chunk_mesh_rebuild_status sjhe_chunk_mesh_rebuild_scheduler_cancel(uint64_t section_key);
SJHE_RENDERER_API void sjhe_chunk_mesh_rebuild_scheduler_clear(void);
SJHE_RENDERER_API uint32_t sjhe_chunk_mesh_rebuild_scheduler_count(void);
#ifdef __cplusplus
}
#endif
#endif

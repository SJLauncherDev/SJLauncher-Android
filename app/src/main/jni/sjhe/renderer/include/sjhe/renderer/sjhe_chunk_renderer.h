#ifndef SJHE_CHUNK_RENDERER_H
#define SJHE_CHUNK_RENDERER_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_frustum.h"
#include "sjhe/renderer/sjhe_render_queue.h"
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_CHUNK_SECTION_CAPACITY 512u
typedef struct sjhe_chunk_section { uint32_t struct_size; uint64_t section_key; sjhe_aabb bounds; uint32_t mesh_id; uint32_t material_id; uint32_t program_id; float model_matrix[16]; } sjhe_chunk_section;
typedef enum sjhe_chunk_status { SJHE_CHUNK_OK=0,SJHE_CHUNK_INVALID_ARGUMENT=1,SJHE_CHUNK_FULL=2,SJHE_CHUNK_NOT_FOUND=3 } sjhe_chunk_status;
SJHE_RENDERER_API void sjhe_chunk_renderer_clear(void);
SJHE_RENDERER_API uint32_t sjhe_chunk_renderer_count(void);
SJHE_RENDERER_API sjhe_chunk_status sjhe_chunk_renderer_register(const sjhe_chunk_section* section);
SJHE_RENDERER_API sjhe_chunk_status sjhe_chunk_renderer_remove(uint64_t section_key);
SJHE_RENDERER_API sjhe_chunk_status sjhe_chunk_renderer_submit_visible(const sjhe_frustum* frustum,uint32_t* visible_count);
#ifdef __cplusplus
}
#endif
#endif

#ifndef SJHE_CHUNK_MESH_CACHE_H
#define SJHE_CHUNK_MESH_CACHE_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_chunk_mesh.h"
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_CHUNK_MESH_CACHE_CAPACITY 256u
typedef enum sjhe_mesh_cache_status { SJHE_MESH_CACHE_OK=0,SJHE_MESH_CACHE_INVALID_ARGUMENT=1,SJHE_MESH_CACHE_NOT_FOUND=2,SJHE_MESH_CACHE_BUFFER_TOO_SMALL=3,SJHE_MESH_CACHE_FULL=4 } sjhe_mesh_cache_status;
typedef struct sjhe_chunk_mesh_cache_info { uint32_t struct_size; uint64_t section_key; uint64_t revision; uint32_t vertex_count; uint32_t index_count; } sjhe_chunk_mesh_cache_info;
SJHE_RENDERER_API void sjhe_chunk_mesh_cache_clear(void);
SJHE_RENDERER_API uint32_t sjhe_chunk_mesh_cache_count(void);
SJHE_RENDERER_API sjhe_mesh_cache_status sjhe_chunk_mesh_cache_store(uint64_t section_key,uint64_t revision,const float* positions_xyz,uint32_t vertex_count,const uint16_t* indices,uint32_t index_count);
SJHE_RENDERER_API sjhe_mesh_cache_status sjhe_chunk_mesh_cache_copy(uint64_t section_key,uint64_t revision,float* positions_xyz,uint32_t vertex_capacity,uint16_t* indices,uint32_t index_capacity,sjhe_chunk_mesh_cache_info* info);
SJHE_RENDERER_API sjhe_mesh_cache_status sjhe_chunk_mesh_cache_invalidate(uint64_t section_key);
#ifdef __cplusplus
}
#endif
#endif

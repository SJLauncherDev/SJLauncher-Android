#ifndef SJHE_CHUNK_MESH_H
#define SJHE_CHUNK_MESH_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_frustum.h"
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_CHUNK_MESH_EDGE 16u
#define SJHE_CHUNK_MESH_BLOCKS 4096u
#define SJHE_CHUNK_MESH_MAX_VERTICES 49152u
#define SJHE_CHUNK_MESH_MAX_INDICES 73728u
/* Each neighbor mask is face-oriented: mask[u + 16*v], where u/v follow
 * the corresponding face basis used by the greedy mesher. Nonzero means solid. */
typedef struct sjhe_chunk_mesh_neighbors {
 uint32_t struct_size;
 const uint8_t* negative_x;
 const uint8_t* positive_x;
 const uint8_t* negative_y;
 const uint8_t* positive_y;
 const uint8_t* negative_z;
 const uint8_t* positive_z;
} sjhe_chunk_mesh_neighbors;
typedef struct sjhe_chunk_mesh { uint32_t struct_size; uint32_t vertex_count; uint32_t index_count; float* positions_xyz; uint16_t* indices; } sjhe_chunk_mesh;
typedef enum sjhe_mesh_build_status { SJHE_MESH_BUILD_OK=0, SJHE_MESH_BUILD_INVALID_ARGUMENT=1, SJHE_MESH_BUILD_BUFFER_TOO_SMALL=2, SJHE_MESH_BUILD_CAPACITY_EXCEEDED=3 } sjhe_mesh_build_status;
SJHE_RENDERER_API sjhe_mesh_build_status sjhe_chunk_mesh_build_greedy_with_neighbors(const uint8_t* occupancy,uint32_t occupancy_count,const sjhe_chunk_mesh_neighbors* neighbors,sjhe_chunk_mesh* output,uint32_t vertex_capacity,uint32_t index_capacity,uint32_t* required_vertices,uint32_t* required_indices);
SJHE_RENDERER_API sjhe_mesh_build_status sjhe_chunk_mesh_build_greedy(const uint8_t* occupancy,uint32_t occupancy_count,sjhe_chunk_mesh* output,uint32_t vertex_capacity,uint32_t index_capacity,uint32_t* required_vertices,uint32_t* required_indices);
SJHE_RENDERER_API sjhe_mesh_build_status sjhe_chunk_mesh_build(const uint8_t* occupancy,uint32_t occupancy_count,sjhe_chunk_mesh* output,uint32_t vertex_capacity,uint32_t index_capacity,uint32_t* required_vertices,uint32_t* required_indices);
#ifdef __cplusplus
}
#endif
#endif

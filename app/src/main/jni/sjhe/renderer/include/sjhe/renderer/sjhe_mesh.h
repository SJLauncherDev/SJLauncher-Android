#ifndef SJHE_MESH_H
#define SJHE_MESH_H

#include <stdint.h>
#include "sjhe/renderer/sjhe_egl.h"

#ifdef __cplusplus
extern "C" {
#endif

typedef enum sjhe_mesh_status {
    SJHE_MESH_OK = 0,
    SJHE_MESH_INVALID_ARGUMENT = 1,
    SJHE_MESH_INVALID_LAYOUT = 2,
    SJHE_MESH_INVALID_INDEX = 3,
    SJHE_MESH_UNSUPPORTED = 4
} sjhe_mesh_status;

typedef enum sjhe_mesh_scalar_type {
    SJHE_MESH_FLOAT32 = 1,
    SJHE_MESH_UINT8 = 2,
    SJHE_MESH_INT8 = 3,
    SJHE_MESH_UINT16 = 4,
    SJHE_MESH_INT16 = 5
} sjhe_mesh_scalar_type;

typedef struct sjhe_vertex_attribute {
    uint32_t location;
    uint32_t components;
    sjhe_mesh_scalar_type scalar_type;
    uint32_t normalized;
    uint32_t offset_bytes;
} sjhe_vertex_attribute;

typedef struct sjhe_mesh_view {
    uint32_t struct_size;
    const void* vertex_data;
    uint32_t vertex_count;
    uint32_t vertex_stride_bytes;
    const uint16_t* indices;
    uint32_t index_count;
    const sjhe_vertex_attribute* attributes;
    uint32_t attribute_count;
} sjhe_mesh_view;

/* Validates vertex memory bounds, attribute layout, and optional 16-bit indices. */
SJHE_RENDERER_API sjhe_mesh_status sjhe_mesh_validate(const sjhe_mesh_view* mesh);

/* Applies a validated interleaved vertex layout to an existing tracked array buffer. */
SJHE_RENDERER_API sjhe_egl_status sjhe_mesh_bind_vertex_layout(
        uint32_t array_buffer_id, uint32_t vertex_stride_bytes,
        const sjhe_vertex_attribute* attributes, uint32_t attribute_count);

/* Binds an existing tracked element buffer and submits 16-bit indexed triangles/lines/etc. */
SJHE_RENDERER_API sjhe_egl_status sjhe_mesh_draw_indexed(
        uint32_t element_buffer_id, uint32_t primitive_mode,
        uint32_t index_count, uintptr_t index_offset_bytes);

#ifdef __cplusplus
}
#endif
#endif

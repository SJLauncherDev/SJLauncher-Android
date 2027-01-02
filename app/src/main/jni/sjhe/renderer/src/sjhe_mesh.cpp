#include "sjhe/renderer/sjhe_mesh.h"

#include <limits>
#include <unordered_set>

namespace {
uint32_t scalar_size(sjhe_mesh_scalar_type type) {
    switch (type) {
        case SJHE_MESH_FLOAT32: return 4u;
        case SJHE_MESH_UINT8:
        case SJHE_MESH_INT8: return 1u;
        case SJHE_MESH_UINT16:
        case SJHE_MESH_INT16: return 2u;
        default: return 0u;
    }
}
uint32_t gl_scalar_type(sjhe_mesh_scalar_type type) {
    switch (type) {
        case SJHE_MESH_FLOAT32: return 0x1406u; // GL_FLOAT
        case SJHE_MESH_UINT8: return 0x1401u; // GL_UNSIGNED_BYTE
        case SJHE_MESH_INT8: return 0x1400u; // GL_BYTE
        case SJHE_MESH_UINT16: return 0x1403u; // GL_UNSIGNED_SHORT
        case SJHE_MESH_INT16: return 0x1402u; // GL_SHORT
        default: return 0u;
    }
}
sjhe_mesh_status validate_layout(uint32_t stride, const sjhe_vertex_attribute* attrs,
        uint32_t count) {
    if (stride == 0u || attrs == nullptr || count == 0u || count > 16u)
        return SJHE_MESH_INVALID_ARGUMENT;
    std::unordered_set<uint32_t> locations;
    for (uint32_t i = 0; i < count; ++i) {
        const sjhe_vertex_attribute& attr = attrs[i];
        const uint32_t size = scalar_size(attr.scalar_type);
        if (size == 0u || attr.components == 0u || attr.components > 4u ||
            attr.normalized > 1u || !locations.insert(attr.location).second)
            return SJHE_MESH_INVALID_LAYOUT;
        const uint64_t end = static_cast<uint64_t>(attr.offset_bytes) +
                static_cast<uint64_t>(size) * attr.components;
        if (end > stride) return SJHE_MESH_INVALID_LAYOUT;
    }
    return SJHE_MESH_OK;
}
}

extern "C" {

sjhe_mesh_status sjhe_mesh_validate(const sjhe_mesh_view* mesh) {
    if (!mesh || mesh->struct_size != sizeof(sjhe_mesh_view) ||
        !mesh->vertex_data || mesh->vertex_count == 0u ||
        mesh->vertex_stride_bytes == 0u || mesh->attribute_count == 0u ||
        mesh->index_count == 0u || !mesh->indices ||
        static_cast<uint64_t>(mesh->vertex_count) * mesh->vertex_stride_bytes >
                static_cast<uint64_t>(std::numeric_limits<uint32_t>::max()))
        return SJHE_MESH_INVALID_ARGUMENT;
    const sjhe_mesh_status layout = validate_layout(
            mesh->vertex_stride_bytes, mesh->attributes, mesh->attribute_count);
    if (layout != SJHE_MESH_OK) return layout;
    for (uint32_t i = 0; i < mesh->index_count; ++i)
        if (mesh->indices[i] >= mesh->vertex_count) return SJHE_MESH_INVALID_INDEX;
    return SJHE_MESH_OK;
}

sjhe_egl_status sjhe_mesh_bind_vertex_layout(uint32_t buffer_id, uint32_t stride,
        const sjhe_vertex_attribute* attrs, uint32_t count) {
    if (buffer_id == 0u) return SJHE_EGL_INVALID_ARGUMENT;
    if (validate_layout(stride, attrs, count) != SJHE_MESH_OK)
        return SJHE_EGL_INVALID_ARGUMENT;
    sjhe_egl_status status = sjhe_gles_bind_array_buffer(buffer_id);
    if (status != SJHE_EGL_OK) return status;
    for (uint32_t i = 0; i < count; ++i) {
        const sjhe_vertex_attribute& attr = attrs[i];
        status = sjhe_gles_set_vertex_attribute(attr.location, attr.components,
                gl_scalar_type(attr.scalar_type), attr.normalized, stride,
                static_cast<uintptr_t>(attr.offset_bytes));
        if (status != SJHE_EGL_OK) return status;
    }
    return SJHE_EGL_OK;
}

sjhe_egl_status sjhe_mesh_draw_indexed(uint32_t element_buffer_id,
        uint32_t primitive_mode, uint32_t index_count, uintptr_t index_offset) {
    if (element_buffer_id == 0u || index_count == 0u ||
        index_count > static_cast<uint32_t>(std::numeric_limits<int32_t>::max()) ||
        index_offset % sizeof(uint16_t) != 0u)
        return SJHE_EGL_INVALID_ARGUMENT;
    sjhe_egl_status status = sjhe_gles_bind_element_buffer(element_buffer_id);
    if (status != SJHE_EGL_OK) return status;
    return sjhe_gles_draw_elements(primitive_mode, index_count, 0x1403u, index_offset);
}

}

#include "sjhe/renderer/sjhe_mesh.h"
#include <cstdio>
#include <cstdint>

namespace {
int failures = 0;
#define CHECK(expr) do { if (!(expr)) { \
    std::fprintf(stderr, "FAIL %s:%d: %s\\n", __FILE__, __LINE__, #expr); \
    ++failures; \
} } while (0)

void test_valid_mesh() {
    const float vertices[] = {
        0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f,
        1.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f,
        0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 1.0f
    };
    const uint16_t indices[] = {0u, 1u, 2u};
    const sjhe_vertex_attribute attributes[] = {
        {0u, 3u, SJHE_MESH_FLOAT32, 0u, 0u},
        {1u, 3u, SJHE_MESH_FLOAT32, 0u, 12u}
    };
    sjhe_mesh_view mesh{};
    mesh.struct_size = sizeof(mesh);
    mesh.vertex_data = vertices;
    mesh.vertex_count = 3u;
    mesh.vertex_stride_bytes = 24u;
    mesh.indices = indices;
    mesh.index_count = 3u;
    mesh.attributes = attributes;
    mesh.attribute_count = 2u;
    CHECK(sjhe_mesh_validate(&mesh) == SJHE_MESH_OK);
    mesh.indices = nullptr;
    CHECK(sjhe_mesh_validate(&mesh) == SJHE_MESH_INVALID_ARGUMENT);
}

void test_invalid_layouts_and_indices() {
    const uint8_t vertices[32]{};
    const uint16_t indices[] = {0u, 1u, 4u};
    sjhe_vertex_attribute attributes[] = {
        {0u, 3u, SJHE_MESH_FLOAT32, 0u, 0u},
        {1u, 2u, SJHE_MESH_UINT8, 1u, 12u}
    };
    sjhe_mesh_view mesh{};
    mesh.struct_size = sizeof(mesh);
    mesh.vertex_data = vertices;
    mesh.vertex_count = 3u;
    mesh.vertex_stride_bytes = 16u;
    mesh.indices = indices;
    mesh.index_count = 3u;
    mesh.attributes = attributes;
    mesh.attribute_count = 2u;
    CHECK(sjhe_mesh_validate(&mesh) == SJHE_MESH_INVALID_INDEX);
    indices[2]; // Keep index data immutable in subsequent cases.
    attributes[1].offset_bytes = 15u;
    CHECK(sjhe_mesh_validate(&mesh) == SJHE_MESH_INVALID_LAYOUT);
    attributes[1].offset_bytes = 12u;
    attributes[1].location = 0u;
    CHECK(sjhe_mesh_validate(&mesh) == SJHE_MESH_INVALID_LAYOUT);
    attributes[1].location = 1u;
    attributes[1].scalar_type = static_cast<sjhe_mesh_scalar_type>(99);
    CHECK(sjhe_mesh_validate(&mesh) == SJHE_MESH_INVALID_LAYOUT);
}

void test_gles_contract() {
    const sjhe_vertex_attribute attributes[] = {
        {0u, 3u, SJHE_MESH_FLOAT32, 0u, 0u}
    };
    CHECK(sjhe_mesh_bind_vertex_layout(0u, 12u, attributes, 1u) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_mesh_bind_vertex_layout(1u, 12u, attributes, 1u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_mesh_draw_indexed(0u, 0x0004u, 3u, 0u) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_mesh_draw_indexed(1u, 0x0004u, 3u, 0u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_mesh_draw_indexed(1u, 0x0004u, 3u, 1u) == SJHE_EGL_INVALID_ARGUMENT);
}
}

int main() {
    test_valid_mesh();
    test_invalid_layouts_and_indices();
    test_gles_contract();
    if (failures != 0) {
        std::fprintf(stderr, "SJHE mesh tests: %d failure(s)\\n", failures);
        return 1;
    }
    std::puts("SJHE mesh tests: all checks passed");
    return 0;
}

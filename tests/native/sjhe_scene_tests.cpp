#include "sjhe/renderer/sjhe_scene.h"
#include <cmath>
#include <cstdio>

namespace {
int failures = 0;
#define CHECK(expr) do { if (!(expr)) { \
    std::fprintf(stderr, "FAIL %s:%d: %s\\n", __FILE__, __LINE__, #expr); \
    ++failures; \
} } while (0)

bool near(float a, float b) { return std::fabs(a - b) < 1.0e-4f; }

void test_camera() {
    sjhe_camera camera{};
    camera.struct_size = sizeof(camera);
    camera.eye[2] = 3.0f;
    camera.target[0] = camera.target[1] = camera.target[2] = 0.0f;
    camera.up[1] = 1.0f;
    camera.vertical_fov_radians = 1.0f;
    camera.aspect_ratio = 16.0f / 9.0f;
    camera.near_plane = 0.1f;
    camera.far_plane = 100.0f;
    float view[16]{}, projection[16]{}, view_projection[16]{};
    CHECK(sjhe_camera_build_matrices(&camera, view, projection, view_projection) == SJHE_TRANSFORM_OK);
    CHECK(near(view[14], -3.0f));
    CHECK(projection[0] > 0.0f && projection[5] > 0.0f);
    float expected[16]{};
    CHECK(sjhe_mat4_multiply(projection, view, expected) == SJHE_TRANSFORM_OK);
    for (int i = 0; i < 16; ++i) CHECK(near(expected[i], view_projection[i]));
    camera.aspect_ratio = 0.0f;
    CHECK(sjhe_camera_build_matrices(&camera, view, projection, view_projection) == SJHE_TRANSFORM_INVALID_ARGUMENT);
    camera.aspect_ratio = 1.0f;
    camera.target[2] = 3.0f;
    CHECK(sjhe_camera_build_matrices(&camera, view, projection, view_projection) == SJHE_TRANSFORM_DEGENERATE);
    CHECK(sjhe_camera_build_matrices(nullptr, view, projection, view_projection) == SJHE_TRANSFORM_INVALID_ARGUMENT);
}

void test_scene_object() {
    sjhe_scene_object object{};
    object.struct_size = sizeof(object);
    object.position[0] = 2.0f;
    object.position[1] = 3.0f;
    object.position[2] = 4.0f;
    object.rotation_axis[1] = 1.0f;
    object.rotation_radians = 0.0f;
    object.scale[0] = object.scale[1] = object.scale[2] = 2.0f;
    float model[16]{};
    CHECK(sjhe_scene_object_build_model(&object, model) == SJHE_TRANSFORM_OK);
    CHECK(near(model[0], 2.0f) && near(model[5], 2.0f) && near(model[10], 2.0f));
    CHECK(near(model[12], 2.0f) && near(model[13], 3.0f) && near(model[14], 4.0f));
    object.rotation_axis[1] = 0.0f;
    CHECK(sjhe_scene_object_build_model(&object, model) == SJHE_TRANSFORM_DEGENERATE);
    CHECK(sjhe_scene_object_build_model(nullptr, model) == SJHE_TRANSFORM_INVALID_ARGUMENT);
}

void test_draw_contract() {
    float matrix[16]{};
    float color[4] = {1.0f, 1.0f, 1.0f, 1.0f};
    CHECK(sjhe_mat4_identity(matrix) == SJHE_TRANSFORM_OK);
    CHECK(sjhe_scene_draw_object(0u, 0, 1, 2, matrix, matrix, color, 0x0004u, 0, 3u)
            == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_scene_draw_object(1u, 0, 1, 2, matrix, matrix, color, 0x0004u, 0, 3u)
            == SJHE_EGL_UNSUPPORTED);
    color[0] = 2.0f;
    CHECK(sjhe_scene_draw_object(1u, 0, 1, 2, matrix, matrix, color, 0x0004u, 0, 3u)
            == SJHE_EGL_INVALID_ARGUMENT);
}
}

int main() {
    test_camera();
    test_scene_object();
    test_draw_contract();
    if (failures) {
        std::fprintf(stderr, "SJHE scene tests: %d failure(s)\\n", failures);
        return 1;
    }
    std::puts("SJHE scene tests: all checks passed");
    return 0;
}

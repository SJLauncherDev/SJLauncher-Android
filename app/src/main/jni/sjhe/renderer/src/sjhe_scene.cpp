#include "sjhe/renderer/sjhe_scene.h"

#include <cmath>

namespace {
bool finite3(const float* v) {
    return v && std::isfinite(v[0]) && std::isfinite(v[1]) && std::isfinite(v[2]);
}
bool finite16(const float* v) {
    if (!v) return false;
    for (uint32_t i = 0; i < 16u; ++i) if (!std::isfinite(v[i])) return false;
    return true;
}
bool finite4(const float* v) {
    if (!v) return false;
    for (uint32_t i = 0; i < 4u; ++i) if (!std::isfinite(v[i])) return false;
    return true;
}
}

extern "C" {

sjhe_transform_status sjhe_camera_build_matrices(
        const sjhe_camera* camera, float* view, float* projection, float* view_projection) {
    if (!camera || camera->struct_size != sizeof(sjhe_camera) ||
        !finite3(camera->eye) || !finite3(camera->target) || !finite3(camera->up) ||
        !view || !projection || !view_projection) return SJHE_TRANSFORM_INVALID_ARGUMENT;

    float candidate_view[16], candidate_projection[16], candidate_view_projection[16];
    sjhe_transform_status status = sjhe_mat4_look_at(
            camera->eye, camera->target, camera->up, candidate_view);
    if (status != SJHE_TRANSFORM_OK) return status;
    status = sjhe_mat4_perspective(camera->vertical_fov_radians, camera->aspect_ratio,
            camera->near_plane, camera->far_plane, candidate_projection);
    if (status != SJHE_TRANSFORM_OK) return status;
    status = sjhe_mat4_multiply(candidate_projection, candidate_view, candidate_view_projection);
    if (status != SJHE_TRANSFORM_OK) return status;

    for (uint32_t i = 0; i < 16u; ++i) {
        view[i] = candidate_view[i];
        projection[i] = candidate_projection[i];
        view_projection[i] = candidate_view_projection[i];
    }
    return SJHE_TRANSFORM_OK;
}

sjhe_transform_status sjhe_scene_object_build_model(
        const sjhe_scene_object* object, float* model) {
    if (!object || object->struct_size != sizeof(sjhe_scene_object) ||
        !finite3(object->position) || !finite3(object->rotation_axis) ||
        !finite3(object->scale) || !std::isfinite(object->rotation_radians) || !model)
        return SJHE_TRANSFORM_INVALID_ARGUMENT;

    float translation[16], rotation[16], scale[16], rotation_scale[16], result[16];
    sjhe_transform_status status = sjhe_mat4_translation(
            object->position[0], object->position[1], object->position[2], translation);
    if (status != SJHE_TRANSFORM_OK) return status;
    status = sjhe_mat4_rotation_axis(object->rotation_radians,
            object->rotation_axis[0], object->rotation_axis[1], object->rotation_axis[2], rotation);
    if (status != SJHE_TRANSFORM_OK) return status;
    status = sjhe_mat4_scale(object->scale[0], object->scale[1], object->scale[2], scale);
    if (status != SJHE_TRANSFORM_OK) return status;
    status = sjhe_mat4_multiply(rotation, scale, rotation_scale);
    if (status != SJHE_TRANSFORM_OK) return status;
    status = sjhe_mat4_multiply(translation, rotation_scale, result);
    if (status != SJHE_TRANSFORM_OK) return status;
    for (uint32_t i = 0; i < 16u; ++i) model[i] = result[i];
    return SJHE_TRANSFORM_OK;
}

sjhe_egl_status sjhe_scene_draw_object(
        uint32_t program_id, int32_t model_uniform, int32_t view_projection_uniform,
        int32_t color_uniform, const float* model, const float* view_projection,
        const float* rgba, uint32_t primitive_mode, int32_t first_vertex,
        uint32_t vertex_count) {
    if (program_id == 0u || model_uniform < 0 || view_projection_uniform < 0 ||
        color_uniform < 0 || !finite16(model) || !finite16(view_projection) ||
        !finite4(rgba) || first_vertex < 0 || vertex_count == 0u)
        return SJHE_EGL_INVALID_ARGUMENT;
    for (uint32_t i = 0; i < 4u; ++i)
        if (rgba[i] < 0.0f || rgba[i] > 1.0f) return SJHE_EGL_INVALID_ARGUMENT;

    sjhe_egl_status status = sjhe_gles_use_program(program_id);
    if (status != SJHE_EGL_OK) return status;
    status = sjhe_gles_set_uniform_mat4(model_uniform, model, 1u);
    if (status != SJHE_EGL_OK) return status;
    status = sjhe_gles_set_uniform_mat4(view_projection_uniform, view_projection, 1u);
    if (status != SJHE_EGL_OK) return status;
    status = sjhe_gles_set_uniform_vec(color_uniform, 4u, rgba);
    if (status != SJHE_EGL_OK) return status;
    return sjhe_gles_draw_arrays(primitive_mode, first_vertex, vertex_count);
}

}

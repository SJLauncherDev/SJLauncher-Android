#ifndef SJHE_SCENE_H
#define SJHE_SCENE_H

#include <stdint.h>
#include "sjhe/renderer/sjhe_transform.h"
#include "sjhe/renderer/sjhe_egl.h"

#ifdef __cplusplus
extern "C" {
#endif

typedef struct sjhe_camera {
    uint32_t struct_size;
    float eye[3];
    float target[3];
    float up[3];
    float vertical_fov_radians;
    float aspect_ratio;
    float near_plane;
    float far_plane;
} sjhe_camera;

typedef struct sjhe_scene_object {
    uint32_t struct_size;
    float position[3];
    float rotation_axis[3];
    float rotation_radians;
    float scale[3];
} sjhe_scene_object;

/* Produces OpenGL column-major view, projection and projection*view matrices. */
SJHE_RENDERER_API sjhe_transform_status sjhe_camera_build_matrices(
        const sjhe_camera* camera, float* view16, float* projection16,
        float* view_projection16);

/* Produces T * R * S using the Module 21 matrix convention. */
SJHE_RENDERER_API sjhe_transform_status sjhe_scene_object_build_model(
        const sjhe_scene_object* object, float* model16);

/* Submits one already-buffered object inside an open SJHE GLES frame. */
SJHE_RENDERER_API sjhe_egl_status sjhe_scene_draw_object(
        uint32_t program_id, int32_t model_uniform, int32_t view_projection_uniform,
        int32_t color_uniform, const float* model16, const float* view_projection16,
        const float* rgba, uint32_t primitive_mode, int32_t first_vertex,
        uint32_t vertex_count);

#ifdef __cplusplus
}
#endif
#endif

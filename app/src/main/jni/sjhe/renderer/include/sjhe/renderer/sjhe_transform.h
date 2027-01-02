#ifndef SJHE_TRANSFORM_H
#define SJHE_TRANSFORM_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_renderer.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef enum sjhe_transform_status {
    SJHE_TRANSFORM_OK = 0,
    SJHE_TRANSFORM_INVALID_ARGUMENT = 1,
    SJHE_TRANSFORM_DEGENERATE = 2
} sjhe_transform_status;
/* Matrices use OpenGL column-major layout. Inputs and outputs contain 16 floats. */
SJHE_RENDERER_API sjhe_transform_status sjhe_mat4_identity(float* out16);
SJHE_RENDERER_API sjhe_transform_status sjhe_mat4_multiply(const float* a16, const float* b16, float* out16);
SJHE_RENDERER_API sjhe_transform_status sjhe_mat4_translation(float x, float y, float z, float* out16);
SJHE_RENDERER_API sjhe_transform_status sjhe_mat4_scale(float x, float y, float z, float* out16);
SJHE_RENDERER_API sjhe_transform_status sjhe_mat4_rotation_axis(float radians, float axis_x, float axis_y, float axis_z, float* out16);
SJHE_RENDERER_API sjhe_transform_status sjhe_mat4_perspective(float vertical_fov_radians, float aspect, float near_plane, float far_plane, float* out16);
SJHE_RENDERER_API sjhe_transform_status sjhe_mat4_look_at(const float* eye3, const float* center3, const float* up3, float* out16);
/* light_direction points from the surface toward the light; all colors are RGBA. */
SJHE_RENDERER_API sjhe_transform_status sjhe_lighting_directional(
        const float* normal3, const float* light_direction3,
        const float* ambient_rgba, const float* diffuse_rgba, float* out_rgba);
#ifdef __cplusplus
}
#endif
#endif

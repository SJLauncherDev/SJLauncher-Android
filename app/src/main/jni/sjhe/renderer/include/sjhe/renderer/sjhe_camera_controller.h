#ifndef SJHE_CAMERA_CONTROLLER_H
#define SJHE_CAMERA_CONTROLLER_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_scene.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef struct sjhe_camera_controller {
    uint32_t struct_size;
    float target[3];
    float up[3];
    float yaw_radians;
    float pitch_radians;
    float distance;
    float vertical_fov_radians;
    float aspect_ratio;
    float near_plane;
    float far_plane;
} sjhe_camera_controller;
SJHE_RENDERER_API sjhe_transform_status sjhe_camera_controller_init(
        const sjhe_camera* camera, sjhe_camera_controller* controller);
SJHE_RENDERER_API sjhe_transform_status sjhe_camera_controller_orbit(
        sjhe_camera_controller* controller, float yaw_delta, float pitch_delta);
SJHE_RENDERER_API sjhe_transform_status sjhe_camera_controller_zoom(
        sjhe_camera_controller* controller, float distance_delta);
SJHE_RENDERER_API sjhe_transform_status sjhe_camera_controller_build_camera(
        const sjhe_camera_controller* controller, sjhe_camera* camera);
#ifdef __cplusplus
}
#endif
#endif

#include "sjhe/renderer/sjhe_camera_controller.h"
#include <cmath>
namespace {
constexpr float kPi = 3.14159265358979323846f;
bool finite3c(const float* v) { return v && std::isfinite(v[0]) && std::isfinite(v[1]) && std::isfinite(v[2]); }
}
extern "C" {
sjhe_transform_status sjhe_camera_controller_init(const sjhe_camera* camera,
        sjhe_camera_controller* out) {
    if (!camera || camera->struct_size != sizeof(sjhe_camera) || !out ||
        !finite3c(camera->eye) || !finite3c(camera->target) || !finite3c(camera->up))
        return SJHE_TRANSFORM_INVALID_ARGUMENT;
    float dx=camera->eye[0]-camera->target[0], dy=camera->eye[1]-camera->target[1],
          dz=camera->eye[2]-camera->target[2];
    const float distance=std::sqrt(dx*dx+dy*dy+dz*dz);
    if (!std::isfinite(distance) || distance <= 1.0e-5f ||
        !std::isfinite(camera->vertical_fov_radians) || !std::isfinite(camera->aspect_ratio) ||
        !std::isfinite(camera->near_plane) || !std::isfinite(camera->far_plane))
        return SJHE_TRANSFORM_INVALID_ARGUMENT;
    sjhe_camera_controller c{};
    c.struct_size=sizeof(c);
    for (int i=0;i<3;++i) { c.target[i]=camera->target[i]; c.up[i]=camera->up[i]; }
    c.distance=distance;
    c.yaw_radians=std::atan2(dx,dz);
    c.pitch_radians=std::asin(dy/distance);
    c.vertical_fov_radians=camera->vertical_fov_radians;
    c.aspect_ratio=camera->aspect_ratio;
    c.near_plane=camera->near_plane;
    c.far_plane=camera->far_plane;
    *out=c;
    return SJHE_TRANSFORM_OK;
}
sjhe_transform_status sjhe_camera_controller_orbit(sjhe_camera_controller* c,
        float yaw_delta,float pitch_delta) {
    if (!c || c->struct_size!=sizeof(*c) || !std::isfinite(yaw_delta) ||
        !std::isfinite(pitch_delta)) return SJHE_TRANSFORM_INVALID_ARGUMENT;
    c->yaw_radians=std::remainder(c->yaw_radians+yaw_delta,2.0f*kPi);
    c->pitch_radians=std::fmax(-1.55334306f,std::fmin(1.55334306f,c->pitch_radians+pitch_delta));
    return SJHE_TRANSFORM_OK;
}
sjhe_transform_status sjhe_camera_controller_zoom(sjhe_camera_controller* c,float delta) {
    if (!c || c->struct_size!=sizeof(*c) || !std::isfinite(delta))
        return SJHE_TRANSFORM_INVALID_ARGUMENT;
    c->distance=std::fmax(0.05f,std::fmin(100000.0f,c->distance+delta));
    return SJHE_TRANSFORM_OK;
}
sjhe_transform_status sjhe_camera_controller_build_camera(
        const sjhe_camera_controller* c,sjhe_camera* out) {
    if (!c || c->struct_size!=sizeof(*c) || !out || !finite3c(c->target) ||
        !finite3c(c->up) || !std::isfinite(c->yaw_radians) ||
        !std::isfinite(c->pitch_radians) || !std::isfinite(c->distance) || c->distance<=0.0f)
        return SJHE_TRANSFORM_INVALID_ARGUMENT;
    sjhe_camera camera{};
    camera.struct_size=sizeof(camera);
    for(int i=0;i<3;++i) { camera.target[i]=c->target[i]; camera.up[i]=c->up[i]; }
    const float cp=std::cos(c->pitch_radians);
    camera.eye[0]=c->target[0]+c->distance*std::sin(c->yaw_radians)*cp;
    camera.eye[1]=c->target[1]+c->distance*std::sin(c->pitch_radians);
    camera.eye[2]=c->target[2]+c->distance*std::cos(c->yaw_radians)*cp;
    camera.vertical_fov_radians=c->vertical_fov_radians;
    camera.aspect_ratio=c->aspect_ratio;
    camera.near_plane=c->near_plane;
    camera.far_plane=c->far_plane;
    float view[16],projection[16],vp[16];
    const auto status=sjhe_camera_build_matrices(&camera,view,projection,vp);
    if(status!=SJHE_TRANSFORM_OK) return status;
    *out=camera;
    return SJHE_TRANSFORM_OK;
}
}

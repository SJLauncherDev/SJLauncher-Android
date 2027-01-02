#ifndef SJHE_LIGHTING_H
#define SJHE_LIGHTING_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_renderer.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef enum sjhe_light_status { SJHE_LIGHT_OK=0, SJHE_LIGHT_INVALID_ARGUMENT=1, SJHE_LIGHT_DEGENERATE=2 } sjhe_light_status;
typedef struct sjhe_point_light { uint32_t struct_size; float position[3]; float ambient_rgba[4]; float diffuse_rgba[4]; float constant_attenuation; float linear_attenuation; float quadratic_attenuation; float range; } sjhe_point_light;
/* CPU reference lighting; normal and light vectors are normalized internally. */
SJHE_RENDERER_API sjhe_light_status sjhe_lighting_point(const float* position3,const float* normal3,const sjhe_point_light* light,float* out_rgba);
#ifdef __cplusplus
}
#endif
#endif

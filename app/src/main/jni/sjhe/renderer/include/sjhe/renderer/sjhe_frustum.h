#ifndef SJHE_FRUSTUM_H
#define SJHE_FRUSTUM_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_renderer.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef struct sjhe_aabb { float minimum[3]; float maximum[3]; } sjhe_aabb;
typedef struct sjhe_frustum { uint32_t struct_size; float planes[6][4]; } sjhe_frustum;
SJHE_RENDERER_API uint32_t sjhe_frustum_build(const float* view_projection16,sjhe_frustum* out_frustum);
SJHE_RENDERER_API uint32_t sjhe_frustum_intersects_aabb(const sjhe_frustum* frustum,const sjhe_aabb* bounds);
#ifdef __cplusplus
}
#endif
#endif

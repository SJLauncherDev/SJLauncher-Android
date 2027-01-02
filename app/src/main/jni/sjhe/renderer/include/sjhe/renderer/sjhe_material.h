#ifndef SJHE_MATERIAL_H
#define SJHE_MATERIAL_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_egl.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef struct sjhe_material {
    uint32_t struct_size;
    uint32_t program_id;
    int32_t color_uniform;
    int32_t sampler_uniform;
    float base_color_rgba[4];
    uint32_t texture_id;
    uint32_t texture_unit;
} sjhe_material;
SJHE_RENDERER_API sjhe_egl_status sjhe_material_validate(const sjhe_material* material);
SJHE_RENDERER_API sjhe_egl_status sjhe_material_bind(const sjhe_material* material);
#ifdef __cplusplus
}
#endif
#endif

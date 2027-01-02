#include "sjhe/renderer/sjhe_material.h"
#include <cmath>
extern "C" {
sjhe_egl_status sjhe_material_validate(const sjhe_material* m) {
    if(!m||m->struct_size!=sizeof(*m)||!m->program_id||m->color_uniform< -1||
       m->sampler_uniform< -1||(!m->texture_id&&m->sampler_uniform>=0))
        return SJHE_EGL_INVALID_ARGUMENT;
    for(float v:m->base_color_rgba) if(!std::isfinite(v)||v<0.0f||v>1.0f)
        return SJHE_EGL_INVALID_ARGUMENT;
    if(m->color_uniform<0&&m->sampler_uniform<0)return SJHE_EGL_INVALID_ARGUMENT;
    return SJHE_EGL_OK;
}
sjhe_egl_status sjhe_material_bind(const sjhe_material* m) {
    const auto valid=sjhe_material_validate(m);if(valid!=SJHE_EGL_OK)return valid;
    auto s=sjhe_gles_use_program(m->program_id);if(s!=SJHE_EGL_OK)return s;
    if(m->color_uniform>=0) { s=sjhe_gles_set_uniform_vec(m->color_uniform,4u,m->base_color_rgba);if(s!=SJHE_EGL_OK)return s; }
    if(m->sampler_uniform>=0) {
        s=sjhe_gles_bind_texture_2d(m->texture_id,m->texture_unit);if(s!=SJHE_EGL_OK)return s;
        s=sjhe_gles_set_uniform_int(m->sampler_uniform,static_cast<int32_t>(m->texture_unit));
    }
    return s;
}
}

#include "sjhe/renderer/sjhe_shader_pipeline.h"
#include <cstring>
namespace {
void note(char* out,uint32_t cap,const char* s) {
    if (out && cap > 0u) {
        std::strncpy(out, s, cap - 1u);
        out[cap - 1u] = '\0';
    }
}
}
extern "C" sjhe_egl_status sjhe_shader_pipeline_build(
        const char* vs,uint32_t vl,const char* fs,uint32_t fl,
        uint32_t* program,char* diag,uint32_t cap) {
    if (program) *program = 0u;
    if (!vs || !fs || !program || vl == 0u || fl == 0u) {
        note(diag,cap,"invalid shader source");
        return SJHE_EGL_INVALID_ARGUMENT;
    }
    uint32_t v=0u,f=0u,p=0u;
    sjhe_egl_status status=sjhe_gles_create_shader(0x8B31u,vs,vl,&v);
    if (status != SJHE_EGL_OK) {
        note(diag,cap,"vertex shader compilation failed or GLES context unavailable");
        return status;
    }
    status=sjhe_gles_create_shader(0x8B30u,fs,fl,&f);
    if (status != SJHE_EGL_OK) {
        (void)sjhe_gles_delete_resource(SJHE_GLES_RESOURCE_SHADER,v);
        note(diag,cap,"fragment shader compilation failed");
        return status;
    }
    status=sjhe_gles_create_program(v,f,&p);
    (void)sjhe_gles_delete_resource(SJHE_GLES_RESOURCE_SHADER,f);
    (void)sjhe_gles_delete_resource(SJHE_GLES_RESOURCE_SHADER,v);
    if (status != SJHE_EGL_OK) {
        note(diag,cap,"shader program link failed");
        return status;
    }
    *program=p;
    note(diag,cap,"ok");
    return SJHE_EGL_OK;
}

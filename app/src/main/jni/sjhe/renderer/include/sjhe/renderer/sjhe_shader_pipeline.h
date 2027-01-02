#ifndef SJHE_SHADER_PIPELINE_H
#define SJHE_SHADER_PIPELINE_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_egl.h"
#ifdef __cplusplus
extern "C" {
#endif
/* Builds a tracked GLES program. diagnostic is a short status string, not a driver log. */
SJHE_RENDERER_API sjhe_egl_status sjhe_shader_pipeline_build(const char* vertex_source,uint32_t vertex_length,const char* fragment_source,uint32_t fragment_length,uint32_t* program_id,char* diagnostic,uint32_t diagnostic_capacity);
#ifdef __cplusplus
}
#endif
#endif

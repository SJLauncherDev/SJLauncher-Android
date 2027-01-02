#ifndef SJHE_WORLD_RENDER_PIPELINE_H
#define SJHE_WORLD_RENDER_PIPELINE_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_chunk_renderer.h"
#include "sjhe/renderer/sjhe_render_executor.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef struct sjhe_world_render_result { uint32_t struct_size; uint32_t visible_sections; uint32_t executed_packets; } sjhe_world_render_result;
typedef enum sjhe_world_render_status { SJHE_WORLD_RENDER_OK=0,SJHE_WORLD_RENDER_INVALID_ARGUMENT=1,SJHE_WORLD_RENDER_CULL_FAILED=2,SJHE_WORLD_RENDER_QUEUE_FAILED=3,SJHE_WORLD_RENDER_EXECUTOR_FAILED=4 } sjhe_world_render_status;
/* Caller must own a current frame/context and invoke on the render thread. */
SJHE_RENDERER_API sjhe_world_render_status sjhe_world_render_pipeline_run(const float* view_projection16,sjhe_draw_packet_callback callback,void* user_data,uint32_t max_packets,sjhe_world_render_result* result);
#ifdef __cplusplus
}
#endif
#endif

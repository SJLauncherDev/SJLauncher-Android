#include "sjhe/renderer/sjhe_world_render_pipeline.h"
extern "C" sjhe_world_render_status sjhe_world_render_pipeline_run(const float* matrix,sjhe_draw_packet_callback callback,void* user,uint32_t max,sjhe_world_render_result* result){
 if(!matrix||!callback||!result||result->struct_size!=sizeof(*result))return SJHE_WORLD_RENDER_INVALID_ARGUMENT;
 result->visible_sections=0;result->executed_packets=0;
 sjhe_frustum frustum{};if(!sjhe_frustum_build(matrix,&frustum))return SJHE_WORLD_RENDER_CULL_FAILED;
 const sjhe_chunk_status cull=sjhe_chunk_renderer_submit_visible(&frustum,&result->visible_sections);
 if(cull!=SJHE_CHUNK_OK)return SJHE_WORLD_RENDER_QUEUE_FAILED;
 const sjhe_executor_status execution=sjhe_render_executor_drain(callback,user,max,&result->executed_packets);
 return execution==SJHE_EXECUTOR_OK?SJHE_WORLD_RENDER_OK:SJHE_WORLD_RENDER_EXECUTOR_FAILED;
}

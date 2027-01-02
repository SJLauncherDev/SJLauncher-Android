#ifndef SJHE_RENDER_EXECUTOR_H
#define SJHE_RENDER_EXECUTOR_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_render_queue.h"
#ifdef __cplusplus
extern "C" {
#endif
typedef enum sjhe_executor_status { SJHE_EXECUTOR_OK=0,SJHE_EXECUTOR_INVALID_ARGUMENT=1,SJHE_EXECUTOR_CALLBACK_FAILED=2 } sjhe_executor_status;
typedef sjhe_executor_status (*sjhe_draw_packet_callback)(const sjhe_draw_packet* packet,void* user_data);
/* Drains in queue order. Callback runs synchronously on the caller/render thread. */
SJHE_RENDERER_API sjhe_executor_status sjhe_render_executor_drain(sjhe_draw_packet_callback callback,void* user_data,uint32_t max_packets,uint32_t* executed_count);
#ifdef __cplusplus
}
#endif
#endif

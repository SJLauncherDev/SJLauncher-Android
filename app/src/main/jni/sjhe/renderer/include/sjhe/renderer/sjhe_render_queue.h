#ifndef SJHE_RENDER_QUEUE_H
#define SJHE_RENDER_QUEUE_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_renderer.h"
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_RENDER_QUEUE_CAPACITY 256u
typedef enum sjhe_queue_status { SJHE_QUEUE_OK=0,SJHE_QUEUE_INVALID_ARGUMENT=1,SJHE_QUEUE_FULL=2,SJHE_QUEUE_EMPTY=3 } sjhe_queue_status;
typedef struct sjhe_draw_packet { uint32_t struct_size; uint32_t mesh_id; uint32_t material_id; uint32_t program_id; uint64_t sequence; float model_matrix[16]; } sjhe_draw_packet;
SJHE_RENDERER_API void sjhe_render_queue_clear(void);
SJHE_RENDERER_API uint32_t sjhe_render_queue_count(void);
SJHE_RENDERER_API sjhe_queue_status sjhe_render_queue_submit(const sjhe_draw_packet* packet);
SJHE_RENDERER_API sjhe_queue_status sjhe_render_queue_pop(sjhe_draw_packet* packet);
#ifdef __cplusplus
}
#endif
#endif

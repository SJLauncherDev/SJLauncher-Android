#ifndef SJHE_SCENE_GRAPH_H
#define SJHE_SCENE_GRAPH_H
#include <stdint.h>
#include "sjhe/renderer/sjhe_scene.h"
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_SCENE_GRAPH_MAX_NODES 128u
typedef uint32_t sjhe_scene_node_id;
typedef enum sjhe_scene_graph_status {
    SJHE_SCENE_GRAPH_OK=0, SJHE_SCENE_GRAPH_INVALID_ARGUMENT=1,
    SJHE_SCENE_GRAPH_NOT_FOUND=2, SJHE_SCENE_GRAPH_CAPACITY=3,
    SJHE_SCENE_GRAPH_CYCLE=4
} sjhe_scene_graph_status;
SJHE_RENDERER_API sjhe_scene_graph_status sjhe_scene_graph_create_node(
        const sjhe_scene_object* local, sjhe_scene_node_id* out_id);
SJHE_RENDERER_API sjhe_scene_graph_status sjhe_scene_graph_set_local(
        sjhe_scene_node_id id, const sjhe_scene_object* local);
SJHE_RENDERER_API sjhe_scene_graph_status sjhe_scene_graph_set_parent(
        sjhe_scene_node_id id, sjhe_scene_node_id parent_id);
SJHE_RENDERER_API sjhe_scene_graph_status sjhe_scene_graph_get_world_matrix(
        sjhe_scene_node_id id, float* out16);
SJHE_RENDERER_API sjhe_scene_graph_status sjhe_scene_graph_remove_node(sjhe_scene_node_id id);
SJHE_RENDERER_API void sjhe_scene_graph_clear(void);
SJHE_RENDERER_API uint32_t sjhe_scene_graph_count(void);
#ifdef __cplusplus
}
#endif
#endif

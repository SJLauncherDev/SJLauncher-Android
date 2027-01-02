#include "sjhe/renderer/sjhe_scene_graph.h"
#include <array>
#include <mutex>
namespace {
struct Node { bool used=false; sjhe_scene_node_id id=0,parent=0; sjhe_scene_object local{}; };
std::array<Node,SJHE_SCENE_GRAPH_MAX_NODES> nodes;
std::mutex graph_mutex;
sjhe_scene_node_id next_id=1;
Node* find_node(sjhe_scene_node_id id) { for(auto& n:nodes) if(n.used&&n.id==id)return &n; return nullptr; }
sjhe_scene_graph_status world(Node* n,float* out,unsigned depth) {
    if(!n||!out) return SJHE_SCENE_GRAPH_NOT_FOUND;
    if(depth>SJHE_SCENE_GRAPH_MAX_NODES) return SJHE_SCENE_GRAPH_CYCLE;
    float local[16]; if(sjhe_scene_object_build_model(&n->local,local)!=SJHE_TRANSFORM_OK)
        return SJHE_SCENE_GRAPH_INVALID_ARGUMENT;
    if(!n->parent) { for(int i=0;i<16;++i)out[i]=local[i]; return SJHE_SCENE_GRAPH_OK; }
    Node* p=find_node(n->parent); if(!p)return SJHE_SCENE_GRAPH_NOT_FOUND;
    float parent[16]; auto s=world(p,parent,depth+1); if(s!=SJHE_SCENE_GRAPH_OK)return s;
    return sjhe_mat4_multiply(parent,local,out)==SJHE_TRANSFORM_OK ?
        SJHE_SCENE_GRAPH_OK:SJHE_SCENE_GRAPH_INVALID_ARGUMENT;
}
}
extern "C" {
sjhe_scene_graph_status sjhe_scene_graph_create_node(const sjhe_scene_object* local,sjhe_scene_node_id* out) {
    float validation[16];
    if(!local||!out||sjhe_scene_object_build_model(local,validation)!=SJHE_TRANSFORM_OK)
        return SJHE_SCENE_GRAPH_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(graph_mutex);
    for(auto& n:nodes) if(!n.used) { n.used=true;n.id=next_id++;if(!next_id)next_id=1;
        n.parent=0;n.local=*local;*out=n.id;return SJHE_SCENE_GRAPH_OK; }
    return SJHE_SCENE_GRAPH_CAPACITY;
}
sjhe_scene_graph_status sjhe_scene_graph_set_local(sjhe_scene_node_id id,const sjhe_scene_object* local) {
    float m[16]; if(!local||sjhe_scene_object_build_model(local,m)!=SJHE_TRANSFORM_OK)
        return SJHE_SCENE_GRAPH_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(graph_mutex); Node* n=find_node(id);
    if(!n) return SJHE_SCENE_GRAPH_NOT_FOUND;
    n->local=*local;
    return SJHE_SCENE_GRAPH_OK;
}
sjhe_scene_graph_status sjhe_scene_graph_set_parent(sjhe_scene_node_id id,sjhe_scene_node_id parent) {
    std::lock_guard<std::mutex> lock(graph_mutex);Node* n=find_node(id);
    if(!n)return SJHE_SCENE_GRAPH_NOT_FOUND;
    if(parent==id)return SJHE_SCENE_GRAPH_CYCLE;
    if(parent&&!find_node(parent))return SJHE_SCENE_GRAPH_NOT_FOUND;
    sjhe_scene_node_id cursor=parent;unsigned steps=0;
    while(cursor) { if(cursor==id)return SJHE_SCENE_GRAPH_CYCLE;
        Node* p=find_node(cursor);if(!p)return SJHE_SCENE_GRAPH_NOT_FOUND;
        cursor=p->parent;if(++steps>SJHE_SCENE_GRAPH_MAX_NODES)return SJHE_SCENE_GRAPH_CYCLE; }
    n->parent=parent;return SJHE_SCENE_GRAPH_OK;
}
sjhe_scene_graph_status sjhe_scene_graph_get_world_matrix(sjhe_scene_node_id id,float* out) {
    if(!out)return SJHE_SCENE_GRAPH_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(graph_mutex);return world(find_node(id),out,0);
}
sjhe_scene_graph_status sjhe_scene_graph_remove_node(sjhe_scene_node_id id) {
    std::lock_guard<std::mutex> lock(graph_mutex);Node* n=find_node(id);
    if(!n)return SJHE_SCENE_GRAPH_NOT_FOUND;
    for(auto& child:nodes) if(child.used&&child.parent==id)child.parent=0;
    *n=Node{};return SJHE_SCENE_GRAPH_OK;
}
void sjhe_scene_graph_clear(void) { std::lock_guard<std::mutex> lock(graph_mutex);for(auto& n:nodes)n=Node{}; }
uint32_t sjhe_scene_graph_count(void) { std::lock_guard<std::mutex> lock(graph_mutex);uint32_t c=0;for(const auto& n:nodes)if(n.used)++c;return c; }
}

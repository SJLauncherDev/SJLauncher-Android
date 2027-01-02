#include "sjhe/renderer/sjhe_render_queue.h"
#include <algorithm>
#include <cmath>
#include <mutex>
#include <vector>
namespace {
std::mutex q_mutex;
std::vector<sjhe_draw_packet> queue;
uint64_t next_sequence=1u;
}
extern "C" void sjhe_render_queue_clear(void) {
    std::lock_guard<std::mutex> lock(q_mutex);queue.clear();
}
extern "C" uint32_t sjhe_render_queue_count(void) {
    std::lock_guard<std::mutex> lock(q_mutex);return static_cast<uint32_t>(queue.size());
}
extern "C" sjhe_queue_status sjhe_render_queue_submit(const sjhe_draw_packet* packet) {
    if(!packet||packet->struct_size!=sizeof(*packet)||!packet->mesh_id||!packet->material_id||!packet->program_id)
        return SJHE_QUEUE_INVALID_ARGUMENT;
    for(float value:packet->model_matrix) if(!std::isfinite(value)) return SJHE_QUEUE_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(q_mutex);
    if(queue.size()>=SJHE_RENDER_QUEUE_CAPACITY)return SJHE_QUEUE_FULL;
    sjhe_draw_packet copy=*packet;copy.sequence=next_sequence++;queue.push_back(copy);
    return SJHE_QUEUE_OK;
}
extern "C" sjhe_queue_status sjhe_render_queue_pop(sjhe_draw_packet* packet) {
    if(!packet)return SJHE_QUEUE_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(q_mutex);
    if(queue.empty())return SJHE_QUEUE_EMPTY;
    auto it=std::min_element(queue.begin(),queue.end(),[](const sjhe_draw_packet& a,const sjhe_draw_packet& b){
        if(a.program_id!=b.program_id)return a.program_id<b.program_id;
        if(a.material_id!=b.material_id)return a.material_id<b.material_id;
        return a.sequence<b.sequence;
    });
    *packet=*it;queue.erase(it);return SJHE_QUEUE_OK;
}

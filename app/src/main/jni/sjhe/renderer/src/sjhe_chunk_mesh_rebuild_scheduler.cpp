#include "sjhe/renderer/sjhe_chunk_mesh_rebuild_scheduler.h"
#include <algorithm>
#include <mutex>
#include <vector>
namespace {
struct QueueEntry { uint64_t section_key,revision,order; uint32_t priority; };
std::mutex scheduler_mutex;
std::vector<QueueEntry> queue_entries;
uint64_t next_order=0;
}
extern "C" sjhe_chunk_mesh_rebuild_status sjhe_chunk_mesh_rebuild_scheduler_enqueue(uint64_t key,uint64_t revision,uint32_t priority){
 if(priority>SJHE_MESH_REBUILD_URGENT)return SJHE_MESH_REBUILD_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(scheduler_mutex);
 for(QueueEntry& e:queue_entries)if(e.section_key==key){e.revision=revision;e.priority=priority;e.order=next_order++;return SJHE_MESH_REBUILD_OK;}
 if(queue_entries.size()>=SJHE_CHUNK_MESH_REBUILD_QUEUE_CAPACITY)return SJHE_MESH_REBUILD_FULL;
 queue_entries.push_back({key,revision,next_order++,priority});return SJHE_MESH_REBUILD_OK;
}
extern "C" sjhe_chunk_mesh_rebuild_status sjhe_chunk_mesh_rebuild_scheduler_pop(sjhe_chunk_mesh_rebuild_request* out){
 if(!out||out->struct_size!=sizeof(*out))return SJHE_MESH_REBUILD_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(scheduler_mutex);
 if(queue_entries.empty())return SJHE_MESH_REBUILD_EMPTY;
 const auto it=std::min_element(queue_entries.begin(),queue_entries.end(),[](const QueueEntry& a,const QueueEntry& b){return a.priority!=b.priority?a.priority>b.priority:a.order<b.order;});
 out->section_key=it->section_key;out->revision=it->revision;out->priority=it->priority;queue_entries.erase(it);return SJHE_MESH_REBUILD_OK;
}
extern "C" sjhe_chunk_mesh_rebuild_status sjhe_chunk_mesh_rebuild_scheduler_cancel(uint64_t key){
 std::lock_guard<std::mutex> lock(scheduler_mutex);
 const auto it=std::find_if(queue_entries.begin(),queue_entries.end(),[key](const QueueEntry& e){return e.section_key==key;});
 if(it==queue_entries.end())return SJHE_MESH_REBUILD_NOT_FOUND;queue_entries.erase(it);return SJHE_MESH_REBUILD_OK;
}
extern "C" void sjhe_chunk_mesh_rebuild_scheduler_clear(void){std::lock_guard<std::mutex> lock(scheduler_mutex);queue_entries.clear();}
extern "C" uint32_t sjhe_chunk_mesh_rebuild_scheduler_count(void){std::lock_guard<std::mutex> lock(scheduler_mutex);return static_cast<uint32_t>(queue_entries.size());}

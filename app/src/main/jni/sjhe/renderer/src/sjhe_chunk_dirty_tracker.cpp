#include "sjhe/renderer/sjhe_chunk_dirty_tracker.h"
#include "sjhe/renderer/sjhe_chunk_mesh_cache.h"
#include <mutex>
#include <vector>
#include <algorithm>
#include <limits>
namespace {
struct Entry { uint64_t key,revision; uint32_t flags; };
std::mutex tracker_mutex;
std::vector<Entry> entries;
sjhe_chunk_dirty_status mark_one(uint64_t key,uint32_t priority,uint32_t flags,uint64_t* revision_out) {
 auto it=std::find_if(entries.begin(),entries.end(),[key](const Entry& e){return e.key==key;});
 if(it==entries.end()&&entries.size()>=SJHE_CHUNK_DIRTY_TRACKER_CAPACITY)return SJHE_CHUNK_DIRTY_FULL;
 const uint64_t next=it==entries.end()?1u:(it->revision==std::numeric_limits<uint64_t>::max()?0u:it->revision+1u);
 if(next==0u)return SJHE_CHUNK_DIRTY_REVISION_EXHAUSTED;
 const auto queued=sjhe_chunk_mesh_rebuild_scheduler_enqueue(key,next,priority);
 if(queued!=SJHE_MESH_REBUILD_OK)return SJHE_CHUNK_DIRTY_SCHEDULER_ERROR;
 (void)sjhe_chunk_mesh_cache_invalidate(key);
 if(it==entries.end())entries.push_back({key,next,flags});
 else {it->revision=next;it->flags|=flags;}
 if(revision_out)*revision_out=next;
 return SJHE_CHUNK_DIRTY_OK;
}
}
extern "C" sjhe_chunk_dirty_status sjhe_chunk_dirty_tracker_mark_section(uint64_t key,uint32_t priority,uint64_t* revision_out) {
 if(!revision_out)return SJHE_CHUNK_DIRTY_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(tracker_mutex);
 return mark_one(key,priority,SJHE_CHUNK_DIRTY_SELF,revision_out);
}
extern "C" sjhe_chunk_dirty_status sjhe_chunk_dirty_tracker_mark_block_edit(uint64_t key,uint32_t x,uint32_t y,uint32_t z,const sjhe_chunk_dirty_neighbors* neighbors,uint32_t priority,uint32_t* marked_count_out) {
 if(!marked_count_out||x>=SJHE_CHUNK_MESH_EDGE||y>=SJHE_CHUNK_MESH_EDGE||z>=SJHE_CHUNK_MESH_EDGE||
    (neighbors&&neighbors->struct_size!=sizeof(*neighbors))||priority>SJHE_MESH_REBUILD_URGENT)return SJHE_CHUNK_DIRTY_INVALID_ARGUMENT;
 *marked_count_out=0;
 uint64_t keys[7]={key,0,0,0,0,0,0};uint32_t flags[7]={SJHE_CHUNK_DIRTY_SELF,0,0,0,0,0,0};uint32_t count=1;
 if(neighbors){
  const uint64_t candidates[6]={neighbors->negative_x,neighbors->positive_x,neighbors->negative_y,neighbors->positive_y,neighbors->negative_z,neighbors->positive_z};
  const bool touches[6]={x==0u,x==15u,y==0u,y==15u,z==0u,z==15u};
  for(uint32_t i=0;i<6;++i)if(touches[i]){
   uint32_t j=0;for(;j<count;++j)if(keys[j]==candidates[i])break;
   if(j<count)flags[j]|=SJHE_CHUNK_DIRTY_NEIGHBOR;
   else {keys[count]=candidates[i];flags[count]=SJHE_CHUNK_DIRTY_NEIGHBOR;++count;}
  }
 }
 std::lock_guard<std::mutex> lock(tracker_mutex);
 for(uint32_t i=0;i<count;++i){
  const auto status=mark_one(keys[i],priority,flags[i],nullptr);
  if(status!=SJHE_CHUNK_DIRTY_OK)return status;
  ++(*marked_count_out);
 }
 return SJHE_CHUNK_DIRTY_OK;
}
extern "C" sjhe_chunk_dirty_status sjhe_chunk_dirty_tracker_get(uint64_t key,sjhe_chunk_dirty_info* info) {
 if(!info||info->struct_size!=sizeof(*info))return SJHE_CHUNK_DIRTY_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(tracker_mutex);
 for(const Entry& e:entries)if(e.key==key){info->section_key=e.key;info->revision=e.revision;info->dirty_flags=e.flags;return SJHE_CHUNK_DIRTY_OK;}
 return SJHE_CHUNK_DIRTY_NOT_FOUND;
}
extern "C" void sjhe_chunk_dirty_tracker_clear(void) {
 std::lock_guard<std::mutex> lock(tracker_mutex);
 for(const Entry& e:entries){(void)sjhe_chunk_mesh_rebuild_scheduler_cancel(e.key);(void)sjhe_chunk_mesh_cache_invalidate(e.key);}
 entries.clear();
}
extern "C" uint32_t sjhe_chunk_dirty_tracker_count(void) {
 std::lock_guard<std::mutex> lock(tracker_mutex);
 return static_cast<uint32_t>(entries.size());
}

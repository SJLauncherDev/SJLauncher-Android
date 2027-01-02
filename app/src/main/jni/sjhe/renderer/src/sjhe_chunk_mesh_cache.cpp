#include "sjhe/renderer/sjhe_chunk_mesh_cache.h"
#include <algorithm>
#include <cstddef>
#include <mutex>
#include <utility>
#include <vector>
namespace {
struct Entry{uint64_t key,revision;std::vector<float> positions;std::vector<uint16_t> indices;};
std::mutex cache_mutex;std::vector<Entry> entries;
}
extern "C" void sjhe_chunk_mesh_cache_clear(void){std::lock_guard<std::mutex> lock(cache_mutex);entries.clear();}
extern "C" uint32_t sjhe_chunk_mesh_cache_count(void){std::lock_guard<std::mutex> lock(cache_mutex);return static_cast<uint32_t>(entries.size());}
extern "C" sjhe_mesh_cache_status sjhe_chunk_mesh_cache_store(uint64_t key,uint64_t revision,const float* positions,uint32_t vertices,const uint16_t* indices,uint32_t count){
 if(!vertices||!count||!positions||!indices||vertices>SJHE_CHUNK_MESH_MAX_VERTICES||count>SJHE_CHUNK_MESH_MAX_INDICES)return SJHE_MESH_CACHE_INVALID_ARGUMENT;
 Entry next{};next.key=key;next.revision=revision;next.positions.assign(positions,positions+static_cast<std::size_t>(vertices)*3u);next.indices.assign(indices,indices+count);
 for(uint16_t i:next.indices)if(i>=vertices)return SJHE_MESH_CACHE_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(cache_mutex);
 for(auto& e:entries)if(e.key==key){e=std::move(next);return SJHE_MESH_CACHE_OK;}
 if(entries.size()>=SJHE_CHUNK_MESH_CACHE_CAPACITY) return SJHE_MESH_CACHE_FULL;
 entries.push_back(std::move(next));
 return SJHE_MESH_CACHE_OK;
}
extern "C" sjhe_mesh_cache_status sjhe_chunk_mesh_cache_copy(uint64_t key,uint64_t revision,float* positions,uint32_t vcap,uint16_t* indices,uint32_t icap,sjhe_chunk_mesh_cache_info* info){
 if(!info||info->struct_size!=sizeof(*info))return SJHE_MESH_CACHE_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(cache_mutex);
 for(const auto& e:entries)if(e.key==key&&e.revision==revision){
  info->section_key=e.key;info->revision=e.revision;info->vertex_count=static_cast<uint32_t>(e.positions.size()/3u);info->index_count=static_cast<uint32_t>(e.indices.size());
  if(vcap<info->vertex_count||icap<info->index_count||(!positions&&info->vertex_count)||(!indices&&info->index_count))return SJHE_MESH_CACHE_BUFFER_TOO_SMALL;
  std::copy(e.positions.begin(),e.positions.end(),positions);std::copy(e.indices.begin(),e.indices.end(),indices);return SJHE_MESH_CACHE_OK;
 }
 return SJHE_MESH_CACHE_NOT_FOUND;
}
extern "C" sjhe_mesh_cache_status sjhe_chunk_mesh_cache_invalidate(uint64_t key){std::lock_guard<std::mutex> lock(cache_mutex);for(auto i=entries.begin();i!=entries.end();++i)if(i->key==key){entries.erase(i);return SJHE_MESH_CACHE_OK;}return SJHE_MESH_CACHE_NOT_FOUND;}

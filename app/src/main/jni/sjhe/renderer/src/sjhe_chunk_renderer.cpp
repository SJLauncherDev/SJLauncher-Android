#include "sjhe/renderer/sjhe_chunk_renderer.h"
#include <cmath>
#include <mutex>
#include <vector>
namespace {std::mutex chunk_mutex;std::vector<sjhe_chunk_section> sections;
bool valid(const sjhe_chunk_section& s){if(s.struct_size!=sizeof(s)||!s.mesh_id||!s.material_id||!s.program_id)return false;for(int i=0;i<16;++i)if(!std::isfinite(s.model_matrix[i]))return false;for(int i=0;i<3;++i)if(!std::isfinite(s.bounds.minimum[i])||!std::isfinite(s.bounds.maximum[i])||s.bounds.minimum[i]>s.bounds.maximum[i])return false;return true;}}
extern "C" void sjhe_chunk_renderer_clear(void){std::lock_guard<std::mutex> l(chunk_mutex);sections.clear();}
extern "C" uint32_t sjhe_chunk_renderer_count(void){std::lock_guard<std::mutex> l(chunk_mutex);return static_cast<uint32_t>(sections.size());}
extern "C" sjhe_chunk_status sjhe_chunk_renderer_register(const sjhe_chunk_section* s){if(!s||!valid(*s))return SJHE_CHUNK_INVALID_ARGUMENT;std::lock_guard<std::mutex> l(chunk_mutex);for(const auto& x:sections)if(x.section_key==s->section_key)return SJHE_CHUNK_INVALID_ARGUMENT;if(sections.size()>=SJHE_CHUNK_SECTION_CAPACITY)return SJHE_CHUNK_FULL;sections.push_back(*s);return SJHE_CHUNK_OK;}
extern "C" sjhe_chunk_status sjhe_chunk_renderer_remove(uint64_t key){std::lock_guard<std::mutex> l(chunk_mutex);for(auto i=sections.begin();i!=sections.end();++i)if(i->section_key==key){sections.erase(i);return SJHE_CHUNK_OK;}return SJHE_CHUNK_NOT_FOUND;}
extern "C" sjhe_chunk_status sjhe_chunk_renderer_submit_visible(const sjhe_frustum* f,uint32_t* count){
 if(!f||!count||f->struct_size!=sizeof(*f))return SJHE_CHUNK_INVALID_ARGUMENT;
 std::vector<sjhe_chunk_section> visible;{std::lock_guard<std::mutex> l(chunk_mutex);for(const auto& s:sections)if(sjhe_frustum_intersects_aabb(f,&s.bounds))visible.push_back(s);}
 *count=0u;for(const auto& s:visible){sjhe_draw_packet p{};p.struct_size=sizeof(p);p.mesh_id=s.mesh_id;p.material_id=s.material_id;p.program_id=s.program_id;for(int i=0;i<16;++i)p.model_matrix[i]=s.model_matrix[i];if(sjhe_render_queue_submit(&p)!=SJHE_QUEUE_OK)return SJHE_CHUNK_FULL;++(*count);}return SJHE_CHUNK_OK;
}

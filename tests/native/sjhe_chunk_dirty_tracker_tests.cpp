#include "sjhe/renderer/sjhe_chunk_dirty_tracker.h"
#include "sjhe/renderer/sjhe_chunk_mesh_cache.h"
#include <cstdio>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
sjhe_chunk_mesh_rebuild_request pop(){sjhe_chunk_mesh_rebuild_request r{};r.struct_size=sizeof(r);CHECK(sjhe_chunk_mesh_rebuild_scheduler_pop(&r)==SJHE_MESH_REBUILD_OK);return r;}
void test_boundary_propagation(){
 sjhe_chunk_dirty_tracker_clear();sjhe_chunk_mesh_rebuild_scheduler_clear();
 sjhe_chunk_dirty_neighbors n{};n.struct_size=sizeof(n);n.negative_x=101;n.positive_x=102;n.negative_y=103;n.positive_y=104;n.negative_z=105;n.positive_z=106;
 uint32_t marked=0;
 CHECK(sjhe_chunk_dirty_tracker_mark_block_edit(100,0,15,8,&n,SJHE_MESH_REBUILD_HIGH,&marked)==SJHE_CHUNK_DIRTY_OK);
 CHECK(marked==3u);CHECK(sjhe_chunk_dirty_tracker_count()==3u);
 sjhe_chunk_dirty_info info{};info.struct_size=sizeof(info);
 CHECK(sjhe_chunk_dirty_tracker_get(100,&info)==SJHE_CHUNK_DIRTY_OK);
 CHECK(info.revision==1u&&info.dirty_flags==SJHE_CHUNK_DIRTY_SELF);
 CHECK(sjhe_chunk_dirty_tracker_get(101,&info)==SJHE_CHUNK_DIRTY_OK);
 CHECK(info.dirty_flags==SJHE_CHUNK_DIRTY_NEIGHBOR);
 CHECK(sjhe_chunk_dirty_tracker_get(104,&info)==SJHE_CHUNK_DIRTY_OK);
 CHECK(info.dirty_flags==SJHE_CHUNK_DIRTY_NEIGHBOR);
 CHECK(pop().section_key==100u);CHECK(pop().section_key==101u);CHECK(pop().section_key==104u);
}
void test_revision_and_validation(){
 sjhe_chunk_dirty_tracker_clear();sjhe_chunk_mesh_rebuild_scheduler_clear();
 uint64_t revision=0;
 CHECK(sjhe_chunk_dirty_tracker_mark_section(9,SJHE_MESH_REBUILD_NORMAL,&revision)==SJHE_CHUNK_DIRTY_OK&&revision==1u);
 CHECK(sjhe_chunk_dirty_tracker_mark_section(9,SJHE_MESH_REBUILD_URGENT,&revision)==SJHE_CHUNK_DIRTY_OK&&revision==2u);
 auto r=pop();CHECK(r.section_key==9u&&r.revision==2u&&r.priority==SJHE_MESH_REBUILD_URGENT);
 sjhe_chunk_dirty_info bad{};CHECK(sjhe_chunk_dirty_tracker_get(9,&bad)==SJHE_CHUNK_DIRTY_INVALID_ARGUMENT);
 uint32_t marked=0;CHECK(sjhe_chunk_dirty_tracker_mark_block_edit(9,16,0,0,nullptr,SJHE_MESH_REBUILD_NORMAL,&marked)==SJHE_CHUNK_DIRTY_INVALID_ARGUMENT);
 CHECK(sjhe_chunk_dirty_tracker_get(999,&bad)==SJHE_CHUNK_DIRTY_INVALID_ARGUMENT);
 sjhe_chunk_dirty_info info{};info.struct_size=sizeof(info);
 CHECK(sjhe_chunk_dirty_tracker_get(999,&info)==SJHE_CHUNK_DIRTY_NOT_FOUND);
 sjhe_chunk_dirty_tracker_clear();CHECK(sjhe_chunk_dirty_tracker_count()==0u);
}
void test_deduplicated_neighbor_keys(){
 sjhe_chunk_dirty_tracker_clear();sjhe_chunk_mesh_rebuild_scheduler_clear();
 sjhe_chunk_dirty_neighbors n{};n.struct_size=sizeof(n);n.negative_x=7;n.positive_y=7;
 uint32_t marked=0;
 CHECK(sjhe_chunk_dirty_tracker_mark_block_edit(8,0,15,4,&n,SJHE_MESH_REBUILD_HIGH,&marked)==SJHE_CHUNK_DIRTY_OK);
 CHECK(marked==2u&&sjhe_chunk_dirty_tracker_count()==2u);
 sjhe_chunk_dirty_info info{};info.struct_size=sizeof(info);
 CHECK(sjhe_chunk_dirty_tracker_get(7,&info)==SJHE_CHUNK_DIRTY_OK);
 CHECK(info.dirty_flags==SJHE_CHUNK_DIRTY_NEIGHBOR&&info.revision==2u);
}
}
int main(){test_boundary_propagation();test_revision_and_validation();test_deduplicated_neighbor_keys();if(failures){std::fprintf(stderr,"Module 42: %d failure(s)\n",failures);return 1;}std::puts("Module 42 chunk dirty propagation tests: checks passed");return 0;}

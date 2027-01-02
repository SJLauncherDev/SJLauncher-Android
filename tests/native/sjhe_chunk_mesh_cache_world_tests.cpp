#include "sjhe/renderer/sjhe_chunk_mesh.h"
#include "sjhe/renderer/sjhe_chunk_mesh_cache.h"
#include "sjhe/renderer/sjhe_world_render_pipeline.h"
#include <cstdio>
#include <vector>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
sjhe_executor_status visit(const sjhe_draw_packet* packet,void* user){if(packet&&user)++*static_cast<uint32_t*>(user);return SJHE_EXECUTOR_OK;}
void test_mesh(){
 std::vector<uint8_t> voxels(SJHE_CHUNK_MESH_BLOCKS,0);voxels[0]=1;
 sjhe_chunk_mesh mesh{};mesh.struct_size=sizeof(mesh);uint32_t rv=0,ri=0;
 CHECK(sjhe_chunk_mesh_build(voxels.data(),static_cast<uint32_t>(voxels.size()),&mesh,0,0,&rv,&ri)==SJHE_MESH_BUILD_BUFFER_TOO_SMALL);
 CHECK(rv==24u&&ri==36u);
 std::vector<float> positions(static_cast<size_t>(rv)*3u);std::vector<uint16_t> indices(ri);
 mesh.positions_xyz=positions.data();mesh.indices=indices.data();
 CHECK(sjhe_chunk_mesh_build(voxels.data(),static_cast<uint32_t>(voxels.size()),&mesh,rv,ri,&rv,&ri)==SJHE_MESH_BUILD_OK);
 CHECK(mesh.vertex_count==24u&&mesh.index_count==36u);
 voxels[1]=1;CHECK(sjhe_chunk_mesh_build(voxels.data(),static_cast<uint32_t>(voxels.size()),&mesh,rv,ri,&rv,&ri)==SJHE_MESH_BUILD_OK);
 CHECK(mesh.index_count==60u);
}
void test_cache(){
 sjhe_chunk_mesh_cache_clear();float p[9]={0,0,0,1,0,0,0,1,0};uint16_t ix[3]={0,1,2};
 CHECK(sjhe_chunk_mesh_cache_store(44,3,p,3,ix,3)==SJHE_MESH_CACHE_OK);
 sjhe_chunk_mesh_cache_info info{};info.struct_size=sizeof(info);float copied[9]{};uint16_t copied_ix[3]{};
 CHECK(sjhe_chunk_mesh_cache_copy(44,3,copied,3,copied_ix,3,&info)==SJHE_MESH_CACHE_OK);
 CHECK(info.vertex_count==3u&&info.index_count==3u&&copied_ix[2]==2u);
 CHECK(sjhe_chunk_mesh_cache_copy(44,2,copied,3,copied_ix,3,&info)==SJHE_MESH_CACHE_NOT_FOUND);
 CHECK(sjhe_chunk_mesh_cache_invalidate(44)==SJHE_MESH_CACHE_OK&&sjhe_chunk_mesh_cache_count()==0u);
}
void test_pipeline(){
 sjhe_chunk_renderer_clear();sjhe_render_queue_clear();
 sjhe_chunk_section s{};s.struct_size=sizeof(s);s.section_key=91;s.bounds={{-0.5f,-0.5f,-0.5f},{0.5f,0.5f,0.5f}};s.mesh_id=1;s.material_id=2;s.program_id=3;s.model_matrix[0]=s.model_matrix[5]=s.model_matrix[10]=s.model_matrix[15]=1;
 CHECK(sjhe_chunk_renderer_register(&s)==SJHE_CHUNK_OK);
 float identity[16]={1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};uint32_t visits=0;
 sjhe_world_render_result result{};result.struct_size=sizeof(result);
 CHECK(sjhe_world_render_pipeline_run(identity,visit,&visits,0,&result)==SJHE_WORLD_RENDER_OK);
 CHECK(result.visible_sections==1u&&result.executed_packets==1u&&visits==1u);
 sjhe_chunk_renderer_clear();
}
}
int main(){test_mesh();test_cache();test_pipeline();if(failures){std::fprintf(stderr,"Modules 36-38: %d failure(s)\n",failures);return 1;}std::puts("Modules 36-38 tests: checks passed");return 0;}

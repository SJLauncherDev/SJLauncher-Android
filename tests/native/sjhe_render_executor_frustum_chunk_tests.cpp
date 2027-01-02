#include "sjhe/renderer/sjhe_render_executor.h"
#include "sjhe/renderer/sjhe_frustum.h"
#include "sjhe/renderer/sjhe_chunk_renderer.h"
#include <cstdio>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
sjhe_executor_status visit(const sjhe_draw_packet* p,void* user){if(p&&user)++*static_cast<uint32_t*>(user);return SJHE_EXECUTOR_OK;}
void test(){
 float identity[16]={1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};sjhe_frustum f{};
 CHECK(sjhe_frustum_build(identity,&f)==1u);
 sjhe_aabb inside{{-0.5f,-0.5f,-0.5f},{0.5f,0.5f,0.5f}},outside{{4,4,4},{5,5,5}};
 CHECK(sjhe_frustum_intersects_aabb(&f,&inside)==1u);CHECK(sjhe_frustum_intersects_aabb(&f,&outside)==0u);
 sjhe_chunk_renderer_clear();sjhe_chunk_section s{};s.struct_size=sizeof(s);s.section_key=7;s.bounds=inside;s.mesh_id=1;s.material_id=2;s.program_id=3;s.model_matrix[0]=s.model_matrix[5]=s.model_matrix[10]=s.model_matrix[15]=1;
 CHECK(sjhe_chunk_renderer_register(&s)==SJHE_CHUNK_OK);s.section_key=8;s.bounds=outside;CHECK(sjhe_chunk_renderer_register(&s)==SJHE_CHUNK_OK);
 uint32_t visible=0;sjhe_render_queue_clear();CHECK(sjhe_chunk_renderer_submit_visible(&f,&visible)==SJHE_CHUNK_OK);CHECK(visible==1u);
 uint32_t visited=0,executed=0;CHECK(sjhe_render_executor_drain(visit,&visited,0,&executed)==SJHE_EXECUTOR_OK);CHECK(visited==1u&&executed==1u);
 CHECK(sjhe_chunk_renderer_remove(7)==SJHE_CHUNK_OK);CHECK(sjhe_chunk_renderer_count()==1u);
}
}
int main(){test();if(failures){std::fprintf(stderr,"Modules 33-35: %d failure(s)\n",failures);return 1;}std::puts("Modules 33-35 tests: checks passed");return 0;}

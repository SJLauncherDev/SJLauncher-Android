#include "sjhe/renderer/sjhe_lighting.h"
#include "sjhe/renderer/sjhe_shader_pipeline.h"
#include "sjhe/renderer/sjhe_render_queue.h"
#include <cmath>
#include <cstdio>
namespace { int failures=0;
#define CHECK(x) do{if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;}}while(0)
void lighting(){sjhe_point_light l{};l.struct_size=sizeof(l);l.position[2]=2;l.ambient_rgba[0]=0.1f;l.ambient_rgba[3]=1;l.diffuse_rgba[0]=0.8f;l.diffuse_rgba[3]=0;l.constant_attenuation=1;l.range=10;float p[3]={0,0,0},n[3]={0,0,1},o[4]{};CHECK(sjhe_lighting_point(p,n,&l,o)==SJHE_LIGHT_OK);CHECK(o[0]>0.1f&&o[0]<=1.0f);CHECK(sjhe_lighting_point(nullptr,n,&l,o)==SJHE_LIGHT_INVALID_ARGUMENT);l.constant_attenuation=0;l.linear_attenuation=0;l.quadratic_attenuation=0;CHECK(sjhe_lighting_point(p,n,&l,o)==SJHE_LIGHT_OK);CHECK(std::fabs(o[0]-0.1f)<1e-5f);}
void shader(){uint32_t p=99;char d[80]{};CHECK(sjhe_shader_pipeline_build(nullptr,0,nullptr,0,&p,d,sizeof(d))==SJHE_EGL_INVALID_ARGUMENT);CHECK(p==0u);CHECK(d[0]!='\\0');}
void queue(){sjhe_render_queue_clear();sjhe_draw_packet p{};p.struct_size=sizeof(p);p.mesh_id=1;p.material_id=2;p.program_id=9;p.model_matrix[0]=p.model_matrix[5]=p.model_matrix[10]=p.model_matrix[15]=1;CHECK(sjhe_render_queue_submit(&p)==SJHE_QUEUE_OK);p.program_id=3;p.material_id=8;CHECK(sjhe_render_queue_submit(&p)==SJHE_QUEUE_OK);CHECK(sjhe_render_queue_count()==2u);sjhe_draw_packet out{};CHECK(sjhe_render_queue_pop(&out)==SJHE_QUEUE_OK&&out.program_id==3u);CHECK(sjhe_render_queue_pop(&out)==SJHE_QUEUE_OK&&out.program_id==9u);CHECK(sjhe_render_queue_pop(&out)==SJHE_QUEUE_EMPTY);p.model_matrix[0]=NAN;CHECK(sjhe_render_queue_submit(&p)==SJHE_QUEUE_INVALID_ARGUMENT);}
}
int main(){lighting();shader();queue();if(failures){std::fprintf(stderr,"SJHE Modules 30-32 tests: %d failure(s)\n",failures);return 1;}std::puts("SJHE Modules 30-32 tests: checks passed");return 0;}

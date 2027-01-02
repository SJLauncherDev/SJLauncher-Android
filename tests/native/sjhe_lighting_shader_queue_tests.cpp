#include "sjhe/renderer/sjhe_lighting.h"
#include "sjhe/renderer/sjhe_shader_pipeline.h"
#include "sjhe/renderer/sjhe_render_queue.h"
#include <cmath>
#include <cstdio>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
void lighting_test() {
    sjhe_point_light light{};light.struct_size=sizeof(light);light.position[2]=2.0f;
    light.ambient_rgba[0]=0.1f;light.ambient_rgba[3]=1.0f;
    light.diffuse_rgba[0]=0.8f;light.constant_attenuation=1.0f;light.range=10.0f;
    const float position[3]={0,0,0},normal[3]={0,0,1};float out[4]{};
    CHECK(sjhe_lighting_point(position,normal,&light,out)==SJHE_LIGHT_OK);
    CHECK(out[0]>0.1f&&out[0]<=1.0f);
    CHECK(sjhe_lighting_point(nullptr,normal,&light,out)==SJHE_LIGHT_INVALID_ARGUMENT);
    light.constant_attenuation=0;light.linear_attenuation=0;light.quadratic_attenuation=0;
    CHECK(sjhe_lighting_point(position,normal,&light,out)==SJHE_LIGHT_OK);
    CHECK(std::fabs(out[0]-0.1f)<1.0e-5f);
}
void shader_test() {
    uint32_t program=99u;char diagnostic[80]{};
    CHECK(sjhe_shader_pipeline_build(nullptr,0,nullptr,0,&program,diagnostic,sizeof(diagnostic))==SJHE_EGL_INVALID_ARGUMENT);
    CHECK(program==0u);
    CHECK(diagnostic[0]!='\0');
}
void queue_test() {
    sjhe_render_queue_clear();
    sjhe_draw_packet packet{};packet.struct_size=sizeof(packet);
    packet.mesh_id=1u;packet.material_id=2u;packet.program_id=9u;
    packet.model_matrix[0]=packet.model_matrix[5]=packet.model_matrix[10]=packet.model_matrix[15]=1.0f;
    CHECK(sjhe_render_queue_submit(&packet)==SJHE_QUEUE_OK);
    packet.program_id=3u;packet.material_id=8u;
    CHECK(sjhe_render_queue_submit(&packet)==SJHE_QUEUE_OK);
    CHECK(sjhe_render_queue_count()==2u);
    sjhe_draw_packet out{};
    CHECK(sjhe_render_queue_pop(&out)==SJHE_QUEUE_OK&&out.program_id==3u);
    CHECK(sjhe_render_queue_pop(&out)==SJHE_QUEUE_OK&&out.program_id==9u);
    CHECK(sjhe_render_queue_pop(&out)==SJHE_QUEUE_EMPTY);
    packet.model_matrix[0]=NAN;
    CHECK(sjhe_render_queue_submit(&packet)==SJHE_QUEUE_INVALID_ARGUMENT);
}
}
int main() {
    lighting_test();shader_test();queue_test();
    if(failures){std::fprintf(stderr,"SJHE Modules 30-32 tests: %d failure(s)\n",failures);return 1;}
    std::puts("SJHE Modules 30-32 tests: checks passed");return 0;
}

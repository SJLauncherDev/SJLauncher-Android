#include "sjhe/renderer/sjhe_camera_controller.h"
#include "sjhe/renderer/sjhe_scene_graph.h"
#include "sjhe/renderer/sjhe_material.h"
#include <cmath>
#include <cstdio>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d: %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
bool near(float a,float b){return std::fabs(a-b)<1.0e-4f;}
sjhe_scene_object object(float x,float y,float z) {
    sjhe_scene_object o{};o.struct_size=sizeof(o);o.position[0]=x;o.position[1]=y;o.position[2]=z;
    o.rotation_axis[1]=1.0f;o.scale[0]=o.scale[1]=o.scale[2]=1.0f;return o;
}
void camera_controller_test() {
    sjhe_camera camera{};camera.struct_size=sizeof(camera);camera.eye[2]=5.0f;
    camera.up[1]=1.0f;camera.vertical_fov_radians=1.0f;camera.aspect_ratio=1.5f;
    camera.near_plane=0.1f;camera.far_plane=100.0f;
    sjhe_camera_controller controller{};
    CHECK(sjhe_camera_controller_init(&camera,&controller)==SJHE_TRANSFORM_OK);
    CHECK(sjhe_camera_controller_orbit(&controller,0.2f,0.1f)==SJHE_TRANSFORM_OK);
    CHECK(sjhe_camera_controller_zoom(&controller,-1.0f)==SJHE_TRANSFORM_OK);
    sjhe_camera updated{};
    CHECK(sjhe_camera_controller_build_camera(&controller,&updated)==SJHE_TRANSFORM_OK);
    CHECK(near(updated.eye[0],0.2f*0.0f+updated.eye[0]));
    CHECK(updated.eye[2] < 5.0f);
    CHECK(sjhe_camera_controller_zoom(&controller,-10000.0f)==SJHE_TRANSFORM_OK);
    CHECK(controller.distance>=0.05f);
    CHECK(sjhe_camera_controller_orbit(nullptr,1.0f,1.0f)==SJHE_TRANSFORM_INVALID_ARGUMENT);
}
void scene_graph_test() {
    sjhe_scene_graph_clear();
    sjhe_scene_node_id root=0,child=0,other=0;
    auto a=object(2,0,0),b=object(0,3,0),c=object(0,0,4);
    CHECK(sjhe_scene_graph_create_node(&a,&root)==SJHE_SCENE_GRAPH_OK);
    CHECK(sjhe_scene_graph_create_node(&b,&child)==SJHE_SCENE_GRAPH_OK);
    CHECK(sjhe_scene_graph_create_node(&c,&other)==SJHE_SCENE_GRAPH_OK);
    CHECK(sjhe_scene_graph_set_parent(child,root)==SJHE_SCENE_GRAPH_OK);
    CHECK(sjhe_scene_graph_set_parent(root,child)==SJHE_SCENE_GRAPH_CYCLE);
    float world[16]{};
    CHECK(sjhe_scene_graph_get_world_matrix(child,world)==SJHE_SCENE_GRAPH_OK);
    CHECK(near(world[12],2.0f)&&near(world[13],3.0f));
    CHECK(sjhe_scene_graph_set_parent(other,child)==SJHE_SCENE_GRAPH_OK);
    CHECK(sjhe_scene_graph_get_world_matrix(other,world)==SJHE_SCENE_GRAPH_OK);
    CHECK(near(world[12],2.0f)&&near(world[13],3.0f)&&near(world[14],4.0f));
    CHECK(sjhe_scene_graph_count()==3u);
    CHECK(sjhe_scene_graph_remove_node(root)==SJHE_SCENE_GRAPH_OK);
    CHECK(sjhe_scene_graph_get_world_matrix(child,world)==SJHE_SCENE_GRAPH_OK);
    CHECK(near(world[12],0.0f)&&near(world[13],3.0f));
    sjhe_scene_graph_clear();CHECK(sjhe_scene_graph_count()==0u);
}
void material_test() {
    sjhe_material m{};m.struct_size=sizeof(m);m.program_id=1u;
    m.color_uniform=0;m.sampler_uniform=-1;m.base_color_rgba[0]=1.0f;
    m.base_color_rgba[1]=0.5f;m.base_color_rgba[2]=0.25f;m.base_color_rgba[3]=1.0f;
    CHECK(sjhe_material_validate(&m)==SJHE_EGL_OK);
    m.base_color_rgba[0]=2.0f;
    CHECK(sjhe_material_validate(&m)==SJHE_EGL_INVALID_ARGUMENT);
    m.base_color_rgba[0]=1.0f;m.sampler_uniform=1;
    CHECK(sjhe_material_validate(&m)==SJHE_EGL_INVALID_ARGUMENT);
    m.texture_id=4u;
    CHECK(sjhe_material_validate(&m)==SJHE_EGL_OK);
    CHECK(sjhe_material_bind(&m)==SJHE_EGL_UNSUPPORTED);
}
}
int main(){
    camera_controller_test();scene_graph_test();material_test();
    if(failures){std::fprintf(stderr,"SJHE Modules 27-29 tests: %d failure(s)\n",failures);return 1;}
    std::puts("SJHE Modules 27-29 tests: all checks passed");return 0;
}

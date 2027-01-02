#include "sjhe/renderer/sjhe_chunk_mesh.h"
#include <algorithm>
#include <cstdio>
#include <vector>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
void run_case(const std::vector<uint8_t>& voxels,uint32_t expected_quads){
 sjhe_chunk_mesh mesh{};mesh.struct_size=sizeof(mesh);uint32_t rv=0,ri=0;
 CHECK(sjhe_chunk_mesh_build_greedy(voxels.data(),static_cast<uint32_t>(voxels.size()),&mesh,0,0,&rv,&ri)==SJHE_MESH_BUILD_BUFFER_TOO_SMALL);
 CHECK(rv==expected_quads*4u&&ri==expected_quads*6u);
 std::vector<float> p(static_cast<size_t>(rv)*3u);std::vector<uint16_t> ix(ri);mesh.positions_xyz=p.data();mesh.indices=ix.data();
 CHECK(sjhe_chunk_mesh_build_greedy(voxels.data(),static_cast<uint32_t>(voxels.size()),&mesh,rv,ri,&rv,&ri)==SJHE_MESH_BUILD_OK);
 CHECK(mesh.vertex_count==expected_quads*4u&&mesh.index_count==expected_quads*6u);
 for(uint16_t i:ix)CHECK(i<mesh.vertex_count);
}
void test(){
 std::vector<uint8_t> v(SJHE_CHUNK_MESH_BLOCKS,0);v[0]=1;run_case(v,6);
 v[1]=1;run_case(v,6);
 std::fill(v.begin(),v.end(),1);run_case(v,6);
 std::fill(v.begin(),v.end(),0);
 for(int y=0;y<16;++y)for(int z=0;z<16;++z)for(int x=0;x<16;++x)if((x+y+z)%2==0)v[x+16*(z+16*y)]=1;
 run_case(v,12288);
}
}
int main(){test();if(failures){std::fprintf(stderr,"Module 39: %d failure(s)\n",failures);return 1;}std::puts("Module 39 greedy meshing tests: checks passed");return 0;}

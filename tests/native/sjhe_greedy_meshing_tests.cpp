#include "sjhe/renderer/sjhe_chunk_mesh.h"
#include <algorithm>
#include <cstdio>
#include <vector>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
uint32_t build(const std::vector<uint8_t>& voxels,const sjhe_chunk_mesh_neighbors* neighbors,uint32_t expected){
 sjhe_chunk_mesh mesh{};mesh.struct_size=sizeof(mesh);uint32_t rv=0,ri=0;
 CHECK(sjhe_chunk_mesh_build_greedy_with_neighbors(voxels.data(),static_cast<uint32_t>(voxels.size()),neighbors,&mesh,0,0,&rv,&ri)==SJHE_MESH_BUILD_BUFFER_TOO_SMALL);
 CHECK(rv==expected*4u&&ri==expected*6u);
 std::vector<float> p(static_cast<size_t>(rv)*3u);std::vector<uint16_t> ix(ri);mesh.positions_xyz=p.data();mesh.indices=ix.data();
 CHECK(sjhe_chunk_mesh_build_greedy_with_neighbors(voxels.data(),static_cast<uint32_t>(voxels.size()),neighbors,&mesh,rv,ri,&rv,&ri)==SJHE_MESH_BUILD_OK);
 CHECK(mesh.vertex_count==expected*4u&&mesh.index_count==expected*6u);
 for(uint16_t i:ix)CHECK(i<mesh.vertex_count);
 return mesh.index_count/6u;
}
void test(){
 std::vector<uint8_t> v(SJHE_CHUNK_MESH_BLOCKS,0);v[0]=1;build(v,nullptr,6);
 v[1]=1;build(v,nullptr,6);
 std::fill(v.begin(),v.end(),1);build(v,nullptr,6);
 std::fill(v.begin(),v.end(),0);
 for(int y=0;y<16;++y)for(int z=0;z<16;++z)for(int x=0;x<16;++x)if((x+y+z)%2==0)v[x+16*(z+16*y)]=1;
 build(v,nullptr,12288);
 std::fill(v.begin(),v.end(),0);v[0]=1;
 sjhe_chunk_mesh_neighbors n{};n.struct_size=sizeof(n);
 uint8_t masks[6][256]{};n.negative_x=masks[0];n.positive_x=masks[1];n.negative_y=masks[2];n.positive_y=masks[3];n.negative_z=masks[4];n.positive_z=masks[5];
 // One voxel at (0,0,0): each corresponding face mask cell is index zero.
 masks[0][0]=1;build(v,&n,5);masks[0][0]=0;
 masks[2][0]=1;build(v,&n,5);masks[2][0]=0;
 masks[4][0]=1;build(v,&n,5);masks[4][0]=0;
 // Move voxel to the positive boundaries and test the opposite faces.
 std::fill(v.begin(),v.end(),0);v[15+16*(15+16*15)]=1;
 masks[1][255]=1;build(v,&n,5);masks[1][255]=0;
 masks[3][255]=1;build(v,&n,5);masks[3][255]=0;
 masks[5][255]=1;build(v,&n,5);masks[5][255]=0;
 // Empty neighbor masks preserve all six faces; legacy API remains equivalent.
 build(v,&n,6);
 sjhe_chunk_mesh legacy{};legacy.struct_size=sizeof(legacy);uint32_t rv=0,ri=0;
 CHECK(sjhe_chunk_mesh_build_greedy(v.data(),static_cast<uint32_t>(v.size()),&legacy,0,0,&rv,&ri)==SJHE_MESH_BUILD_BUFFER_TOO_SMALL);
 CHECK(rv==24&&ri==36);
}
}
int main(){test();if(failures){std::fprintf(stderr,"Module 40: %d failure(s)\n",failures);return 1;}std::puts("Module 40 neighbor culling tests: checks passed");return 0;}

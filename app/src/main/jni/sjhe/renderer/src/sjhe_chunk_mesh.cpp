#include "sjhe/renderer/sjhe_chunk_mesh.h"
namespace {
bool solid(const uint8_t* data,int x,int y,int z){if(x<0||y<0||z<0||x>=16||y>=16||z>=16)return false;return data[x+16*(z+16*y)]!=0;}
}
extern "C" sjhe_mesh_build_status sjhe_chunk_mesh_build(const uint8_t* data,uint32_t count,sjhe_chunk_mesh* out,uint32_t vcap,uint32_t icap,uint32_t* rv,uint32_t* ri){
 if(!data||count!=SJHE_CHUNK_MESH_BLOCKS||!out||out->struct_size!=sizeof(*out)||!rv||!ri)return SJHE_MESH_BUILD_INVALID_ARGUMENT;
 static const int dirs[6][3]={{-1,0,0},{1,0,0},{0,-1,0},{0,1,0},{0,0,-1},{0,0,1}};
 static const float corners[6][4][3]={
  {{0,0,0},{0,0,1},{0,1,1},{0,1,0}},{{1,0,0},{1,1,0},{1,1,1},{1,0,1}},
  {{0,0,0},{1,0,0},{1,0,1},{0,0,1}},{{0,1,0},{0,1,1},{1,1,1},{1,1,0}},
  {{0,0,0},{0,1,0},{1,1,0},{1,0,0}},{{0,0,1},{1,0,1},{1,1,1},{0,1,1}}
 };
 uint32_t faces=0;
 for(int y=0;y<16;++y)for(int z=0;z<16;++z)for(int x=0;x<16;++x)if(solid(data,x,y,z))for(const auto& d:dirs)if(!solid(data,x+d[0],y+d[1],z+d[2]))++faces;
 *rv=faces*4u;*ri=faces*6u;
 if(*rv>SJHE_CHUNK_MESH_MAX_VERTICES||*ri>SJHE_CHUNK_MESH_MAX_INDICES)return SJHE_MESH_BUILD_CAPACITY_EXCEEDED;
 if(vcap<*rv||icap<*ri||(!out->positions_xyz&&*rv)||(!out->indices&&*ri))return SJHE_MESH_BUILD_BUFFER_TOO_SMALL;
 uint32_t vertex=0,index=0;
 for(int y=0;y<16;++y)for(int z=0;z<16;++z)for(int x=0;x<16;++x)if(solid(data,x,y,z)){
  for(int face=0;face<6;++face){const int* d=dirs[face];if(solid(data,x+d[0],y+d[1],z+d[2]))continue;
   for(int c=0;c<4;++c){out->positions_xyz[(vertex+c)*3]=static_cast<float>(x)+corners[face][c][0];out->positions_xyz[(vertex+c)*3+1]=static_cast<float>(y)+corners[face][c][1];out->positions_xyz[(vertex+c)*3+2]=static_cast<float>(z)+corners[face][c][2];}
   out->indices[index++]=static_cast<uint16_t>(vertex);out->indices[index++]=static_cast<uint16_t>(vertex+1);out->indices[index++]=static_cast<uint16_t>(vertex+2);
   out->indices[index++]=static_cast<uint16_t>(vertex);out->indices[index++]=static_cast<uint16_t>(vertex+2);out->indices[index++]=static_cast<uint16_t>(vertex+3);vertex+=4;
  }
 }
 out->vertex_count=vertex;out->index_count=index;return SJHE_MESH_BUILD_OK;
}

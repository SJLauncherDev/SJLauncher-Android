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


namespace {
uint32_t greedy_pass(const uint8_t* data,const sjhe_chunk_mesh_neighbors* neighbors,float* positions,uint16_t* indices){
 static const int na[6]={0,0,1,1,2,2},ns[6]={-1,1,-1,1,-1,1},ua[6]={2,1,0,2,1,0},va[6]={1,2,2,0,0,1};
 const uint8_t* neighbor_masks[6]={nullptr,nullptr,nullptr,nullptr,nullptr,nullptr};
 if(neighbors){neighbor_masks[0]=neighbors->negative_x;neighbor_masks[1]=neighbors->positive_x;neighbor_masks[2]=neighbors->negative_y;neighbor_masks[3]=neighbors->positive_y;neighbor_masks[4]=neighbors->negative_z;neighbor_masks[5]=neighbors->positive_z;}
 uint32_t quads=0;
 for(int f=0;f<6;++f){const int a=na[f],uax=ua[f],vax=va[f],sign=ns[f];
  for(int plane=0;plane<=16;++plane){bool mask[16][16]{};
   for(int v=0;v<16;++v)for(int u=0;u<16;++u){int p[3]={0,0,0};p[a]=sign>0?plane-1:plane;p[uax]=u;p[vax]=v;int n[3]={p[0],p[1],p[2]};n[a]+=sign;const bool current=solid(data,p[0],p[1],p[2]);const bool outside=n[a]<0||n[a]>=16;const bool neighbor_solid=outside&&neighbor_masks[f]&&neighbor_masks[f][u+16*v]!=0;mask[v][u]=current&&(outside?!neighbor_solid:!solid(data,n[0],n[1],n[2]));}
   for(int v=0;v<16;++v)for(int u=0;u<16;++u)if(mask[v][u]){int width=1;while(u+width<16&&mask[v][u+width])++width;int height=1;bool extend=true;while(v+height<16&&extend){for(int k=0;k<width;++k)if(!mask[v+height][u+k]){extend=false;break;}if(extend)++height;}for(int y=0;y<height;++y)for(int x=0;x<width;++x)mask[v+y][u+x]=false;
    if(positions&&indices){uint32_t b=quads*4u;float p0[3]={0,0,0};p0[a]=static_cast<float>(plane);p0[uax]=static_cast<float>(u);p0[vax]=static_cast<float>(v);float p1[3]={p0[0],p0[1],p0[2]},p2[3]={p0[0],p0[1],p0[2]},p3[3]={p0[0],p0[1],p0[2]};p1[uax]+=width;p2[uax]+=width;p2[vax]+=height;p3[vax]+=height;const float* q[4]={p0,p1,p2,p3};for(uint32_t c=0;c<4;++c)for(uint32_t k=0;k<3;++k)positions[(b+c)*3u+k]=q[c][k];uint32_t at=quads*6u;indices[at]=static_cast<uint16_t>(b);indices[at+1]=static_cast<uint16_t>(b+1);indices[at+2]=static_cast<uint16_t>(b+2);indices[at+3]=static_cast<uint16_t>(b);indices[at+4]=static_cast<uint16_t>(b+2);indices[at+5]=static_cast<uint16_t>(b+3);}
    ++quads;
   }
  }
 }
 return quads;
}
}
extern "C" sjhe_mesh_build_status sjhe_chunk_mesh_build_greedy_with_neighbors(const uint8_t* data,uint32_t count,const sjhe_chunk_mesh_neighbors* neighbors,sjhe_chunk_mesh* out,uint32_t vcap,uint32_t icap,uint32_t* rv,uint32_t* ri){
 if(!data||count!=SJHE_CHUNK_MESH_BLOCKS||!out||out->struct_size!=sizeof(*out)||!rv||!ri)return SJHE_MESH_BUILD_INVALID_ARGUMENT;
 if(neighbors&&neighbors->struct_size!=sizeof(*neighbors))return SJHE_MESH_BUILD_INVALID_ARGUMENT;
 const uint32_t quads=greedy_pass(data,neighbors,nullptr,nullptr);*rv=quads*4u;*ri=quads*6u;
 if(*rv>SJHE_CHUNK_MESH_MAX_VERTICES||*ri>SJHE_CHUNK_MESH_MAX_INDICES)return SJHE_MESH_BUILD_CAPACITY_EXCEEDED;
 if(vcap<*rv||icap<*ri||(!out->positions_xyz&&*rv)||(!out->indices&&*ri))return SJHE_MESH_BUILD_BUFFER_TOO_SMALL;
 greedy_pass(data,neighbors,out->positions_xyz,out->indices);out->vertex_count=*rv;out->index_count=*ri;return SJHE_MESH_BUILD_OK;
}
extern "C" sjhe_mesh_build_status sjhe_chunk_mesh_build_greedy(const uint8_t* data,uint32_t count,sjhe_chunk_mesh* out,uint32_t vcap,uint32_t icap,uint32_t* rv,uint32_t* ri){
 return sjhe_chunk_mesh_build_greedy_with_neighbors(data,count,nullptr,out,vcap,icap,rv,ri);
}

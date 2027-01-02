#include "sjhe/renderer/sjhe_frustum.h"
#include <cmath>
namespace {
bool normalize(float* p){float n=std::sqrt(p[0]*p[0]+p[1]*p[1]+p[2]*p[2]);if(!std::isfinite(n)||n<1.0e-7f)return false;for(int i=0;i<4;++i)p[i]/=n;return true;}
}
extern "C" uint32_t sjhe_frustum_build(const float* m,sjhe_frustum* f){
 if(!m||!f)return 0u;for(int i=0;i<16;++i)if(!std::isfinite(m[i]))return 0u;
 // Extract row combinations from a column-major clip matrix.
 const float rows[4][4]={{m[0],m[4],m[8],m[12]},{m[1],m[5],m[9],m[13]},{m[2],m[6],m[10],m[14]},{m[3],m[7],m[11],m[15]}};
 for(int p=0;p<6;++p){int axis=p/2;float sign=(p%2)==0?1.0f:-1.0f;for(int j=0;j<4;++j)f->planes[p][j]=rows[3][j]+sign*rows[axis][j];if(!normalize(f->planes[p]))return 0u;}
 f->struct_size=sizeof(*f);return 1u;
}
extern "C" uint32_t sjhe_frustum_intersects_aabb(const sjhe_frustum* f,const sjhe_aabb* b){
 if(!f||!b||f->struct_size!=sizeof(*f))return 0u;
 for(int i=0;i<3;++i)if(!std::isfinite(b->minimum[i])||!std::isfinite(b->maximum[i])||b->minimum[i]>b->maximum[i])return 0u;
 for(int p=0;p<6;++p){const float* plane=f->planes[p];float x=plane[0]>=0?b->maximum[0]:b->minimum[0];float y=plane[1]>=0?b->maximum[1]:b->minimum[1];float z=plane[2]>=0?b->maximum[2]:b->minimum[2];if(plane[0]*x+plane[1]*y+plane[2]*z+plane[3]<0.0f)return 0u;}
 return 1u;
}

#include "sjhe/renderer/sjhe_frustum.h"
#include <cmath>
namespace {
bool normalize(float* plane) {
    const float length=std::sqrt(plane[0]*plane[0]+plane[1]*plane[1]+plane[2]*plane[2]);
    if(!std::isfinite(length)||length<1.0e-7f)return false;
    for(int i=0;i<4;++i)plane[i]/=length;
    return true;
}
}
extern "C" uint32_t sjhe_frustum_build(const float* matrix,sjhe_frustum* frustum) {
    if(!matrix||!frustum)return 0u;
    for(int i=0;i<16;++i)if(!std::isfinite(matrix[i]))return 0u;
    const float rows[4][4]={
        {matrix[0],matrix[4],matrix[8],matrix[12]},
        {matrix[1],matrix[5],matrix[9],matrix[13]},
        {matrix[2],matrix[6],matrix[10],matrix[14]},
        {matrix[3],matrix[7],matrix[11],matrix[15]}
    };
    for(int p=0;p<6;++p) {
        const int axis=p/2;
        const float sign=(p%2)==0?1.0f:-1.0f;
        for(int j=0;j<4;++j)frustum->planes[p][j]=rows[3][j]+sign*rows[axis][j];
        if(!normalize(frustum->planes[p]))return 0u;
    }
    frustum->struct_size=sizeof(*frustum);
    return 1u;
}
extern "C" uint32_t sjhe_frustum_intersects_aabb(const sjhe_frustum* frustum,const sjhe_aabb* bounds) {
    if(!frustum||!bounds||frustum->struct_size!=sizeof(*frustum))return 0u;
    for(int i=0;i<3;++i) {
        if(!std::isfinite(bounds->minimum[i])||!std::isfinite(bounds->maximum[i])||
           bounds->minimum[i]>bounds->maximum[i])return 0u;
    }
    for(int p=0;p<6;++p) {
        const float* plane=frustum->planes[p];
        const float x=plane[0]>=0?bounds->maximum[0]:bounds->minimum[0];
        const float y=plane[1]>=0?bounds->maximum[1]:bounds->minimum[1];
        const float z=plane[2]>=0?bounds->maximum[2]:bounds->minimum[2];
        if(plane[0]*x+plane[1]*y+plane[2]*z+plane[3]<0.0f)return 0u;
    }
    return 1u;
}

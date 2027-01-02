#include "sjhe/renderer/sjhe_lighting.h"
#include <cmath>
namespace {
bool finite_n(const float* p,unsigned n){if(!p)return false;for(unsigned i=0;i<n;++i)if(!std::isfinite(p[i]))return false;return true;}
bool norm(float* v){float n=std::sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]);if(!std::isfinite(n)||n<=1.0e-7f)return false;v[0]/=n;v[1]/=n;v[2]/=n;return true;}
}
extern "C" sjhe_light_status sjhe_lighting_point(const float* p,const float* normal,const sjhe_point_light* l,float* out){
 if(!finite_n(p,3)||!finite_n(normal,3)||!l||!out||l->struct_size!=sizeof(*l)||!finite_n(l->position,3)||!finite_n(l->ambient_rgba,4)||!finite_n(l->diffuse_rgba,4)||!std::isfinite(l->constant_attenuation)||!std::isfinite(l->linear_attenuation)||!std::isfinite(l->quadratic_attenuation)||!std::isfinite(l->range)||l->constant_attenuation<0||l->linear_attenuation<0||l->quadratic_attenuation<0||l->range<0)return SJHE_LIGHT_INVALID_ARGUMENT;
 float n[3]={normal[0],normal[1],normal[2]},d[3]={l->position[0]-p[0],l->position[1]-p[1],l->position[2]-p[2]};
 float dist=std::sqrt(d[0]*d[0]+d[1]*d[1]+d[2]*d[2]);if(!norm(n))return SJHE_LIGHT_DEGENERATE;
 float att=0.0f;if(dist<=l->range&&norm(d)){float denom=l->constant_attenuation+l->linear_attenuation*dist+l->quadratic_attenuation*dist*dist;if(denom>1.0e-7f)att=1.0f/denom;}
 float ndl=att>0?std::fmax(0.0f,n[0]*d[0]+n[1]*d[1]+n[2]*d[2]):0.0f;
 for(unsigned i=0;i<4;++i){float v=l->ambient_rgba[i]+l->diffuse_rgba[i]*ndl*att;out[i]=std::fmax(0.0f,std::fmin(1.0f,v));}return SJHE_LIGHT_OK;
}

#include "sjhe/renderer/sjhe_render_executor.h"
extern "C" sjhe_executor_status sjhe_render_executor_drain(sjhe_draw_packet_callback callback,void* user,uint32_t max,uint32_t* count){
 if(!callback||!count)return SJHE_EXECUTOR_INVALID_ARGUMENT;
 *count=0u;
 while(max==0u||*count<max){
  sjhe_draw_packet packet{};
  const sjhe_queue_status status=sjhe_render_queue_pop(&packet);
  if(status==SJHE_QUEUE_EMPTY)return SJHE_EXECUTOR_OK;
  if(status!=SJHE_QUEUE_OK)return SJHE_EXECUTOR_CALLBACK_FAILED;
  if(callback(&packet,user)!=SJHE_EXECUTOR_OK)return SJHE_EXECUTOR_CALLBACK_FAILED;
  ++(*count);
 }
 return SJHE_EXECUTOR_OK;
}

#include "sjhe/renderer/sjhe_chunk_mesh_rebuild_scheduler.h"
#include <cstdio>
namespace {
int failures=0;
#define CHECK(x) do { if(!(x)){std::fprintf(stderr,"FAIL %s:%d %s\n",__FILE__,__LINE__,#x);++failures;} } while(0)
sjhe_chunk_mesh_rebuild_request pop(){sjhe_chunk_mesh_rebuild_request r{};r.struct_size=sizeof(r);CHECK(sjhe_chunk_mesh_rebuild_scheduler_pop(&r)==SJHE_MESH_REBUILD_OK);return r;}
void test_priority_fifo(){
 sjhe_chunk_mesh_rebuild_scheduler_clear();
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(10,1,SJHE_MESH_REBUILD_NORMAL)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(20,2,SJHE_MESH_REBUILD_URGENT)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(30,3,SJHE_MESH_REBUILD_HIGH)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(40,4,SJHE_MESH_REBUILD_HIGH)==SJHE_MESH_REBUILD_OK);
 CHECK(pop().section_key==20);CHECK(pop().section_key==30);CHECK(pop().section_key==40);CHECK(pop().section_key==10);
 sjhe_chunk_mesh_rebuild_request r{};r.struct_size=sizeof(r);CHECK(sjhe_chunk_mesh_rebuild_scheduler_pop(&r)==SJHE_MESH_REBUILD_EMPTY);
}
void test_dedup_revision(){
 sjhe_chunk_mesh_rebuild_scheduler_clear();
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(77,1,SJHE_MESH_REBUILD_BACKGROUND)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(88,1,SJHE_MESH_REBUILD_HIGH)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(77,9,SJHE_MESH_REBUILD_URGENT)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_count()==2u);const auto r=pop();
 CHECK(r.section_key==77u&&r.revision==9u&&r.priority==SJHE_MESH_REBUILD_URGENT);CHECK(pop().section_key==88u);
}
void test_validation_cancel_capacity(){
 sjhe_chunk_mesh_rebuild_scheduler_clear();
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(1,1,4)==SJHE_MESH_REBUILD_INVALID_ARGUMENT);
 sjhe_chunk_mesh_rebuild_request bad{};CHECK(sjhe_chunk_mesh_rebuild_scheduler_pop(&bad)==SJHE_MESH_REBUILD_INVALID_ARGUMENT);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(5,2,SJHE_MESH_REBUILD_NORMAL)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_cancel(5)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_cancel(5)==SJHE_MESH_REBUILD_NOT_FOUND);
 for(uint32_t i=0;i<SJHE_CHUNK_MESH_REBUILD_QUEUE_CAPACITY;++i)CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(i,i+1u,SJHE_MESH_REBUILD_BACKGROUND)==SJHE_MESH_REBUILD_OK);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_count()==SJHE_CHUNK_MESH_REBUILD_QUEUE_CAPACITY);
 CHECK(sjhe_chunk_mesh_rebuild_scheduler_enqueue(999,1,SJHE_MESH_REBUILD_NORMAL)==SJHE_MESH_REBUILD_FULL);
 sjhe_chunk_mesh_rebuild_scheduler_clear();CHECK(sjhe_chunk_mesh_rebuild_scheduler_count()==0u);
}
}
int main(){test_priority_fifo();test_dedup_revision();test_validation_cancel_capacity();if(failures){std::fprintf(stderr,"Module 41: %d failure(s)\n",failures);return 1;}std::puts("Module 41 chunk mesh rebuild scheduler tests: checks passed");return 0;}

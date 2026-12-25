#include "elf_soname_patch.h"
#include "elf_defs.h"
#include <elf.h>
#include <stdint.h>
#include <string.h>
static bool range_valid(size_t total,uint64_t off,uint64_t len){return off<=(uint64_t)total&&len<=(uint64_t)total-off;}
bool sj_patch_elf_soname_buffer(void *image,size_t size,const char *replacement){
 if(!image||!replacement||!replacement[0]||size<sizeof(ELF_EHDR))return false;
 unsigned char*b=image; ELF_EHDR e; memcpy(&e,b,sizeof(e));
 if(memcmp(e.e_ident,ELFMAG,SELFMAG)||e.e_ident[EI_DATA]!=ELFDATA2LSB||e.e_ident[EI_VERSION]!=EV_CURRENT||e.e_version!=EV_CURRENT||e.e_ehsize!=sizeof(ELF_EHDR)||e.e_shentsize!=sizeof(ELF_SHDR)||!e.e_shnum||e.e_shoff%__alignof__(ELF_SHDR)||!range_valid(size,e.e_shoff,(uint64_t)e.e_shnum*sizeof(ELF_SHDR)))return false;
#if defined(PLATFORM_64)
 if(e.e_ident[EI_CLASS]!=ELFCLASS64)return false;
#else
 if(e.e_ident[EI_CLASS]!=ELFCLASS32)return false;
#endif
 size_t rl=strlen(replacement);
 for(ELF_HALF i=0;i<e.e_shnum;i++){
  ELF_SHDR s; size_t so=(size_t)e.e_shoff+(size_t)i*sizeof(s); memcpy(&s,b+so,sizeof(s));
  if(s.sh_type!=SHT_DYNAMIC)continue;
  if(s.sh_link>=e.e_shnum||s.sh_entsize!=sizeof(ELF_DYN)||s.sh_offset%__alignof__(ELF_DYN)||!s.sh_size||s.sh_size%sizeof(ELF_DYN)||!range_valid(size,s.sh_offset,s.sh_size))return false;
  ELF_SHDR st; size_t sto=(size_t)e.e_shoff+(size_t)s.sh_link*sizeof(st); memcpy(&st,b+sto,sizeof(st));
  if(st.sh_type!=SHT_STRTAB||!st.sh_size||!range_valid(size,st.sh_offset,st.sh_size))return false;
  size_t count=(size_t)(s.sh_size/sizeof(ELF_DYN));
  for(size_t n=0;n<count;n++){ELF_DYN d;memcpy(&d,b+(size_t)s.sh_offset+n*sizeof(d),sizeof(d));if(d.d_tag==DT_NULL)break;if(d.d_tag!=DT_SONAME)continue;uint64_t off=d.d_un.d_val;if(off>=st.sh_size)return false;char*name=(char*)(b+(size_t)st.sh_offset+(size_t)off);size_t avail=(size_t)(st.sh_size-off);char*end=memchr(name,'\0',avail);if(!end||(size_t)(end-name)!=rl)return false;memcpy(name,replacement,rl);return true;}
 }
 return false;
}

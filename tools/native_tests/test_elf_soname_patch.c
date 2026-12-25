#include "elf_soname_patch.h"
#include "elf_defs.h"
#include <assert.h>
#include <elf.h>
#include <stdio.h>
#include <string.h>
#define SZ 512
#define SH 128
#define DY 320
#define ST 400
static void fixture(unsigned char*b){memset(b,0,SZ);ELF_EHDR e={0};memcpy(e.e_ident,ELFMAG,SELFMAG);
#if defined(PLATFORM_64)
e.e_ident[EI_CLASS]=ELFCLASS64;
#else
e.e_ident[EI_CLASS]=ELFCLASS32;
#endif
e.e_ident[EI_DATA]=ELFDATA2LSB;e.e_ident[EI_VERSION]=EV_CURRENT;e.e_version=EV_CURRENT;e.e_ehsize=sizeof(e);e.e_shoff=SH;e.e_shentsize=sizeof(ELF_SHDR);e.e_shnum=3;memcpy(b,&e,sizeof(e));ELF_SHDR d={0},s={0};d.sh_type=SHT_DYNAMIC;d.sh_offset=DY;d.sh_size=2*sizeof(ELF_DYN);d.sh_entsize=sizeof(ELF_DYN);d.sh_link=2;s.sh_type=SHT_STRTAB;s.sh_offset=ST;s.sh_size=32;memcpy(b+SH+sizeof(ELF_SHDR),&d,sizeof(d));memcpy(b+SH+2*sizeof(ELF_SHDR),&s,sizeof(s));ELF_DYN x[2]={0};x[0].d_tag=DT_SONAME;x[0].d_un.d_val=1;x[1].d_tag=DT_NULL;memcpy(b+DY,x,sizeof(x));memcpy(b+ST+1,"oldname.so",sizeof("oldname.so"));}
int main(void){unsigned char b[SZ];fixture(b);assert(sj_patch_elf_soname_buffer(b,SZ,"newname.so"));assert(!strcmp((char*)b+ST+1,"newname.so"));fixture(b);assert(!sj_patch_elf_soname_buffer(b,SZ,"longer-name.so"));fixture(b);b[EI_MAG0]=0;assert(!sj_patch_elf_soname_buffer(b,SZ,"oldname.so"));fixture(b);ELF_EHDR e;memcpy(&e,b,sizeof(e));e.e_shoff=SZ-1;memcpy(b,&e,sizeof(e));assert(!sj_patch_elf_soname_buffer(b,SZ,"oldname.so"));fixture(b);ELF_SHDR s;memcpy(&s,b+SH+sizeof(s),sizeof(s));s.sh_link=99;memcpy(b+SH+sizeof(s),&s,sizeof(s));assert(!sj_patch_elf_soname_buffer(b,SZ,"oldname.so"));fixture(b);ELF_DYN d;memcpy(&d,b+DY,sizeof(d));d.d_un.d_val=31;memcpy(b+DY,&d,sizeof(d));assert(!sj_patch_elf_soname_buffer(b,SZ,"oldname.so"));fixture(b);memset(b+ST+1,'X',31);assert(!sj_patch_elf_soname_buffer(b,SZ,"oldname.so"));assert(!sj_patch_elf_soname_buffer(NULL,SZ,"oldname.so"));puts("SJExec ELF SONAME native tests: PASS");return 0;}

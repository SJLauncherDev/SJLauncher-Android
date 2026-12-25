#ifndef SJ_ELF_SONAME_PATCH_H
#define SJ_ELF_SONAME_PATCH_H
#include <stdbool.h>
#include <stddef.h>
bool sj_patch_elf_soname_buffer(void *image, size_t image_size, const char *replacement);
#endif

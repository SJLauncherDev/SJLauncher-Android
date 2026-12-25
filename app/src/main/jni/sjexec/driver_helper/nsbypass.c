//
// Created by maks on 05.06.2023.
//
#include "nsbypass.h"
#include "elf_soname_patch.h"
#include "android_namespace_func.h"
#include <dlfcn.h>
#include <android/dlext.h>
#include <android/log.h>
#include <sys/mman.h>
#include <sys/user.h>
#include <string.h>
#include <stdio.h>
#include <linux/limits.h>
#include <errno.h>
#include <unistd.h>
#include <asm/unistd.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <elf.h>
#include <elf_defs.h>
#include <inttypes.h>
#include <stdint.h>
#include <limits.h>

#ifndef MFD_CLOEXEC
#define MFD_CLOEXEC 0x0001U
#endif

#define TAG __FILE_NAME__
#include <log.h>

/* Library search path */
#ifdef PLATFORM_64
#define SEARCH_PATH "/system/lib64"
#define LINKER_SEARCH_PATH "/system/lib64:/vendor/lib64:/system_ext/lib64"
#else
#define SEARCH_PATH "/system/lib"
#define LINKER_SEARCH_PATH "/system/lib:/vendor/lib:/system_ext/lib"
#endif

struct android_namespace_t *linker_ns_load(const char* lib_search_path, const char* name) {
    android_ldfuncs_t ldfuncs;
    if (lib_search_path == NULL || name == NULL || name[0] == '\0') {
        LOGE("Invalid namespace name or library search path");
        return NULL;
    }

    if (!locate_namespace_funcs(&ldfuncs) ||
        ldfuncs.create_namespace == NULL ||
        ldfuncs.link_namespaces == NULL) {
        LOGE("Unable to resolve Android namespace functions");
        return NULL;
    }

    printf("SJExec: creating new namespace %s : %s\\n", name, lib_search_path);

    struct android_namespace_t *ns = ldfuncs.create_namespace(
            name,
            lib_search_path,
            LINKER_SEARCH_PATH,
            3 /* TYPE_SHARED | TYPE_ISOLATED */,
            "/system/:/system_ext/:/data/:/vendor/:/apex/",
            NULL);

    if (ns == NULL) {
        LOGE("android_create_namespace failed for %s", name);
        if (ldfuncs.dl_handle != NULL && ldfuncs.close != NULL) {
            ldfuncs.close(ldfuncs.dl_handle);
        }
        return NULL;
    }

    const char* shared_library_groups[] = {
            "ld-android.so",
            "libnativeloader.so",
            "libnativeloader_lazy.so"
    };
    for (size_t i = 0; i < sizeof(shared_library_groups) / sizeof(shared_library_groups[0]); ++i) {
        if (!ldfuncs.link_namespaces(ns, NULL, shared_library_groups[i])) {
            LOGE("android_link_namespaces failed for %s", shared_library_groups[i]);
            if (ldfuncs.dl_handle != NULL && ldfuncs.close != NULL) {
                ldfuncs.close(ldfuncs.dl_handle);
            }
            return NULL;
        }
    }

    if (ldfuncs.dl_handle != NULL && ldfuncs.close != NULL) {
        ldfuncs.close(ldfuncs.dl_handle);
    }
    return ns;
}

void* linker_ns_dlopen(struct android_namespace_t *namespace, const char* name, int flag) {
    if (namespace == NULL || name == NULL || name[0] == '\0') {
        LOGE("Invalid namespace or library name for android_dlopen_ext");
        return NULL;
    }

    android_dlextinfo dlextinfo = {0};
    dlextinfo.flags = ANDROID_DLEXT_USE_NAMESPACE;
    dlextinfo.library_namespace = namespace;
    return android_dlopen_ext(name, flag, &dlextinfo);
}

static bool read_fully(int fd,char*dst,size_t size){size_t done=0;while(done<size){size_t rem=size-done;size_t chunk=rem>(size_t)SSIZE_MAX?(size_t)SSIZE_MAX:rem;ssize_t n=read(fd,dst+done,chunk);if(n<0&&errno==EINTR)continue;if(n<=0)return false;done+=(size_t)n;}return true;}
bool patch_elf_soname(int patchfd,int realfd,size_t size,const char*patchname){if(patchfd<0||realfd<0||!size||!patchname||!patchname[0])return false;char*target=mmap(NULL,size,PROT_READ|PROT_WRITE,MAP_SHARED,patchfd,0);if(target==MAP_FAILED)return false;bool ok=read_fully(realfd,target,size)&&sj_patch_elf_soname_buffer(target,size,patchname);munmap(target,size);return ok;}

void* linker_ns_dlopen_unique(struct android_namespace_t *namespace,
                              const char* tmpdir,
                              const char* name,
                              const char* patch_name,
                              int flags) {
    if (namespace == NULL || tmpdir == NULL || tmpdir[0] == '\0' ||
        name == NULL || name[0] == '\0' ||
        patch_name == NULL || patch_name[0] == '\0') {
        LOGE("Invalid argument for unique namespace library load");
        return NULL;
    }

    int pagesize = getpagesize();
    if (pagesize <= 0) return NULL;

    char pathbuf[PATH_MAX];
    char fallback_path[PATH_MAX] = {0};
    static uint32_t patchid;
    int patch_fd = -1;
    int real_fd = -1;
    bool fallback_file = false;
    size_t fsize;
    size_t totalsize;

    int path_len = snprintf(pathbuf, sizeof(pathbuf), "%s/%s", SEARCH_PATH, name);
    if (path_len < 0 || (size_t) path_len >= sizeof(pathbuf)) {
        LOGE("Original library path is too long");
        return NULL;
    }

    real_fd = open(pathbuf, O_RDONLY | O_CLOEXEC);
    if (real_fd == -1) {
        LOGE("Failed to open original library: %s", pathbuf);
        return NULL;
    }

    struct stat64 real_stat;
    if (fstat64(real_fd, &real_stat) != 0 || real_stat.st_size <= 0 ||
        (uint64_t) real_stat.st_size > (uint64_t) SIZE_MAX) {
        goto fail_real;
    }

    fsize = (size_t) real_stat.st_size;
    size_t page_size = (size_t) pagesize;
    if ((page_size & (page_size - 1)) != 0 ||
        fsize > SIZE_MAX - (page_size - 1)) {
        goto fail_real;
    }
    totalsize = (fsize + page_size - 1) & ~(page_size - 1);
    if ((uint64_t) totalsize > (uint64_t) INT64_MAX) goto fail_real;

#if defined(__NR_memfd_create)
    patch_fd = (int) syscall(__NR_memfd_create, patch_name, MFD_CLOEXEC);
#endif
    if (patch_fd == -1) {
        uint32_t id = __sync_fetch_and_add(&patchid, 1);
        path_len = snprintf(fallback_path, sizeof(fallback_path),
                            "%s/sjexec-soname-%" PRIu32, tmpdir, id);
        if (path_len < 0 || (size_t) path_len >= sizeof(fallback_path)) goto fail_real;

        patch_fd = open(fallback_path, O_CREAT | O_EXCL | O_RDWR | O_CLOEXEC,
                        S_IRUSR | S_IWUSR);
        if (patch_fd == -1) goto fail_real;
        fallback_file = true;
    }

    if (ftruncate64(patch_fd, (off64_t) totalsize) == -1) goto fail_both;

    bool patch_result = patch_elf_soname(patch_fd, real_fd, fsize, patch_name);
    close(real_fd);
    real_fd = -1;
    if (!patch_result) {
        LOGE("Failed to apply SONAME patch: %s", patch_name);
        goto fail_both;
    }

    android_dlextinfo extinfo = {0};
    extinfo.flags = ANDROID_DLEXT_USE_NAMESPACE | ANDROID_DLEXT_USE_LIBRARY_FD;
    extinfo.library_fd = patch_fd;
    extinfo.library_namespace = namespace;

    /* The caller owns patch_fd; close it after the synchronous linker call. */
    void* handle = android_dlopen_ext(patch_name, flags, &extinfo);

    close(patch_fd);
    patch_fd = -1;
    if (fallback_file) unlink(fallback_path);
    return handle;

fail_both:
    if (patch_fd >= 0) close(patch_fd);
    if (fallback_file) unlink(fallback_path);
fail_real:
    if (real_fd >= 0) close(real_fd);
    return NULL;
}

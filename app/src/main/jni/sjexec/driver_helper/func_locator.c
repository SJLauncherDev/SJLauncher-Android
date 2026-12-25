//
// Created by maks on 11.05.2026.
//

#include "android_namespace_func.h"
#include "fake_dlfcn.h"
#include <elf_defs.h>
#include <dlfcn.h>

#define TAG __FILE_NAME__
#include <log.h>

typedef void* (*dlsym_impl)(void* handle, const char* proc);

static bool load_symbols(dlsym_impl idlsym, void* handle, android_ldfuncs_t* funcs) {
    funcs->create_namespace = idlsym(handle, "android_create_namespace");
    funcs->link_namespaces = idlsym(handle, "android_link_namespaces");
    bool res = funcs->create_namespace && funcs->link_namespaces;
    LOGI("load_symbols res: %i", res);
    return res;
}

static void reset_funcs(android_ldfuncs_t* funcs) {
    funcs->dl_handle = NULL;
    funcs->close = NULL;
    funcs->create_namespace = NULL;
    funcs->link_namespaces = NULL;
}

static void* fakel_locate_libdl_android() {
#ifdef PLATFORM_64
    void* linker_handle = fake_dlopen("linker64", 0);
#else
    void* linker_handle = fake_dlopen("linker", 0);
#endif
    if(!linker_handle) {
        LOGE("fakel failed to find linker in VA space");
        return NULL;
    }

    loader_dlopen_t loader_dlopen = fake_dlsym(linker_handle, "__loader_dlopen");
    if(!loader_dlopen) {
        LOGE("fakel failed to find loader_dlopen entrypoint");
        fake_dlclose(linker_handle);
        return NULL;
    }

    fake_dlclose(linker_handle);
    void* dl_android = loader_dlopen("libdl_android.so", RTLD_NOW, &dlopen);
    if(!dl_android) {
        LOGE("fakel failed to load libdl_android: %s", dlerror());
    }
    return dl_android;
}

#ifdef USE_ARM64_LOCATOR
extern void* arm64l_locate_libdl_android(void);
#endif

bool locate_namespace_funcs(android_ldfuncs_t* funcs) {
    if(funcs == NULL) return false;
    reset_funcs(funcs);

    void* handle = NULL;
#ifdef USE_ARM64_LOCATOR
    handle = arm64l_locate_libdl_android();
    if(handle) {
        funcs->dl_handle = handle;
        funcs->close = dlclose;
        if(load_symbols(dlsym, handle, funcs)) return true;
        dlclose(handle);
        reset_funcs(funcs);
    }
#endif

    handle = fakel_locate_libdl_android();
    if(handle) {
        funcs->dl_handle = handle;
        funcs->close = dlclose;
        if(load_symbols(dlsym, handle, funcs)) return true;
        dlclose(handle);
        reset_funcs(funcs);
    }

    handle = fake_dlopen("libdl_android.so", 0);
    if(handle) {
        bool loaded = load_symbols(fake_dlsym, handle, funcs);
        /* fake_dlopen stores copied ELF sections, not a referenced library. */
        fake_dlclose(handle);
        if(loaded) return true;
        reset_funcs(funcs);
    }
    return false;
}

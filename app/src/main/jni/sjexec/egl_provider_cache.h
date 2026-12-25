#ifndef SJEXEC_EGL_PROVIDER_CACHE_H
#define SJEXEC_EGL_PROVIDER_CACHE_H

#include <stdbool.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef void* (*sj_egl_provider_open_fn)(const char* path, bool use_bypass, void* user_data);

/*
 * Successful provider handles are intentionally retained for process lifetime:
 * callers may keep function pointers after the active provider changes.
 */
bool sj_egl_provider_configure(const char* path, bool use_bypass,
                               sj_egl_provider_open_fn open_provider, void* user_data);
void* sj_egl_provider_acquire_current(void);

#ifdef __cplusplus
}
#endif

#endif

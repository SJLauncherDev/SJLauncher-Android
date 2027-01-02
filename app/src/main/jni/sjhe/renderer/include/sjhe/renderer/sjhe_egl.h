#ifndef SJHE_EGL_H
#define SJHE_EGL_H

#include <stdint.h>
#include "sjhe/renderer/sjhe_renderer.h"

#ifdef __cplusplus
extern "C" {
#endif

typedef enum sjhe_egl_status {
    SJHE_EGL_OK = 0,
    SJHE_EGL_INVALID_ARGUMENT = 1,
    SJHE_EGL_INVALID_STATE = 2,
    SJHE_EGL_UNSUPPORTED = 3,
    SJHE_EGL_INITIALIZATION_FAILED = 4,
    SJHE_EGL_CONFIG_FAILED = 5,
    SJHE_EGL_CONTEXT_FAILED = 6,
    SJHE_EGL_SURFACE_FAILED = 7,
    SJHE_EGL_CONTEXT_LOST = 8
} sjhe_egl_status;

typedef struct sjhe_egl_info {
    uint32_t struct_size;
    uint32_t gles_major;
    uint32_t width;
    uint32_t height;
    uint32_t display_initialized;
    uint32_t context_created;
    uint32_t window_surface_created;
    uint32_t current_on_calling_thread;
} sjhe_egl_info;

/* Android implementation. The native window is borrowed and must outlive destroy(). */
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_create(
        uintptr_t borrowed_native_window, uint32_t gles_major);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_make_current(void);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_clear_current(void);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_resize(uint32_t width, uint32_t height);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_begin_frame(float red, float green, float blue, float alpha);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_end_frame(void);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_swap_buffers(void);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_get_info(sjhe_egl_info* info);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_destroy(void);
SJHE_RENDERER_API const char* sjhe_egl_status_string(sjhe_egl_status status);

#ifdef __cplusplus
}
#endif
#endif

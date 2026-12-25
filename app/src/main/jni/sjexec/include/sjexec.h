//
// Created by maks on 30.06.2026.
//

#ifndef SJLAUNCHER_SJEXEC_H
#define SJLAUNCHER_SJEXEC_H

#include <stdbool.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct {
    int force_gles_context;
    int override_major_version;
    int disp_width;
    int disp_height;
    float disp_hz;
} sjexec_renderspec_t;

extern sjexec_renderspec_t sjexec_renderspec;
extern const char* sjexec_native_dir;

void* sjexec_acq_vulkan_handle(void);
void* sjexec_acq_egl_handle(void);
void sjexec_make_bigcore_affine(void);

#ifdef __cplusplus
}
#endif

#endif // SJLAUNCHER_SJEXEC_H

#ifndef SJHE_EXEC_H
#define SJHE_EXEC_H
#include <stdint.h>
#if defined(__GNUC__)
#define SJHE_EXEC_API __attribute__((visibility("default")))
#else
#define SJHE_EXEC_API
#endif
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_EXEC_ABI_VERSION 1u
typedef enum sjhe_exec_status { SJHE_EXEC_STATUS_OK=0, SJHE_EXEC_STATUS_INVALID_ARGUMENT=1, SJHE_EXEC_STATUS_INVALID_STATE=2 } sjhe_exec_status;
typedef struct sjhe_exec_render_spec {
 uint32_t struct_size;
 int32_t force_gles_context;
 int32_t override_major_version;
 int32_t display_width;
 int32_t display_height;
 float display_refresh_rate;
} sjhe_exec_render_spec;
SJHE_EXEC_API uint32_t sjhe_exec_get_abi_version(void);
SJHE_EXEC_API sjhe_exec_status sjhe_exec_configure_render_spec(const sjhe_exec_render_spec* spec);
SJHE_EXEC_API sjhe_exec_status sjhe_exec_get_render_spec(sjhe_exec_render_spec* spec);
SJHE_EXEC_API sjhe_exec_status sjhe_exec_apply_bigcore_affinity(void);
SJHE_EXEC_API const char* sjhe_exec_status_string(sjhe_exec_status status);
#ifdef __cplusplus
}
#endif
#endif

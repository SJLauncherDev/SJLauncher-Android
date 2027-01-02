#ifndef SJHE_PLATFORM_H
#define SJHE_PLATFORM_H
#include <stdint.h>
#if defined(__GNUC__)
#define SJHE_PLATFORM_API __attribute__((visibility("default")))
#else
#define SJHE_PLATFORM_API
#endif
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_PLATFORM_ABI_VERSION 1u
typedef enum sjhe_platform_status {
 SJHE_PLATFORM_STATUS_OK=0, SJHE_PLATFORM_STATUS_INVALID_ARGUMENT=1,
 SJHE_PLATFORM_STATUS_INVALID_STATE=2, SJHE_PLATFORM_STATUS_UNSUPPORTED=3
} sjhe_platform_status;
typedef enum sjhe_platform_state {
 SJHE_PLATFORM_STATE_UNINITIALIZED=0, SJHE_PLATFORM_STATE_READY=1,
 SJHE_PLATFORM_STATE_SURFACE_ATTACHED=2, SJHE_PLATFORM_STATE_SHUTDOWN=3
} sjhe_platform_state;
typedef struct sjhe_platform_info {
 uint32_t struct_size, android_api_level;
 uint32_t vulkan_available, vulkan_api_version;
 uint32_t opengles_available, opengles_major, opengles_minor;
 uint32_t egl_available, native_window_available;
} sjhe_platform_info;
/* Host supplies probe results; this module validates/stores, but does not probe hardware. */
SJHE_PLATFORM_API uint32_t sjhe_platform_get_abi_version(void);
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_initialize(const sjhe_platform_info* info);
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_update_info(const sjhe_platform_info* info);
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_get_info(sjhe_platform_info* info);
/* Window token is borrowed: SJHE never acquires, releases or dereferences it. */
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_attach_window(uintptr_t borrowed_window);
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_detach_window(void);
/* Records positive dimensions reported by the attached Android Surface owner. */
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_update_surface_size(uint32_t width, uint32_t height);
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_get_surface_size(uint32_t* width, uint32_t* height);
SJHE_PLATFORM_API sjhe_platform_status sjhe_platform_shutdown(void);
SJHE_PLATFORM_API sjhe_platform_state sjhe_platform_get_state(void);
SJHE_PLATFORM_API const char* sjhe_platform_status_string(sjhe_platform_status status);
#ifdef __cplusplus
}
#endif
#endif

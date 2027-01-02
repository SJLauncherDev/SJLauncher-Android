#ifndef SJHE_RENDERER_H
#define SJHE_RENDERER_H
#include <stdint.h>
#if defined(__GNUC__)
#define SJHE_RENDERER_API __attribute__((visibility("default")))
#else
#define SJHE_RENDERER_API
#endif
#ifdef __cplusplus
extern "C" {
#endif
#define SJHE_RENDERER_ABI_VERSION 1u
typedef enum sjhe_render_backend {
 SJHE_RENDER_BACKEND_AUTO=0, SJHE_RENDER_BACKEND_VULKAN=1,
 SJHE_RENDER_BACKEND_OPENGL_ES=2, SJHE_RENDER_BACKEND_COMPATIBILITY=3
} sjhe_render_backend;
typedef enum sjhe_render_status {
 SJHE_RENDER_STATUS_OK=0, SJHE_RENDER_STATUS_INVALID_ARGUMENT=1,
 SJHE_RENDER_STATUS_UNSUPPORTED_BACKEND=2
} sjhe_render_status;
typedef struct sjhe_render_capabilities {
 uint32_t struct_size, vulkan_available, opengles_available, compatibility_available;
 uint32_t vulkan_api_version, opengles_major, opengles_minor;
} sjhe_render_capabilities;
typedef struct sjhe_render_selection {
 uint32_t struct_size;
 sjhe_render_backend requested_backend, selected_backend;
 sjhe_render_status status;
} sjhe_render_selection;
/* AUTO priority: Vulkan, OpenGL ES, Compatibility. Explicit requests are strict. */
SJHE_RENDERER_API uint32_t sjhe_renderer_get_abi_version(void);
SJHE_RENDERER_API sjhe_render_status sjhe_renderer_select_backend(
 sjhe_render_backend requested, const sjhe_render_capabilities* capabilities,
 sjhe_render_selection* selection);
SJHE_RENDERER_API const char* sjhe_renderer_backend_name(sjhe_render_backend backend);
SJHE_RENDERER_API const char* sjhe_renderer_status_string(sjhe_render_status status);
#ifdef __cplusplus
}
#endif
#endif

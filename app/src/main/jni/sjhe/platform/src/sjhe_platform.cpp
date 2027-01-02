#include "sjhe/platform/sjhe_platform.h"
#include <mutex>
namespace {
std::mutex g_mutex;
sjhe_platform_info g_info = {};
sjhe_platform_state g_state = SJHE_PLATFORM_STATE_UNINITIALIZED;
uintptr_t g_window = 0;
uint32_t g_surface_width = 0;
uint32_t g_surface_height = 0;
bool valid(const sjhe_platform_info* p) {
 if (p == nullptr || p->struct_size < sizeof(sjhe_platform_info)) return false;
 if (p->vulkan_available > 1u || p->opengles_available > 1u
     || p->egl_available > 1u || p->native_window_available > 1u) return false;
 if (p->vulkan_available == 0u && p->vulkan_api_version != 0u) return false;
 if (p->opengles_available == 0u && (p->opengles_major != 0u || p->opengles_minor != 0u)) return false;
 if (p->opengles_available != 0u && p->opengles_major == 0u) return false;
 return true;
}
void copy_info(sjhe_platform_info* dst, const sjhe_platform_info& src) {
 *dst = src;
 dst->struct_size = sizeof(sjhe_platform_info);
}
}
extern "C" {
uint32_t sjhe_platform_get_abi_version(void) { return SJHE_PLATFORM_ABI_VERSION; }
sjhe_platform_status sjhe_platform_initialize(const sjhe_platform_info* info) {
 if (!valid(info)) return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state == SJHE_PLATFORM_STATE_READY || g_state == SJHE_PLATFORM_STATE_SURFACE_ATTACHED)
  return SJHE_PLATFORM_STATUS_INVALID_STATE;
 copy_info(&g_info, *info); g_window = 0; g_surface_width = 0; g_surface_height = 0; g_state = SJHE_PLATFORM_STATE_READY;
 return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_status sjhe_platform_update_info(const sjhe_platform_info* info) {
 if (!valid(info)) return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state != SJHE_PLATFORM_STATE_READY) return SJHE_PLATFORM_STATUS_INVALID_STATE;
 copy_info(&g_info, *info); return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_status sjhe_platform_get_info(sjhe_platform_info* info) {
 if (info == nullptr || info->struct_size < sizeof(sjhe_platform_info))
  return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state == SJHE_PLATFORM_STATE_UNINITIALIZED || g_state == SJHE_PLATFORM_STATE_SHUTDOWN)
  return SJHE_PLATFORM_STATUS_INVALID_STATE;
 copy_info(info, g_info); return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_status sjhe_platform_attach_window(uintptr_t window) {
 if (window == 0u) return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state != SJHE_PLATFORM_STATE_READY) return SJHE_PLATFORM_STATUS_INVALID_STATE;
 if (g_info.native_window_available == 0u) return SJHE_PLATFORM_STATUS_UNSUPPORTED;
 g_window = window; g_surface_width = 0; g_surface_height = 0; g_state = SJHE_PLATFORM_STATE_SURFACE_ATTACHED;
 return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_status sjhe_platform_detach_window(void) {
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state != SJHE_PLATFORM_STATE_SURFACE_ATTACHED) return SJHE_PLATFORM_STATUS_INVALID_STATE;
 g_window = 0; g_surface_width = 0; g_surface_height = 0; g_state = SJHE_PLATFORM_STATE_READY; return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_status sjhe_platform_update_surface_size(uint32_t width, uint32_t height) {
 if (width == 0u || height == 0u) return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state != SJHE_PLATFORM_STATE_SURFACE_ATTACHED) return SJHE_PLATFORM_STATUS_INVALID_STATE;
 g_surface_width = width; g_surface_height = height; return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_status sjhe_platform_get_surface_size(uint32_t* width, uint32_t* height) {
 if (width == nullptr || height == nullptr) return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state != SJHE_PLATFORM_STATE_SURFACE_ATTACHED || g_surface_width == 0u || g_surface_height == 0u)
  return SJHE_PLATFORM_STATUS_INVALID_STATE;
 *width = g_surface_width; *height = g_surface_height; return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_status sjhe_platform_shutdown(void) {
 std::lock_guard<std::mutex> lock(g_mutex);
 if (g_state == SJHE_PLATFORM_STATE_UNINITIALIZED || g_state == SJHE_PLATFORM_STATE_SHUTDOWN)
  return SJHE_PLATFORM_STATUS_INVALID_STATE;
 g_window = 0; g_surface_width = 0; g_surface_height = 0; g_info = {}; g_state = SJHE_PLATFORM_STATE_SHUTDOWN;
 return SJHE_PLATFORM_STATUS_OK;
}
sjhe_platform_state sjhe_platform_get_state(void) {
 std::lock_guard<std::mutex> lock(g_mutex); return g_state;
}
const char* sjhe_platform_status_string(sjhe_platform_status s) {
 switch (s) {
  case SJHE_PLATFORM_STATUS_OK: return "ok";
  case SJHE_PLATFORM_STATUS_INVALID_ARGUMENT: return "invalid_argument";
  case SJHE_PLATFORM_STATUS_INVALID_STATE: return "invalid_state";
  case SJHE_PLATFORM_STATUS_UNSUPPORTED: return "unsupported";
  default: return "unknown_status";
 }
}
}

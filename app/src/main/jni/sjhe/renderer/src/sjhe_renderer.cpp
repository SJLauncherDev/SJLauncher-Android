#include "sjhe/renderer/sjhe_renderer.h"
namespace {
bool available(sjhe_render_backend backend, const sjhe_render_capabilities& caps) {
 switch (backend) {
  case SJHE_RENDER_BACKEND_VULKAN: return caps.vulkan_available == 1u;
  case SJHE_RENDER_BACKEND_OPENGL_ES: return caps.opengles_available == 1u;
  case SJHE_RENDER_BACKEND_COMPATIBILITY: return caps.compatibility_available == 1u;
  default: return false;
 }
}
sjhe_render_backend automatic(const sjhe_render_capabilities& caps) {
 if (available(SJHE_RENDER_BACKEND_VULKAN,caps)) return SJHE_RENDER_BACKEND_VULKAN;
 if (available(SJHE_RENDER_BACKEND_OPENGL_ES,caps)) return SJHE_RENDER_BACKEND_OPENGL_ES;
 if (available(SJHE_RENDER_BACKEND_COMPATIBILITY,caps)) return SJHE_RENDER_BACKEND_COMPATIBILITY;
 return SJHE_RENDER_BACKEND_AUTO;
}
}
extern "C" {
uint32_t sjhe_renderer_get_abi_version(void) { return SJHE_RENDERER_ABI_VERSION; }
sjhe_render_status sjhe_renderer_select_backend(sjhe_render_backend requested,
 const sjhe_render_capabilities* caps, sjhe_render_selection* selection) {
 if (caps == nullptr || selection == nullptr ||
     caps->struct_size < sizeof(sjhe_render_capabilities) ||
     selection->struct_size < sizeof(sjhe_render_selection))
  return SJHE_RENDER_STATUS_INVALID_ARGUMENT;
 if (requested < SJHE_RENDER_BACKEND_AUTO || requested > SJHE_RENDER_BACKEND_COMPATIBILITY)
  return SJHE_RENDER_STATUS_INVALID_ARGUMENT;
 const sjhe_render_backend selected = requested == SJHE_RENDER_BACKEND_AUTO
  ? automatic(*caps) : (available(requested,*caps) ? requested : SJHE_RENDER_BACKEND_AUTO);
 selection->requested_backend=requested;
 selection->selected_backend=selected;
 selection->status=selected==SJHE_RENDER_BACKEND_AUTO
  ? SJHE_RENDER_STATUS_UNSUPPORTED_BACKEND : SJHE_RENDER_STATUS_OK;
 return selection->status;
}
const char* sjhe_renderer_backend_name(sjhe_render_backend backend) {
 switch(backend) {
  case SJHE_RENDER_BACKEND_AUTO:return "auto";
  case SJHE_RENDER_BACKEND_VULKAN:return "vulkan";
  case SJHE_RENDER_BACKEND_OPENGL_ES:return "opengles";
  case SJHE_RENDER_BACKEND_COMPATIBILITY:return "compatibility";
  default:return "unknown";
 }
}
const char* sjhe_renderer_status_string(sjhe_render_status status) {
 switch(status) {
  case SJHE_RENDER_STATUS_OK:return "ok";
  case SJHE_RENDER_STATUS_INVALID_ARGUMENT:return "invalid_argument";
  case SJHE_RENDER_STATUS_UNSUPPORTED_BACKEND:return "unsupported_backend";
  default:return "unknown_status";
 }
}
}

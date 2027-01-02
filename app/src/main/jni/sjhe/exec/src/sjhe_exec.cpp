#include "sjhe/exec/sjhe_exec.h"
#include "sjexec.h"
#include <mutex>
namespace {
std::mutex g_mutex;
bool g_configured = false;
bool valid(const sjhe_exec_render_spec* p) {
 if (p == nullptr || p->struct_size < sizeof(sjhe_exec_render_spec)) return false;
 if ((p->force_gles_context != 0 && p->force_gles_context != 1)
     || p->override_major_version < 0 || p->display_width < 0 || p->display_height < 0
     || p->display_refresh_rate < 0.0f) return false;
 return (p->display_width == 0) == (p->display_height == 0);
}
void copy_out(sjhe_exec_render_spec* out) {
 out->struct_size = sizeof(sjhe_exec_render_spec);
 out->force_gles_context = sjexec_renderspec.force_gles_context;
 out->override_major_version = sjexec_renderspec.override_major_version;
 out->display_width = sjexec_renderspec.disp_width;
 out->display_height = sjexec_renderspec.disp_height;
 out->display_refresh_rate = sjexec_renderspec.disp_hz;
}
}
extern "C" {
uint32_t sjhe_exec_get_abi_version(void) { return SJHE_EXEC_ABI_VERSION; }
sjhe_exec_status sjhe_exec_configure_render_spec(const sjhe_exec_render_spec* p) {
 if (!valid(p)) return SJHE_EXEC_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 sjexec_renderspec.force_gles_context = p->force_gles_context;
 sjexec_renderspec.override_major_version = p->override_major_version;
 sjexec_renderspec.disp_width = p->display_width;
 sjexec_renderspec.disp_height = p->display_height;
 sjexec_renderspec.disp_hz = p->display_refresh_rate;
 g_configured = true;
 return SJHE_EXEC_STATUS_OK;
}
sjhe_exec_status sjhe_exec_get_render_spec(sjhe_exec_render_spec* p) {
 if (p == nullptr || p->struct_size < sizeof(sjhe_exec_render_spec)) return SJHE_EXEC_STATUS_INVALID_ARGUMENT;
 std::lock_guard<std::mutex> lock(g_mutex);
 if (!g_configured) return SJHE_EXEC_STATUS_INVALID_STATE;
 copy_out(p);
 return SJHE_EXEC_STATUS_OK;
}
sjhe_exec_status sjhe_exec_apply_bigcore_affinity(void) {
 std::lock_guard<std::mutex> lock(g_mutex);
 if (!g_configured) return SJHE_EXEC_STATUS_INVALID_STATE;
 sjexec_make_bigcore_affine();
 return SJHE_EXEC_STATUS_OK;
}
const char* sjhe_exec_status_string(sjhe_exec_status s) {
 switch (s) {
  case SJHE_EXEC_STATUS_OK: return "ok";
  case SJHE_EXEC_STATUS_INVALID_ARGUMENT: return "invalid_argument";
  case SJHE_EXEC_STATUS_INVALID_STATE: return "invalid_state";
  default: return "unknown_status";
 }
}
}

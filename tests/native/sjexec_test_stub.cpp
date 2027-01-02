#include "sjexec.h"

sjexec_renderspec_t sjexec_renderspec = {};
const char* sjexec_native_dir = nullptr;

extern "C" void* sjexec_acq_vulkan_handle(void) { return nullptr; }
extern "C" void* sjexec_acq_egl_handle(void) { return nullptr; }
extern "C" void sjexec_make_bigcore_affine(void) {}

#ifndef SJLAUNCHER_MOJOEXEC_COMPAT_H
#define SJLAUNCHER_MOJOEXEC_COMPAT_H

/*
 * Compatibility surface for the MojoLauncher GLFW Android backend.
 * SJExec is SJLauncher's in-tree implementation of the same render-spec,
 * EGL/Vulkan handle and big-core-affinity hooks.
 */
#include <sjexec.h>

typedef sjexec_renderspec_t mojoexec_renderspec_t;

#define mojoexec_renderspec sjexec_renderspec
#define mojoexec_acq_vulkan_handle sjexec_acq_vulkan_handle
#define mojoexec_acq_egl_handle sjexec_acq_egl_handle
#define mojoexec_make_bigcore_affine sjexec_make_bigcore_affine

#endif /* SJLAUNCHER_MOJOEXEC_COMPAT_H */

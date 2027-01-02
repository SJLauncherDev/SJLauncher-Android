#include "sjhe/renderer/sjhe_egl.h"

#include <mutex>

#if defined(__ANDROID__)
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <android/native_window.h>
#include <GLES2/gl2.h>
#endif

namespace {
std::mutex g_mutex;
#if defined(__ANDROID__)
EGLDisplay g_display = EGL_NO_DISPLAY;
EGLContext g_context = EGL_NO_CONTEXT;
EGLSurface g_surface = EGL_NO_SURFACE;
uint32_t g_major = 0;
uint32_t g_width = 0;
uint32_t g_height = 0;
bool g_current = false;
bool g_frame_open = false;
#endif
}

extern "C" {

sjhe_egl_status sjhe_egl_create(uintptr_t borrowed_window, uint32_t gles_major) {
    if (borrowed_window == 0u || (gles_major != 2u && gles_major != 3u)) {
        return SJHE_EGL_INVALID_ARGUMENT;
    }
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display != EGL_NO_DISPLAY || g_context != EGL_NO_CONTEXT
            || g_surface != EGL_NO_SURFACE) return SJHE_EGL_INVALID_STATE;

    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display == EGL_NO_DISPLAY) return SJHE_EGL_INITIALIZATION_FAILED;
    EGLint major = 0, minor = 0;
    if (eglInitialize(display, &major, &minor) != EGL_TRUE) {
        return SJHE_EGL_INITIALIZATION_FAILED;
    }

    const EGLint renderable = gles_major == 3u ? EGL_OPENGL_ES3_BIT_KHR : EGL_OPENGL_ES2_BIT;
    const EGLint attributes[] = {
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RENDERABLE_TYPE, renderable,
        EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
        EGL_NONE
    };
    EGLConfig config = nullptr;
    EGLint count = 0;
    if (eglChooseConfig(display, attributes, &config, 1, &count) != EGL_TRUE || count < 1) {
        eglTerminate(display);
        return SJHE_EGL_CONFIG_FAILED;
    }

    const EGLint context_attributes[] = {
        EGL_CONTEXT_CLIENT_VERSION, static_cast<EGLint>(gles_major), EGL_NONE
    };
    EGLContext context = eglCreateContext(display, config, EGL_NO_CONTEXT, context_attributes);
    if (context == EGL_NO_CONTEXT) {
        eglTerminate(display);
        return SJHE_EGL_CONTEXT_FAILED;
    }

    EGLSurface surface = eglCreateWindowSurface(display, config,
            reinterpret_cast<ANativeWindow*>(borrowed_window), nullptr);
    if (surface == EGL_NO_SURFACE) {
        eglDestroyContext(display, context);
        eglTerminate(display);
        return SJHE_EGL_SURFACE_FAILED;
    }

    g_display = display;
    g_context = context;
    g_surface = surface;
    g_major = gles_major;
    g_width = 0;
    g_height = 0;
    g_current = false;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_make_current(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_context == EGL_NO_CONTEXT
            || g_surface == EGL_NO_SURFACE) return SJHE_EGL_INVALID_STATE;
    if (eglMakeCurrent(g_display, g_surface, g_surface, g_context) != EGL_TRUE) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_current = true;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_clear_current(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    if (eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (eglMakeCurrent(g_display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT) != EGL_TRUE)
        return SJHE_EGL_INITIALIZATION_FAILED;
    g_current = false;
    g_frame_open = false;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_resize(uint32_t width, uint32_t height) {
    if (width == 0u || height == 0u) return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_surface == EGL_NO_SURFACE)
        return SJHE_EGL_INVALID_STATE;
    EGLint actual_width = 0, actual_height = 0;
    if (eglQuerySurface(g_display, g_surface, EGL_WIDTH, &actual_width) != EGL_TRUE
            || eglQuerySurface(g_display, g_surface, EGL_HEIGHT, &actual_height) != EGL_TRUE) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    g_width = actual_width > 0 ? static_cast<uint32_t>(actual_width) : width;
    g_height = actual_height > 0 ? static_cast<uint32_t>(actual_height) : height;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_begin_frame(float red, float green, float blue, float alpha) {
    if (red < 0.0f || red > 1.0f || green < 0.0f || green > 1.0f
            || blue < 0.0f || blue > 1.0f || alpha < 0.0f || alpha > 1.0f)
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_context == EGL_NO_CONTEXT
            || g_surface == EGL_NO_SURFACE || g_frame_open)
        return SJHE_EGL_INVALID_STATE;
    if (eglMakeCurrent(g_display, g_surface, g_surface, g_context) != EGL_TRUE)
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_INITIALIZATION_FAILED;
    g_current = true;
    EGLint width = 0, height = 0;
    if (eglQuerySurface(g_display, g_surface, EGL_WIDTH, &width) != EGL_TRUE
            || eglQuerySurface(g_display, g_surface, EGL_HEIGHT, &height) != EGL_TRUE
            || width <= 0 || height <= 0) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    g_width = static_cast<uint32_t>(width);
    g_height = static_cast<uint32_t>(height);
    glViewport(0, 0, width, height);
    glClearColor(red, green, blue, alpha);
    glClear(GL_COLOR_BUFFER_BIT);
    if (glGetError() != GL_NO_ERROR) return SJHE_EGL_INITIALIZATION_FAILED;
    g_frame_open = true;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_end_frame(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || g_display == EGL_NO_DISPLAY || g_surface == EGL_NO_SURFACE)
        return SJHE_EGL_INVALID_STATE;
    if (eglSwapBuffers(g_display, g_surface) != EGL_TRUE) {
        g_frame_open = false;
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    g_frame_open = false;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_swap_buffers(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_surface == EGL_NO_SURFACE || !g_current)
        return SJHE_EGL_INVALID_STATE;
    if (eglSwapBuffers(g_display, g_surface) != EGL_TRUE) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_get_info(sjhe_egl_info* info) {
    if (info == nullptr || info->struct_size < sizeof(sjhe_egl_info))
        return SJHE_EGL_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(g_mutex);
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    info->gles_major = g_major;
    info->width = g_width;
    info->height = g_height;
    info->display_initialized = g_display != EGL_NO_DISPLAY;
    info->context_created = g_context != EGL_NO_CONTEXT;
    info->window_surface_created = g_surface != EGL_NO_SURFACE;
    info->current_on_calling_thread = g_current && eglGetCurrentContext() == g_context;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_destroy(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY) return SJHE_EGL_INVALID_STATE;
    if (g_current && eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (eglGetCurrentContext() == g_context) {
        if (eglMakeCurrent(g_display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT) != EGL_TRUE)
            return SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_current = false;
    g_frame_open = false;
    if (g_surface != EGL_NO_SURFACE) eglDestroySurface(g_display, g_surface);
    if (g_context != EGL_NO_CONTEXT) eglDestroyContext(g_display, g_context);
    eglTerminate(g_display);
    g_display = EGL_NO_DISPLAY;
    g_surface = EGL_NO_SURFACE;
    g_context = EGL_NO_CONTEXT;
    g_major = g_width = g_height = 0;
    return SJHE_EGL_OK;
#endif
}

const char* sjhe_egl_status_string(sjhe_egl_status status) {
    switch (status) {
        case SJHE_EGL_OK: return "ok";
        case SJHE_EGL_INVALID_ARGUMENT: return "invalid_argument";
        case SJHE_EGL_INVALID_STATE: return "invalid_state";
        case SJHE_EGL_UNSUPPORTED: return "unsupported";
        case SJHE_EGL_INITIALIZATION_FAILED: return "initialization_failed";
        case SJHE_EGL_CONFIG_FAILED: return "config_failed";
        case SJHE_EGL_CONTEXT_FAILED: return "context_failed";
        case SJHE_EGL_SURFACE_FAILED: return "surface_failed";
        case SJHE_EGL_CONTEXT_LOST: return "context_lost";
        default: return "unknown_status";
    }
}

}

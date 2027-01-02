#include "sjhe/renderer/sjhe_renderer.h"

#include <mutex>

namespace {

std::mutex g_renderer_mutex;
sjhe_renderer_state g_renderer_state = SJHE_RENDERER_STATE_UNINITIALIZED;
sjhe_render_backend g_active_backend = SJHE_RENDER_BACKEND_AUTO;

bool available(sjhe_render_backend backend, const sjhe_render_capabilities& caps) {
    switch (backend) {
        case SJHE_RENDER_BACKEND_VULKAN: return caps.vulkan_available == 1u;
        case SJHE_RENDER_BACKEND_OPENGL_ES: return caps.opengles_available == 1u;
        case SJHE_RENDER_BACKEND_COMPATIBILITY: return caps.compatibility_available == 1u;
        default: return false;
    }
}

sjhe_render_backend automatic(const sjhe_render_capabilities& caps) {
    if (available(SJHE_RENDER_BACKEND_VULKAN, caps)) return SJHE_RENDER_BACKEND_VULKAN;
    if (available(SJHE_RENDER_BACKEND_OPENGL_ES, caps)) return SJHE_RENDER_BACKEND_OPENGL_ES;
    if (available(SJHE_RENDER_BACKEND_COMPATIBILITY, caps)) {
        return SJHE_RENDER_BACKEND_COMPATIBILITY;
    }
    return SJHE_RENDER_BACKEND_AUTO;
}

}  // namespace

extern "C" {

uint32_t sjhe_renderer_get_abi_version(void) {
    return SJHE_RENDERER_ABI_VERSION;
}

sjhe_render_status sjhe_renderer_select_backend(
        sjhe_render_backend requested,
        const sjhe_render_capabilities* caps,
        sjhe_render_selection* selection) {
    if (caps == nullptr || selection == nullptr
            || caps->struct_size < sizeof(sjhe_render_capabilities)
            || selection->struct_size < sizeof(sjhe_render_selection)) {
        return SJHE_RENDER_STATUS_INVALID_ARGUMENT;
    }
    if (requested < SJHE_RENDER_BACKEND_AUTO
            || requested > SJHE_RENDER_BACKEND_COMPATIBILITY) {
        return SJHE_RENDER_STATUS_INVALID_ARGUMENT;
    }

    const sjhe_render_backend selected = requested == SJHE_RENDER_BACKEND_AUTO
            ? automatic(*caps)
            : (available(requested, *caps) ? requested : SJHE_RENDER_BACKEND_AUTO);

    selection->requested_backend = requested;
    selection->selected_backend = selected;
    selection->status = selected == SJHE_RENDER_BACKEND_AUTO
            ? SJHE_RENDER_STATUS_UNSUPPORTED_BACKEND
            : SJHE_RENDER_STATUS_OK;
    return selection->status;
}

sjhe_render_status sjhe_renderer_prepare_backend(const sjhe_render_selection* selection) {
    if (selection == nullptr || selection->struct_size < sizeof(sjhe_render_selection)
            || selection->status != SJHE_RENDER_STATUS_OK
            || selection->selected_backend < SJHE_RENDER_BACKEND_VULKAN
            || selection->selected_backend > SJHE_RENDER_BACKEND_COMPATIBILITY) {
        return SJHE_RENDER_STATUS_INVALID_ARGUMENT;
    }

    std::lock_guard<std::mutex> lock(g_renderer_mutex);
    if (g_renderer_state == SJHE_RENDERER_STATE_PREPARED) {
        return g_active_backend == selection->selected_backend
                ? SJHE_RENDER_STATUS_OK : SJHE_RENDER_STATUS_INVALID_STATE;
    }
    g_active_backend = selection->selected_backend;
    g_renderer_state = SJHE_RENDERER_STATE_PREPARED;
    return SJHE_RENDER_STATUS_OK;
}

sjhe_render_status sjhe_renderer_release_backend(void) {
    std::lock_guard<std::mutex> lock(g_renderer_mutex);
    if (g_renderer_state == SJHE_RENDERER_STATE_UNINITIALIZED) {
        return SJHE_RENDER_STATUS_INVALID_STATE;
    }
    g_active_backend = SJHE_RENDER_BACKEND_AUTO;
    g_renderer_state = SJHE_RENDERER_STATE_RELEASED;
    return SJHE_RENDER_STATUS_OK;
}

sjhe_renderer_state sjhe_renderer_get_state(void) {
    std::lock_guard<std::mutex> lock(g_renderer_mutex);
    return g_renderer_state;
}

sjhe_render_backend sjhe_renderer_get_active_backend(void) {
    std::lock_guard<std::mutex> lock(g_renderer_mutex);
    return g_active_backend;
}

const char* sjhe_renderer_backend_name(sjhe_render_backend backend) {
    switch (backend) {
        case SJHE_RENDER_BACKEND_AUTO: return "auto";
        case SJHE_RENDER_BACKEND_VULKAN: return "vulkan";
        case SJHE_RENDER_BACKEND_OPENGL_ES: return "opengles";
        case SJHE_RENDER_BACKEND_COMPATIBILITY: return "compatibility";
        default: return "unknown";
    }
}

const char* sjhe_renderer_status_string(sjhe_render_status status) {
    switch (status) {
        case SJHE_RENDER_STATUS_OK: return "ok";
        case SJHE_RENDER_STATUS_INVALID_ARGUMENT: return "invalid_argument";
        case SJHE_RENDER_STATUS_UNSUPPORTED_BACKEND: return "unsupported_backend";
        case SJHE_RENDER_STATUS_INVALID_STATE: return "invalid_state";
        default: return "unknown_status";
    }
}

}  // extern "C"

#include "sjhe/coordinator/sjhe_coordinator.h"

#include "sjhe/host/sjhe_host.h"
#include "sjhe/runtime/sjhe_runtime.h"

#include <mutex>

namespace {
std::mutex g_mutex;
sjhe_coordinator_state g_state = SJHE_COORDINATOR_STOPPED;
bool g_host_started = false;
bool g_runtime_started = false;
bool g_platform_started = false;
bool g_renderer_started = false;

bool rollback() {
    bool ok = true;
    if (g_renderer_started) {
        ok = sjhe_renderer_release_backend() == SJHE_RENDER_STATUS_OK && ok;
        g_renderer_started = false;
    }
    if (g_platform_started) {
        ok = sjhe_platform_shutdown() == SJHE_PLATFORM_STATUS_OK && ok;
        g_platform_started = false;
    }
    if (g_runtime_started) {
        ok = sjhe_runtime_shutdown() == SJHE_RUNTIME_STATUS_OK && ok;
        g_runtime_started = false;
    }
    if (g_host_started) {
        ok = sjhe_host_shutdown() == SJHE_HOST_STATUS_OK && ok;
        g_host_started = false;
    }
    return ok;
}
}

extern "C" {
uint32_t sjhe_coordinator_get_abi_version(void) {
    return SJHE_COORDINATOR_ABI_VERSION;
}

sjhe_coordinator_status sjhe_coordinator_start(const sjhe_coordinator_config* config) {
    if (config == nullptr || config->struct_size < sizeof(sjhe_coordinator_config)
            || config->game_version == nullptr || config->game_version[0] == '\0'
            || config->compatibility_available > 1u
            || config->platform.struct_size < sizeof(sjhe_platform_info)
            || config->execution.struct_size < sizeof(sjhe_exec_render_spec)) {
        return SJHE_COORDINATOR_INVALID_ARGUMENT;
    }

    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_state == SJHE_COORDINATOR_RUNNING) return SJHE_COORDINATOR_OK;
    if (g_state == SJHE_COORDINATOR_STARTING || g_state == SJHE_COORDINATOR_STOPPING) {
        return SJHE_COORDINATOR_INVALID_STATE;
    }
    g_state = SJHE_COORDINATOR_STARTING;

    if (sjhe_host_initialize() != SJHE_HOST_STATUS_OK) {
        g_state = SJHE_COORDINATOR_FAILED;
        return SJHE_COORDINATOR_INVALID_STATE;
    }
    g_host_started = true;

    if (sjhe_runtime_select_profile(config->game_version) != SJHE_RUNTIME_STATUS_OK
            || sjhe_runtime_initialize() != SJHE_RUNTIME_STATUS_OK) {
        const bool clean = rollback();
        g_state = SJHE_COORDINATOR_FAILED;
        return clean ? SJHE_COORDINATOR_RUNTIME_ERROR : SJHE_COORDINATOR_ROLLBACK_ERROR;
    }
    g_runtime_started = true;

    if (sjhe_platform_initialize(&config->platform) != SJHE_PLATFORM_STATUS_OK) {
        const bool clean = rollback();
        g_state = SJHE_COORDINATOR_FAILED;
        return clean ? SJHE_COORDINATOR_PLATFORM_ERROR : SJHE_COORDINATOR_ROLLBACK_ERROR;
    }
    g_platform_started = true;

    sjhe_render_capabilities caps{};
    caps.struct_size = sizeof(caps);
    caps.vulkan_available = config->platform.vulkan_available;
    caps.vulkan_api_version = config->platform.vulkan_api_version;
    caps.opengles_available = config->platform.opengles_available;
    caps.opengles_major = config->platform.opengles_major;
    caps.opengles_minor = config->platform.opengles_minor;
    caps.compatibility_available = config->compatibility_available;

    sjhe_render_selection selection{};
    selection.struct_size = sizeof(selection);
    if (sjhe_renderer_select_backend(config->requested_backend, &caps, &selection)
                != SJHE_RENDER_STATUS_OK
            || sjhe_renderer_prepare_backend(&selection) != SJHE_RENDER_STATUS_OK) {
        const bool clean = rollback();
        g_state = SJHE_COORDINATOR_FAILED;
        return clean ? SJHE_COORDINATOR_RENDERER_ERROR : SJHE_COORDINATOR_ROLLBACK_ERROR;
    }
    g_renderer_started = true;

    if (sjhe_exec_configure_render_spec(&config->execution) != SJHE_EXEC_STATUS_OK) {
        const bool clean = rollback();
        g_state = SJHE_COORDINATOR_FAILED;
        return clean ? SJHE_COORDINATOR_EXEC_ERROR : SJHE_COORDINATOR_ROLLBACK_ERROR;
    }

    g_state = SJHE_COORDINATOR_RUNNING;
    return SJHE_COORDINATOR_OK;
}

sjhe_coordinator_status sjhe_coordinator_shutdown(void) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_state == SJHE_COORDINATOR_STOPPED) return SJHE_COORDINATOR_OK;
    if (g_state == SJHE_COORDINATOR_STARTING || g_state == SJHE_COORDINATOR_STOPPING) {
        return SJHE_COORDINATOR_INVALID_STATE;
    }
    g_state = SJHE_COORDINATOR_STOPPING;
    const bool clean = rollback();
    g_state = clean ? SJHE_COORDINATOR_STOPPED : SJHE_COORDINATOR_FAILED;
    return clean ? SJHE_COORDINATOR_OK : SJHE_COORDINATOR_ROLLBACK_ERROR;
}

sjhe_coordinator_state sjhe_coordinator_get_state(void) {
    std::lock_guard<std::mutex> lock(g_mutex);
    return g_state;
}

const char* sjhe_coordinator_status_string(sjhe_coordinator_status status) {
    switch (status) {
        case SJHE_COORDINATOR_OK: return "ok";
        case SJHE_COORDINATOR_INVALID_ARGUMENT: return "invalid_argument";
        case SJHE_COORDINATOR_INVALID_STATE: return "invalid_state";
        case SJHE_COORDINATOR_RUNTIME_ERROR: return "runtime_error";
        case SJHE_COORDINATOR_PLATFORM_ERROR: return "platform_error";
        case SJHE_COORDINATOR_RENDERER_ERROR: return "renderer_error";
        case SJHE_COORDINATOR_EXEC_ERROR: return "exec_error";
        case SJHE_COORDINATOR_ROLLBACK_ERROR: return "rollback_error";
        default: return "unknown_status";
    }
}
}

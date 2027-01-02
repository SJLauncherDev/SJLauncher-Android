#include "sjhe/runtime/sjhe_runtime.h"

#include "sjhe/compat/sjhe_compat.h"
#include "sjhe/core/sjhe_core.h"

#include <cstring>
#include <mutex>

namespace {
std::mutex g_runtime_mutex;
sjhe_runtime_state g_runtime_state = SJHE_RUNTIME_STATE_UNINITIALIZED;
sjhe_compat_profile g_selected_profile{};

bool has_selected_profile() {
    return g_selected_profile.game_version[0] != '\0';
}
}

extern "C" {

uint32_t sjhe_runtime_get_abi_version(void) {
    return SJHE_RUNTIME_ABI_VERSION;
}

sjhe_runtime_status sjhe_runtime_select_profile(const char* game_version) {
    if (game_version == nullptr || game_version[0] == '\0') {
        return SJHE_RUNTIME_STATUS_INVALID_ARGUMENT;
    }

    sjhe_compat_profile profile{};
    profile.struct_size = sizeof(profile);
    const sjhe_compat_status compat_status =
            sjhe_compat_resolve(game_version, &profile);
    if (compat_status == SJHE_COMPAT_UNSUPPORTED_VERSION) {
        return SJHE_RUNTIME_STATUS_UNSUPPORTED_VERSION;
    }
    if (compat_status != SJHE_COMPAT_OK) {
        return SJHE_RUNTIME_STATUS_INVALID_ARGUMENT;
    }

    std::lock_guard<std::mutex> lock(g_runtime_mutex);
    if (g_runtime_state == SJHE_RUNTIME_STATE_INITIALIZED) {
        return SJHE_RUNTIME_STATUS_INVALID_STATE;
    }
    g_selected_profile = profile;
    return SJHE_RUNTIME_STATUS_OK;
}

sjhe_runtime_status sjhe_runtime_get_selected_profile(sjhe_runtime_profile_info* info) {
    if (info == nullptr || info->struct_size < sizeof(sjhe_runtime_profile_info)) {
        return SJHE_RUNTIME_STATUS_INVALID_ARGUMENT;
    }

    std::lock_guard<std::mutex> lock(g_runtime_mutex);
    if (!has_selected_profile()) return SJHE_RUNTIME_STATUS_INVALID_STATE;

    info->adapter_abi_version = SJHE_RUNTIME_ADAPTER_ABI_VERSION;
    std::memset(info->game_version, 0, sizeof(info->game_version));
    std::strncpy(info->game_version, g_selected_profile.game_version,
            sizeof(info->game_version) - 1u);
    return SJHE_RUNTIME_STATUS_OK;
}

sjhe_runtime_status sjhe_runtime_initialize(void) {
    std::lock_guard<std::mutex> lock(g_runtime_mutex);
    if (g_runtime_state == SJHE_RUNTIME_STATE_INITIALIZED) {
        return SJHE_RUNTIME_STATUS_OK;
    }
    if (!has_selected_profile()) return SJHE_RUNTIME_STATUS_INVALID_STATE;
    if (sjhe_core_get_state() != SJHE_CORE_STATE_INITIALIZED) {
        return SJHE_RUNTIME_STATUS_CORE_ERROR;
    }
    g_runtime_state = SJHE_RUNTIME_STATE_INITIALIZED;
    return SJHE_RUNTIME_STATUS_OK;
}

sjhe_runtime_status sjhe_runtime_shutdown(void) {
    std::lock_guard<std::mutex> lock(g_runtime_mutex);
    if (g_runtime_state == SJHE_RUNTIME_STATE_UNINITIALIZED) {
        return SJHE_RUNTIME_STATUS_INVALID_STATE;
    }
    g_runtime_state = SJHE_RUNTIME_STATE_SHUTDOWN;
    return SJHE_RUNTIME_STATUS_OK;
}

sjhe_runtime_state sjhe_runtime_get_state(void) {
    std::lock_guard<std::mutex> lock(g_runtime_mutex);
    return g_runtime_state;
}

const char* sjhe_runtime_status_string(sjhe_runtime_status status) {
    switch (status) {
        case SJHE_RUNTIME_STATUS_OK: return "ok";
        case SJHE_RUNTIME_STATUS_INVALID_ARGUMENT: return "invalid argument";
        case SJHE_RUNTIME_STATUS_INVALID_STATE: return "invalid state";
        case SJHE_RUNTIME_STATUS_UNSUPPORTED_VERSION: return "unsupported game version";
        case SJHE_RUNTIME_STATUS_CORE_ERROR: return "core is not initialized";
        default: return "unknown runtime status";
    }
}

}

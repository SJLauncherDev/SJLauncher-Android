#include "sjhe/runtime/sjhe_runtime.h"

#include "sjhe/core/sjhe_core.h"

#include <array>
#include <cstring>
#include <mutex>

namespace {

struct VersionProfile {
    const char* version;
    uint32_t adapter_abi_version;
};

constexpr std::array<VersionProfile, 3> kProfiles{{
        {"26.3", SJHE_RUNTIME_ADAPTER_ABI_VERSION},
        {"26.4", SJHE_RUNTIME_ADAPTER_ABI_VERSION},
        {"26.4.1", SJHE_RUNTIME_ADAPTER_ABI_VERSION},
}};

std::mutex g_runtime_mutex;
sjhe_runtime_state g_runtime_state = SJHE_RUNTIME_STATE_UNINITIALIZED;
const VersionProfile* g_selected_profile = nullptr;

const VersionProfile* find_profile(const char* version) {
    if (version == nullptr || version[0] == '\0') return nullptr;
    for (const auto& profile : kProfiles) {
        if (std::strcmp(version, profile.version) == 0) return &profile;
    }
    return nullptr;
}

}  // namespace

extern "C" {

uint32_t sjhe_runtime_get_abi_version(void) {
    return SJHE_RUNTIME_ABI_VERSION;
}

sjhe_runtime_status sjhe_runtime_select_profile(const char* game_version) {
    if (game_version == nullptr || game_version[0] == '\0') {
        return SJHE_RUNTIME_STATUS_INVALID_ARGUMENT;
    }

    const VersionProfile* profile = find_profile(game_version);
    if (profile == nullptr) return SJHE_RUNTIME_STATUS_UNSUPPORTED_VERSION;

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
    if (g_selected_profile == nullptr) return SJHE_RUNTIME_STATUS_INVALID_STATE;

    info->adapter_abi_version = g_selected_profile->adapter_abi_version;
    std::memset(info->game_version, 0, sizeof(info->game_version));
    std::strncpy(info->game_version, g_selected_profile->version,
            sizeof(info->game_version) - 1);
    return SJHE_RUNTIME_STATUS_OK;
}

sjhe_runtime_status sjhe_runtime_initialize(void) {
    std::lock_guard<std::mutex> lock(g_runtime_mutex);
    if (g_runtime_state == SJHE_RUNTIME_STATE_INITIALIZED) {
        return SJHE_RUNTIME_STATUS_OK;
    }
    if (g_selected_profile == nullptr) return SJHE_RUNTIME_STATUS_INVALID_STATE;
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

}  // extern "C"

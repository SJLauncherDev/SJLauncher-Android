#include "sjhe/core/sjhe_core.h"

#include <mutex>

namespace {

std::mutex& lifecycle_mutex() {
    static std::mutex mutex;
    return mutex;
}

sjhe_core_state& lifecycle_state() {
    static sjhe_core_state state = SJHE_CORE_STATE_UNINITIALIZED;
    return state;
}

}  // namespace

extern "C" {

uint32_t sjhe_core_get_abi_version(void) {
    return SJHE_CORE_ABI_VERSION;
}

sjhe_core_status sjhe_core_get_info(sjhe_core_info* info) {
    if (info == nullptr || info->struct_size < sizeof(sjhe_core_info)) {
        return SJHE_CORE_STATUS_INVALID_ARGUMENT;
    }

    info->abi_version = SJHE_CORE_ABI_VERSION;
    info->version_major = 0;
    info->version_minor = 1;
    info->version_patch = 0;
    return SJHE_CORE_STATUS_OK;
}

sjhe_core_status sjhe_core_initialize(void) {
    std::lock_guard<std::mutex> lock(lifecycle_mutex());
    lifecycle_state() = SJHE_CORE_STATE_INITIALIZED;
    return SJHE_CORE_STATUS_OK;
}

sjhe_core_status sjhe_core_shutdown(void) {
    std::lock_guard<std::mutex> lock(lifecycle_mutex());
    if (lifecycle_state() == SJHE_CORE_STATE_UNINITIALIZED) {
        return SJHE_CORE_STATUS_INVALID_STATE;
    }
    lifecycle_state() = SJHE_CORE_STATE_SHUTDOWN;
    return SJHE_CORE_STATUS_OK;
}

sjhe_core_state sjhe_core_get_state(void) {
    std::lock_guard<std::mutex> lock(lifecycle_mutex());
    return lifecycle_state();
}

const char* sjhe_core_status_string(sjhe_core_status status) {
    switch (status) {
        case SJHE_CORE_STATUS_OK:
            return "ok";
        case SJHE_CORE_STATUS_INVALID_ARGUMENT:
            return "invalid_argument";
        case SJHE_CORE_STATUS_INVALID_STATE:
            return "invalid_state";
        default:
            return "unknown_status";
    }
}

}  // extern "C"

#include "sjhe/host/sjhe_host.h"

#include "sjhe/core/sjhe_core.h"

#include <mutex>

namespace {

std::mutex& host_mutex() {
    static std::mutex mutex;
    return mutex;
}

sjhe_host_state& host_state() {
    static sjhe_host_state state = SJHE_HOST_STATE_UNINITIALIZED;
    return state;
}

}  // namespace

extern "C" {

uint32_t sjhe_host_get_abi_version(void) {
    return SJHE_HOST_ABI_VERSION;
}

sjhe_host_status sjhe_host_get_info(sjhe_host_info* info) {
    if (info == nullptr || info->struct_size < sizeof(sjhe_host_info)) {
        return SJHE_HOST_STATUS_INVALID_ARGUMENT;
    }

    info->abi_version = SJHE_HOST_ABI_VERSION;
    info->core_abi_version = sjhe_core_get_abi_version();
    return SJHE_HOST_STATUS_OK;
}

sjhe_host_status sjhe_host_initialize(void) {
    std::lock_guard<std::mutex> lock(host_mutex());
    if (host_state() == SJHE_HOST_STATE_INITIALIZED) {
        return SJHE_HOST_STATUS_OK;
    }

    const sjhe_core_status core_status = sjhe_core_initialize();
    if (core_status != SJHE_CORE_STATUS_OK) {
        return SJHE_HOST_STATUS_CORE_ERROR;
    }

    host_state() = SJHE_HOST_STATE_INITIALIZED;
    return SJHE_HOST_STATUS_OK;
}

sjhe_host_status sjhe_host_shutdown(void) {
    std::lock_guard<std::mutex> lock(host_mutex());
    if (host_state() == SJHE_HOST_STATE_UNINITIALIZED) {
        return SJHE_HOST_STATUS_INVALID_STATE;
    }
    if (host_state() == SJHE_HOST_STATE_SHUTDOWN) {
        return SJHE_HOST_STATUS_OK;
    }

    const sjhe_core_status core_status = sjhe_core_shutdown();
    if (core_status != SJHE_CORE_STATUS_OK) {
        return SJHE_HOST_STATUS_CORE_ERROR;
    }

    host_state() = SJHE_HOST_STATE_SHUTDOWN;
    return SJHE_HOST_STATUS_OK;
}

sjhe_host_state sjhe_host_get_state(void) {
    std::lock_guard<std::mutex> lock(host_mutex());
    return host_state();
}

const char* sjhe_host_status_string(sjhe_host_status status) {
    switch (status) {
        case SJHE_HOST_STATUS_OK:
            return "ok";
        case SJHE_HOST_STATUS_INVALID_ARGUMENT:
            return "invalid_argument";
        case SJHE_HOST_STATUS_INVALID_STATE:
            return "invalid_state";
        case SJHE_HOST_STATUS_CORE_ERROR:
            return "core_error";
        default:
            return "unknown_status";
    }
}

}  // extern "C"

#include "sjhe/compat/sjhe_compat.h"

#include <array>
#include <cstring>

namespace {
struct AdapterDescriptor {
    const char* game_version;
    const char* adapter_id;
    uint32_t contract_revision;
};

/*
 * These entries identify compatibility slots only. They are not functional
 * game-version adapters and intentionally advertise no runtime capabilities.
 */
constexpr std::array<AdapterDescriptor, 3> kAdapters{{
        {"26.3", "sjhe-compat-26.3", 1u},
        {"26.4", "sjhe-compat-26.4", 1u},
        {"26.4.1", "sjhe-compat-26.4.1", 1u},
}};

const AdapterDescriptor* find_adapter(const char* version) {
    if (version == nullptr || version[0] == '\0') return nullptr;
    for (const auto& adapter : kAdapters) {
        if (std::strcmp(version, adapter.game_version) == 0) return &adapter;
    }
    return nullptr;
}
}

extern "C" {
uint32_t sjhe_compat_get_abi_version(void) {
    return SJHE_COMPAT_ABI_VERSION;
}

sjhe_compat_status sjhe_compat_resolve(
        const char* game_version, sjhe_compat_profile* out_profile) {
    if (game_version == nullptr || game_version[0] == '\0' ||
        out_profile == nullptr ||
        out_profile->struct_size < sizeof(sjhe_compat_profile)) {
        return SJHE_COMPAT_INVALID_ARGUMENT;
    }

    const AdapterDescriptor* adapter = find_adapter(game_version);
    if (adapter == nullptr) return SJHE_COMPAT_UNSUPPORTED_VERSION;

    sjhe_compat_profile result{};
    result.struct_size = sizeof(result);
    result.compat_abi_version = SJHE_COMPAT_ABI_VERSION;
    result.contract_revision = adapter->contract_revision;
    result.flags = 0u;
    std::strncpy(result.game_version, adapter->game_version,
            sizeof(result.game_version) - 1u);
    std::strncpy(result.adapter_id, adapter->adapter_id,
            sizeof(result.adapter_id) - 1u);
    *out_profile = result;
    return SJHE_COMPAT_OK;
}

uint32_t sjhe_compat_profile_count(void) {
    return static_cast<uint32_t>(kAdapters.size());
}

const char* sjhe_compat_status_string(sjhe_compat_status status) {
    switch (status) {
        case SJHE_COMPAT_OK: return "ok";
        case SJHE_COMPAT_INVALID_ARGUMENT: return "invalid argument";
        case SJHE_COMPAT_UNSUPPORTED_VERSION: return "unsupported game version";
        case SJHE_COMPAT_BUFFER_TOO_SMALL: return "buffer too small";
        default: return "unknown compatibility status";
    }
}
}

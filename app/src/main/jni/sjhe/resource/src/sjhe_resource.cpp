#include "sjhe/resource/sjhe_resource.h"

#include <array>
#include <cstring>
#include <mutex>

namespace {
struct Entry {
    bool used = false;
    sjhe_resource_descriptor descriptor{};
};
std::array<Entry, SJHE_RESOURCE_REGISTRY_CAPACITY> registry{};
std::mutex registry_mutex;

bool bounded_string(const char* value, size_t capacity, size_t* length) {
    if (value == nullptr) return false;
    const void* end = std::memchr(value, '\0', capacity);
    if (end == nullptr) return false;
    *length = static_cast<const char*>(end) - value;
    return true;
}
bool valid_id_chars(const char* value, size_t length) {
    if (length == 0 || length >= SJHE_RESOURCE_ID_CAPACITY) return false;
    for (size_t i = 0; i < length; ++i) {
        const char c = value[i];
        const bool ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') ||
                        c == '_' || c == '-' || c == '.';
        if (!ok || (i == 0 && c == '.')) return false;
    }
    return true;
}
}

extern "C" {
uint32_t sjhe_resource_get_abi_version(void) { return SJHE_RESOURCE_ABI_VERSION; }

sjhe_resource_status sjhe_resource_validate_id(const char* id) {
    size_t length = 0;
    if (!bounded_string(id, SJHE_RESOURCE_ID_CAPACITY, &length) ||
        !valid_id_chars(id, length)) return SJHE_RESOURCE_INVALID_ID;
    return SJHE_RESOURCE_OK;
}

sjhe_resource_status sjhe_resource_validate_relative_path(const char* path) {
    size_t length = 0;
    if (!bounded_string(path, SJHE_RESOURCE_PATH_CAPACITY, &length) || length == 0)
        return SJHE_RESOURCE_INVALID_PATH;
    if (path[0] == '/' || path[0] == '\\') return SJHE_RESOURCE_INVALID_PATH;
    size_t segment_start = 0;
    for (size_t i = 0; i <= length; ++i) {
        if (i < length) {
            const unsigned char c = static_cast<unsigned char>(path[i]);
            if (c < 0x20 || c == 0x7f || c == ':' || c == '\\')
                return SJHE_RESOURCE_INVALID_PATH;
            if (c != '/') continue;
        }
        const size_t segment_length = i - segment_start;
        if (segment_length == 0 ||
            (segment_length == 1 && path[segment_start] == '.') ||
            (segment_length == 2 && path[segment_start] == '.' && path[segment_start + 1] == '.'))
            return SJHE_RESOURCE_INVALID_PATH;
        segment_start = i + 1;
    }
    return SJHE_RESOURCE_OK;
}

sjhe_resource_status sjhe_resource_validate_descriptor(const sjhe_resource_descriptor* d) {
    if (d == nullptr || d->struct_size < sizeof(sjhe_resource_descriptor))
        return SJHE_RESOURCE_INVALID_ARGUMENT;
    if (sjhe_resource_validate_id(d->resource_id) != SJHE_RESOURCE_OK)
        return SJHE_RESOURCE_INVALID_ID;
    if (sjhe_resource_validate_relative_path(d->relative_path) != SJHE_RESOURCE_OK)
        return SJHE_RESOURCE_INVALID_PATH;
    if (d->schema_version != 1u) return SJHE_RESOURCE_UNSUPPORTED_SCHEMA;
    if (d->resource_type < SJHE_RESOURCE_TYPE_ASSET ||
        d->resource_type > SJHE_RESOURCE_TYPE_METADATA)
        return SJHE_RESOURCE_INVALID_ARGUMENT;
    return SJHE_RESOURCE_OK;
}

sjhe_resource_status sjhe_resource_register(const sjhe_resource_descriptor* d) {
    const auto validation = sjhe_resource_validate_descriptor(d);
    if (validation != SJHE_RESOURCE_OK) return validation;
    std::lock_guard<std::mutex> lock(registry_mutex);
    size_t free_slot = registry.size();
    for (size_t i = 0; i < registry.size(); ++i) {
        if (!registry[i].used) { if (free_slot == registry.size()) free_slot = i; continue; }
        if (std::strcmp(registry[i].descriptor.resource_id, d->resource_id) == 0)
            return SJHE_RESOURCE_ALREADY_EXISTS;
    }
    if (free_slot == registry.size()) return SJHE_RESOURCE_CAPACITY_EXCEEDED;
    registry[free_slot].descriptor = *d;
    registry[free_slot].used = true;
    return SJHE_RESOURCE_OK;
}

sjhe_resource_status sjhe_resource_get(const char* id, sjhe_resource_descriptor* out) {
    if (sjhe_resource_validate_id(id) != SJHE_RESOURCE_OK) return SJHE_RESOURCE_INVALID_ID;
    if (out == nullptr || out->struct_size < sizeof(sjhe_resource_descriptor))
        return SJHE_RESOURCE_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(registry_mutex);
    for (const auto& entry : registry) {
        if (entry.used && std::strcmp(entry.descriptor.resource_id, id) == 0) {
            *out = entry.descriptor;
            return SJHE_RESOURCE_OK;
        }
    }
    return SJHE_RESOURCE_NOT_FOUND;
}

sjhe_resource_status sjhe_resource_remove(const char* id) {
    if (sjhe_resource_validate_id(id) != SJHE_RESOURCE_OK) return SJHE_RESOURCE_INVALID_ID;
    std::lock_guard<std::mutex> lock(registry_mutex);
    for (auto& entry : registry) {
        if (entry.used && std::strcmp(entry.descriptor.resource_id, id) == 0) {
            entry = Entry{};
            return SJHE_RESOURCE_OK;
        }
    }
    return SJHE_RESOURCE_NOT_FOUND;
}

uint32_t sjhe_resource_registry_count(void) {
    std::lock_guard<std::mutex> lock(registry_mutex);
    uint32_t count = 0;
    for (const auto& entry : registry) if (entry.used) ++count;
    return count;
}

void sjhe_resource_registry_clear(void) {
    std::lock_guard<std::mutex> lock(registry_mutex);
    for (auto& entry : registry) entry = Entry{};
}

const char* sjhe_resource_status_string(sjhe_resource_status status) {
    switch (status) {
        case SJHE_RESOURCE_OK: return "ok";
        case SJHE_RESOURCE_INVALID_ARGUMENT: return "invalid argument";
        case SJHE_RESOURCE_INVALID_STATE: return "invalid state";
        case SJHE_RESOURCE_INVALID_ID: return "invalid resource id";
        case SJHE_RESOURCE_INVALID_PATH: return "invalid relative path";
        case SJHE_RESOURCE_UNSUPPORTED_SCHEMA: return "unsupported schema";
        case SJHE_RESOURCE_ALREADY_EXISTS: return "resource already exists";
        case SJHE_RESOURCE_NOT_FOUND: return "resource not found";
        case SJHE_RESOURCE_CAPACITY_EXCEEDED: return "registry capacity exceeded";
        case SJHE_RESOURCE_BUFFER_TOO_SMALL: return "buffer too small";
        default: return "unknown resource status";
    }
}
}

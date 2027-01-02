#ifndef SJHE_RESOURCE_SJHE_RESOURCE_H
#define SJHE_RESOURCE_SJHE_RESOURCE_H

#include <stdint.h>

#if defined(__GNUC__)
#define SJHE_RESOURCE_API __attribute__((visibility("default")))
#else
#define SJHE_RESOURCE_API
#endif

#ifdef __cplusplus
extern "C" {
#endif

#define SJHE_RESOURCE_ABI_VERSION 1u
#define SJHE_RESOURCE_ID_CAPACITY 97u
#define SJHE_RESOURCE_PATH_CAPACITY 256u
#define SJHE_RESOURCE_REGISTRY_CAPACITY 256u

typedef enum sjhe_resource_status {
    SJHE_RESOURCE_OK = 0,
    SJHE_RESOURCE_INVALID_ARGUMENT = 1,
    SJHE_RESOURCE_INVALID_STATE = 2,
    SJHE_RESOURCE_INVALID_ID = 3,
    SJHE_RESOURCE_INVALID_PATH = 4,
    SJHE_RESOURCE_UNSUPPORTED_SCHEMA = 5,
    SJHE_RESOURCE_ALREADY_EXISTS = 6,
    SJHE_RESOURCE_NOT_FOUND = 7,
    SJHE_RESOURCE_CAPACITY_EXCEEDED = 8,
    SJHE_RESOURCE_BUFFER_TOO_SMALL = 9
} sjhe_resource_status;

typedef enum sjhe_resource_type {
    SJHE_RESOURCE_TYPE_UNKNOWN = 0,
    SJHE_RESOURCE_TYPE_ASSET = 1,
    SJHE_RESOURCE_TYPE_REGISTRY = 2,
    SJHE_RESOURCE_TYPE_METADATA = 3
} sjhe_resource_type;

typedef struct sjhe_resource_descriptor {
    uint32_t struct_size;
    uint32_t schema_version;
    uint32_t resource_type;
    uint32_t reserved;
    uint64_t content_size;
    char resource_id[SJHE_RESOURCE_ID_CAPACITY];
    char relative_path[SJHE_RESOURCE_PATH_CAPACITY];
} sjhe_resource_descriptor;

SJHE_RESOURCE_API uint32_t sjhe_resource_get_abi_version(void);
SJHE_RESOURCE_API sjhe_resource_status sjhe_resource_validate_id(const char* resource_id);
SJHE_RESOURCE_API sjhe_resource_status sjhe_resource_validate_relative_path(const char* relative_path);
SJHE_RESOURCE_API sjhe_resource_status sjhe_resource_validate_descriptor(const sjhe_resource_descriptor* descriptor);
SJHE_RESOURCE_API sjhe_resource_status sjhe_resource_register(const sjhe_resource_descriptor* descriptor);
SJHE_RESOURCE_API sjhe_resource_status sjhe_resource_get(const char* resource_id, sjhe_resource_descriptor* out_descriptor);
SJHE_RESOURCE_API sjhe_resource_status sjhe_resource_remove(const char* resource_id);
SJHE_RESOURCE_API uint32_t sjhe_resource_registry_count(void);
SJHE_RESOURCE_API void sjhe_resource_registry_clear(void);
SJHE_RESOURCE_API const char* sjhe_resource_status_string(sjhe_resource_status status);

#ifdef __cplusplus
}
#endif

#endif

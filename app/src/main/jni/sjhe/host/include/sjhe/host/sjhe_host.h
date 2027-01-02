#ifndef SJHE_HOST_H
#define SJHE_HOST_H

#include <stdint.h>

#if defined(__GNUC__)
#define SJHE_HOST_API __attribute__((visibility("default")))
#else
#define SJHE_HOST_API
#endif

#ifdef __cplusplus
extern "C" {
#endif

#define SJHE_HOST_ABI_VERSION 1u

typedef enum sjhe_host_status {
    SJHE_HOST_STATUS_OK = 0,
    SJHE_HOST_STATUS_INVALID_ARGUMENT = 1,
    SJHE_HOST_STATUS_INVALID_STATE = 2,
    SJHE_HOST_STATUS_CORE_ERROR = 3
} sjhe_host_status;

typedef enum sjhe_host_state {
    SJHE_HOST_STATE_UNINITIALIZED = 0,
    SJHE_HOST_STATE_INITIALIZED = 1,
    SJHE_HOST_STATE_SHUTDOWN = 2
} sjhe_host_state;

typedef struct sjhe_host_info {
    uint32_t struct_size;
    uint32_t abi_version;
    uint32_t core_abi_version;
} sjhe_host_info;

/* Reports the host C ABI version. */
SJHE_HOST_API uint32_t sjhe_host_get_abi_version(void);

/* Fills a caller-owned structure; struct_size must be at least sizeof(sjhe_host_info). */
SJHE_HOST_API sjhe_host_status sjhe_host_get_info(sjhe_host_info* info);

/* Initializes the host and its required core dependency. Safe to call repeatedly. */
SJHE_HOST_API sjhe_host_status sjhe_host_initialize(void);

/* Shuts down the host and then its core dependency. */
SJHE_HOST_API sjhe_host_status sjhe_host_shutdown(void);

/* Returns the current host lifecycle state. */
SJHE_HOST_API sjhe_host_state sjhe_host_get_state(void);

/* Returns a stable static status description. */
SJHE_HOST_API const char* sjhe_host_status_string(sjhe_host_status status);

#ifdef __cplusplus
}
#endif

#endif /* SJHE_HOST_H */

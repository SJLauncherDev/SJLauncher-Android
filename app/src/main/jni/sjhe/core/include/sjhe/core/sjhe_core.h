#ifndef SJHE_CORE_H
#define SJHE_CORE_H

#include <stdint.h>

#if defined(__GNUC__)
#define SJHE_CORE_API __attribute__((visibility("default")))
#else
#define SJHE_CORE_API
#endif

#ifdef __cplusplus
extern "C" {
#endif

#define SJHE_CORE_ABI_VERSION 1u

typedef enum sjhe_core_status {
    SJHE_CORE_STATUS_OK = 0,
    SJHE_CORE_STATUS_INVALID_ARGUMENT = 1,
    SJHE_CORE_STATUS_INVALID_STATE = 2
} sjhe_core_status;

typedef enum sjhe_core_state {
    SJHE_CORE_STATE_UNINITIALIZED = 0,
    SJHE_CORE_STATE_INITIALIZED = 1,
    SJHE_CORE_STATE_SHUTDOWN = 2
} sjhe_core_state;

typedef struct sjhe_core_info {
    uint32_t struct_size;
    uint32_t abi_version;
    uint32_t version_major;
    uint32_t version_minor;
    uint32_t version_patch;
} sjhe_core_info;

/* Returns the stable C API ABI version implemented by this library. */
SJHE_CORE_API uint32_t sjhe_core_get_abi_version(void);

/* Fills a caller-owned structure. struct_size must be at least sizeof(sjhe_core_info). */
SJHE_CORE_API sjhe_core_status sjhe_core_get_info(sjhe_core_info* info);

/* Initializes the core. Repeated initialization is safe and returns OK. */
SJHE_CORE_API sjhe_core_status sjhe_core_initialize(void);

/* Moves the core to SHUTDOWN. A later initialize call may initialize it again. */
SJHE_CORE_API sjhe_core_status sjhe_core_shutdown(void);

/* Returns the current lifecycle state. */
SJHE_CORE_API sjhe_core_state sjhe_core_get_state(void);

/* Returns a stable, static description for a status code. */
SJHE_CORE_API const char* sjhe_core_status_string(sjhe_core_status status);

#ifdef __cplusplus
}
#endif

#endif /* SJHE_CORE_H */

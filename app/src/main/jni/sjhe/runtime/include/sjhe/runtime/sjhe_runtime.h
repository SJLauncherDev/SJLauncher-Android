#ifndef SJHE_RUNTIME_H
#define SJHE_RUNTIME_H

#include <stdint.h>

#if defined(__GNUC__)
#define SJHE_RUNTIME_API __attribute__((visibility("default")))
#else
#define SJHE_RUNTIME_API
#endif

#ifdef __cplusplus
extern "C" {
#endif

#define SJHE_RUNTIME_ABI_VERSION 1u
#define SJHE_RUNTIME_PROFILE_VERSION_CAPACITY 16u
#define SJHE_RUNTIME_ADAPTER_ABI_VERSION 1u

typedef enum sjhe_runtime_status {
    SJHE_RUNTIME_STATUS_OK = 0,
    SJHE_RUNTIME_STATUS_INVALID_ARGUMENT = 1,
    SJHE_RUNTIME_STATUS_INVALID_STATE = 2,
    SJHE_RUNTIME_STATUS_UNSUPPORTED_VERSION = 3,
    SJHE_RUNTIME_STATUS_CORE_ERROR = 4
} sjhe_runtime_status;

typedef enum sjhe_runtime_state {
    SJHE_RUNTIME_STATE_UNINITIALIZED = 0,
    SJHE_RUNTIME_STATE_INITIALIZED = 1,
    SJHE_RUNTIME_STATE_SHUTDOWN = 2
} sjhe_runtime_state;

typedef struct sjhe_runtime_profile_info {
    uint32_t struct_size;
    uint32_t adapter_abi_version;
    char game_version[SJHE_RUNTIME_PROFILE_VERSION_CAPACITY];
} sjhe_runtime_profile_info;

/* Returns the stable runtime C ABI version. */
SJHE_RUNTIME_API uint32_t sjhe_runtime_get_abi_version(void);

/* Selects only an exact, registered game-version profile. */
SJHE_RUNTIME_API sjhe_runtime_status sjhe_runtime_select_profile(const char* game_version);

/* Copies the selected profile into a caller-owned structure. */
SJHE_RUNTIME_API sjhe_runtime_status sjhe_runtime_get_selected_profile(
        sjhe_runtime_profile_info* info);

/* Initializes runtime integration after core and a supported profile are ready. */
SJHE_RUNTIME_API sjhe_runtime_status sjhe_runtime_initialize(void);

/* Shuts down runtime integration. This does not launch or stop a game process. */
SJHE_RUNTIME_API sjhe_runtime_status sjhe_runtime_shutdown(void);

/* Returns the runtime integration lifecycle state. */
SJHE_RUNTIME_API sjhe_runtime_state sjhe_runtime_get_state(void);

/* Returns a stable static description for a status code. */
SJHE_RUNTIME_API const char* sjhe_runtime_status_string(sjhe_runtime_status status);

#ifdef __cplusplus
}
#endif

#endif /* SJHE_RUNTIME_H */

#ifndef SJHE_COORDINATOR_H
#define SJHE_COORDINATOR_H

#include <stdint.h>

#include "sjhe/exec/sjhe_exec.h"
#include "sjhe/platform/sjhe_platform.h"
#include "sjhe/renderer/sjhe_renderer.h"

#ifdef __cplusplus
extern "C" {
#endif

#define SJHE_COORDINATOR_ABI_VERSION 1u

typedef enum sjhe_coordinator_status {
    SJHE_COORDINATOR_OK = 0,
    SJHE_COORDINATOR_INVALID_ARGUMENT = 1,
    SJHE_COORDINATOR_INVALID_STATE = 2,
    SJHE_COORDINATOR_RUNTIME_ERROR = 3,
    SJHE_COORDINATOR_PLATFORM_ERROR = 4,
    SJHE_COORDINATOR_RENDERER_ERROR = 5,
    SJHE_COORDINATOR_EXEC_ERROR = 6,
    SJHE_COORDINATOR_ROLLBACK_ERROR = 7
} sjhe_coordinator_status;

typedef enum sjhe_coordinator_state {
    SJHE_COORDINATOR_STOPPED = 0,
    SJHE_COORDINATOR_STARTING = 1,
    SJHE_COORDINATOR_RUNNING = 2,
    SJHE_COORDINATOR_STOPPING = 3,
    SJHE_COORDINATOR_FAILED = 4
} sjhe_coordinator_state;

typedef struct sjhe_coordinator_config {
    uint32_t struct_size;
    const char* game_version;
    sjhe_platform_info platform;
    sjhe_render_backend requested_backend;
    uint32_t compatibility_available;
    sjhe_exec_render_spec execution;
} sjhe_coordinator_config;

uint32_t sjhe_coordinator_get_abi_version(void);
sjhe_coordinator_status sjhe_coordinator_start(const sjhe_coordinator_config* config);
sjhe_coordinator_status sjhe_coordinator_shutdown(void);
sjhe_coordinator_state sjhe_coordinator_get_state(void);
const char* sjhe_coordinator_status_string(sjhe_coordinator_status status);

#ifdef __cplusplus
}
#endif
#endif

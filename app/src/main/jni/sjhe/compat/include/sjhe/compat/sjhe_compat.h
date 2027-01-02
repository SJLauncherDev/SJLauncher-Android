#ifndef SJHE_COMPAT_SJHE_COMPAT_H
#define SJHE_COMPAT_SJHE_COMPAT_H

#include <stdint.h>

#if defined(__GNUC__)
#define SJHE_COMPAT_API __attribute__((visibility("default")))
#else
#define SJHE_COMPAT_API
#endif

#ifdef __cplusplus
extern "C" {
#endif

#define SJHE_COMPAT_ABI_VERSION 1u
#define SJHE_COMPAT_VERSION_CAPACITY 16u
#define SJHE_COMPAT_ID_CAPACITY 32u

typedef enum sjhe_compat_status {
    SJHE_COMPAT_OK = 0,
    SJHE_COMPAT_INVALID_ARGUMENT = 1,
    SJHE_COMPAT_UNSUPPORTED_VERSION = 2,
    SJHE_COMPAT_BUFFER_TOO_SMALL = 3
} sjhe_compat_status;

typedef struct sjhe_compat_profile {
    uint32_t struct_size;
    uint32_t compat_abi_version;
    uint32_t contract_revision;
    uint32_t flags;
    char game_version[SJHE_COMPAT_VERSION_CAPACITY];
    char adapter_id[SJHE_COMPAT_ID_CAPACITY];
} sjhe_compat_profile;

/* Stable public ABI version for the compatibility bridge. */
SJHE_COMPAT_API uint32_t sjhe_compat_get_abi_version(void);

/* Resolves only an exact registered version; no nearest-version fallback. */
SJHE_COMPAT_API sjhe_compat_status sjhe_compat_resolve(
        const char* game_version, sjhe_compat_profile* out_profile);

/* Returns the number of exact-version descriptors currently registered. */
SJHE_COMPAT_API uint32_t sjhe_compat_profile_count(void);

/* Returns a stable status description. */
SJHE_COMPAT_API const char* sjhe_compat_status_string(sjhe_compat_status status);

#ifdef __cplusplus
}
#endif

#endif /* SJHE_COMPAT_SJHE_COMPAT_H */

#ifndef SJHE_STARLING_BRIDGE_H
#define SJHE_STARLING_BRIDGE_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/*
 * SJHE Starling v0.9.0 metadata bridge.
 * Version identity only: no packet codecs, sessions, world, gameplay, or
 * renderer APIs are exposed by this ABI revision.
 */
#define SJHE_STARLING_BRIDGE_ABI_VERSION 1u

uint32_t sjhe_starling_bridge_abi_version(void);
int32_t sjhe_starling_protocol_version(void);
int32_t sjhe_starling_data_version(void);

/* Process-lifetime, NUL-terminated UTF-8 string ("26.3"). */
const char *sjhe_starling_game_version(void);

#ifdef __cplusplus
} /* extern "C" */
#endif

#endif /* SJHE_STARLING_BRIDGE_H */

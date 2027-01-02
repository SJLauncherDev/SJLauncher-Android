#ifndef SJHE_STARLING_BRIDGE_H
#define SJHE_STARLING_BRIDGE_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

uint32_t sjhe_starling_bridge_abi_version(void);
int32_t sjhe_starling_protocol_version(void);
int32_t sjhe_starling_data_version(void);
const char *sjhe_starling_game_version(void);

#ifdef __cplusplus
}
#endif

#endif /* SJHE_STARLING_BRIDGE_H */

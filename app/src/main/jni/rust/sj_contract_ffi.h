#ifndef SJ_CONTRACT_FFI_H
#define SJ_CONTRACT_FFI_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define SJ_CONTRACT_ABI_VERSION 1u

#define SJ_CONTRACT_INVALID             (UINT64_C(1) << 0)
#define SJ_CONTRACT_MISSING_RUNTIME     (UINT64_C(1) << 1)
#define SJ_CONTRACT_MISSING_JVM         (UINT64_C(1) << 2)
#define SJ_CONTRACT_MISSING_GAME        (UINT64_C(1) << 3)
#define SJ_CONTRACT_MISSING_NATIVES     (UINT64_C(1) << 4)
#define SJ_CONTRACT_MISSING_CLASSPATH   (UINT64_C(1) << 5)
#define SJ_CONTRACT_UNSUPPORTED_RENDERER (UINT64_C(1) << 6)
#define SJ_CONTRACT_INVALID_INPUT       (UINT64_C(1) << 7)

/* All strings are UTF-8, NUL-terminated and borrowed for one call. */
typedef struct SjLaunchRequestV1 {
    uint32_t contract_version;
    const char *request_id;
    const char *java_home;
    const char *java_executable;
    const char *jvm_library;
    const char *game_directory;
    const char *natives_directory;
    const char *minecraft_version;
    const char *renderer_id;
    const char *const *classpath_entries;
    size_t classpath_len;
} SjLaunchRequestV1;

uint32_t sj_contract_abi_version(void);
uint32_t sj_contract_version(void);

/* Returns zero when accepted, otherwise a stable diagnostic bitmask.
 * This result is shadow diagnostics only, never the launch decision.
 */
uint64_t sj_contract_validate_v1(const SjLaunchRequestV1 *request);

#ifdef __cplusplus
}
#endif

#endif /* SJ_CONTRACT_FFI_H */

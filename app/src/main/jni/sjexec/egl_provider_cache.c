#define _POSIX_C_SOURCE 200809L
#include "egl_provider_cache.h"

#include <pthread.h>
#include <stdlib.h>
#include <string.h>

typedef struct sj_egl_provider_entry {
    char* path;
    bool use_bypass;
    void* handle;
    struct sj_egl_provider_entry* next;
} sj_egl_provider_entry_t;

static pthread_mutex_t g_mutex = PTHREAD_MUTEX_INITIALIZER;
static sj_egl_provider_entry_t* g_entries = NULL;
static void* g_active_handle = NULL;

static void* acquire_locked(const char* path, bool use_bypass,
                            sj_egl_provider_open_fn open_provider, void* user_data) {
    for (sj_egl_provider_entry_t* entry = g_entries; entry; entry = entry->next) {
        if (entry->use_bypass == use_bypass && strcmp(entry->path, path) == 0) {
            return entry->handle;
        }
    }

    sj_egl_provider_entry_t* entry = calloc(1, sizeof(*entry));
    if (entry == NULL) return NULL;
    entry->path = strdup(path);
    if (entry->path == NULL) {
        free(entry);
        return NULL;
    }

    entry->handle = open_provider(path, use_bypass, user_data);
    if (entry->handle == NULL) {
        free(entry->path);
        free(entry);
        return NULL;
    }

    entry->use_bypass = use_bypass;
    entry->next = g_entries;
    g_entries = entry;
    return entry->handle;
}

bool sj_egl_provider_configure(const char* path, bool use_bypass,
                               sj_egl_provider_open_fn open_provider, void* user_data) {
    if (path == NULL || path[0] == '\0' || open_provider == NULL) return false;

    pthread_mutex_lock(&g_mutex);
    void* handle = acquire_locked(path, use_bypass, open_provider, user_data);
    if (handle == NULL) {
        pthread_mutex_unlock(&g_mutex);
        return false;
    }

    /* Publish the active handle only after a successful provider acquisition. */
    g_active_handle = handle;
    pthread_mutex_unlock(&g_mutex);
    return true;
}

void* sj_egl_provider_acquire_current(void) {
    pthread_mutex_lock(&g_mutex);
    void* handle = g_active_handle;
    pthread_mutex_unlock(&g_mutex);
    return handle;
}

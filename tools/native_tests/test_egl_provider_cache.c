#include "egl_provider_cache.h"

#include <assert.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>

typedef struct {
    pthread_mutex_t mutex;
    int calls;
    int fail_next;
} fake_loader_t;

static void* fake_open(const char* path, bool bypass, void* opaque) {
    fake_loader_t* loader = opaque;
    pthread_mutex_lock(&loader->mutex);
    loader->calls++;
    int fail = loader->fail_next;
    loader->fail_next = 0;
    pthread_mutex_unlock(&loader->mutex);
    if (fail) return NULL;
    return (void*) (uintptr_t) (strlen(path) + (bypass ? 100 : 10));
}

typedef struct {
    fake_loader_t* loader;
    void* expected;
    int failed;
} thread_arg_t;

static void* acquire_thread(void* opaque) {
    thread_arg_t* arg = opaque;
    for (int i = 0; i < 1000; i++) {
        if (!sj_egl_provider_configure("/missing/libEGL.so", false,
                                       fake_open, arg->loader) ||
            sj_egl_provider_acquire_current() != arg->expected) {
            arg->failed = 1;
            break;
        }
    }
    return NULL;
}

int main(void) {
    fake_loader_t loader = { PTHREAD_MUTEX_INITIALIZER, 0, 0 };
    assert(!sj_egl_provider_configure(NULL, false, fake_open, &loader));
    assert(!sj_egl_provider_configure("", false, fake_open, &loader));
    assert(sj_egl_provider_acquire_current() == NULL);

    assert(sj_egl_provider_configure("/system/lib64/libEGL.so", false, fake_open, &loader));
    void* first = sj_egl_provider_acquire_current();
    assert(first != NULL && loader.calls == 1);

    assert(sj_egl_provider_configure("/system/lib64/libEGL.so", false, fake_open, &loader));
    assert(sj_egl_provider_acquire_current() == first && loader.calls == 1);

    assert(sj_egl_provider_configure("/vendor/lib64/egl/libEGL.so", false, fake_open, &loader));
    void* second = sj_egl_provider_acquire_current();
    assert(second != NULL && second != first && loader.calls == 2);

    assert(sj_egl_provider_configure("/system/lib64/libEGL.so", true, fake_open, &loader));
    void* third = sj_egl_provider_acquire_current();
    assert(third != NULL && third != first && loader.calls == 3);

    loader.fail_next = 1;
    assert(!sj_egl_provider_configure("/missing/libEGL.so", false, fake_open, &loader));
    assert(sj_egl_provider_acquire_current() == third);

    assert(sj_egl_provider_configure("/missing/libEGL.so", false, fake_open, &loader));
    void* fourth = sj_egl_provider_acquire_current();
    assert(fourth != NULL && fourth != third && loader.calls == 5);

    thread_arg_t args[8];
    pthread_t threads[8];
    for (int i = 0; i < 8; i++) {
        args[i] = (thread_arg_t) { &loader, fourth, 0 };
        assert(pthread_create(&threads[i], NULL, acquire_thread, &args[i]) == 0);
    }
    for (int i = 0; i < 8; i++) {
        assert(pthread_join(threads[i], NULL) == 0);
        assert(args[i].failed == 0);
    }
    assert(loader.calls == 5);

    puts("SJExec EGL provider native tests: PASS");
    return 0;
}

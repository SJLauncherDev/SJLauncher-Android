//
// Created by maks on 30.06.2026.
//

#include <sjexec.h>
#include <jni.h>
#include <string.h>
#include <stdlib.h>
#include <stdio.h>
#include <pthread.h>
#include <driver_helper/nsbypass.h>
#include <dlfcn.h>

#include "utils.h"
#include "egl_provider_cache.h"

sjexec_renderspec_t sjexec_renderspec;

const char* sjexec_native_dir = NULL;

static void* open_egl_provider(const char* path, bool use_bypass, void* user_data) {
    (void) user_data;
    const int flags = RTLD_LOCAL | RTLD_NOW;
    if(use_bypass) {
        struct android_namespace_t* ns = get_primary_namespace();
        if(ns == NULL) return NULL;
        return linker_ns_dlopen(ns, path, flags);
    }
    return dlopen(path, flags);
}

JNIEXPORT jboolean JNICALL
Java_com_eka_sjlauncher_SJExec_prepareEgl(JNIEnv *env, jclass clazz, jstring egl_path,
                                               jboolean use_bypass, jboolean use_gles,
                                               jint gles_version) {
    (void) clazz;
    if(egl_path == NULL) return JNI_FALSE;

    const char* utf_path = (*env)->GetStringUTFChars(env, egl_path, NULL);
    if(utf_path == NULL) return JNI_FALSE;
    const bool configured = sj_egl_provider_configure(
            utf_path, use_bypass == JNI_TRUE, open_egl_provider, NULL);
    if(!configured) {
        printf("SJExec: Failed to load EGL provider '%s' (bypass=%d)\n",
               utf_path, use_bypass == JNI_TRUE ? 1 : 0);
        (*env)->ReleaseStringUTFChars(env, egl_path, utf_path);
        return JNI_FALSE;
    }

    sjexec_renderspec.force_gles_context = use_gles == JNI_TRUE;
    sjexec_renderspec.override_major_version = gles_version;
    printf("SJExec: Loaded EGL %s (sjexec namespace: %d)\n",
           utf_path, use_bypass == JNI_TRUE ? 1 : 0);
    (*env)->ReleaseStringUTFChars(env, egl_path, utf_path);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_eka_sjlauncher_SJExec_setNativeLibraryDir(JNIEnv *env, jclass clazz, jstring dir) {
    (void) clazz;
    save_jvm_string(env, (char **) &sjexec_native_dir, dir);
}

JNIEXPORT void JNICALL
Java_com_eka_sjlauncher_SJExec_setDisplayParams(JNIEnv *env, jclass clazz, jint width,
                                                     jint height, jfloat hz) {
    (void) env;
    (void) clazz;
    sjexec_renderspec.disp_width = width;
    sjexec_renderspec.disp_height = height;
    sjexec_renderspec.disp_hz = hz;
}

void* sjexec_acq_egl_handle(void) {
    return sj_egl_provider_acquire_current();
}

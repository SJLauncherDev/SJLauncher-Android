//
// Created by whbex on 12.08.2026.
//

#ifndef SJLAUNCHER_UTILS_H
#define SJLAUNCHER_UTILS_H

#include <jni.h>
#include "driver_helper/nsbypass.h"

void save_jvm_string(JNIEnv* env, char** target, jstring str);
struct android_namespace_t *get_primary_namespace();

#endif //SJLAUNCHER_UTILS_H

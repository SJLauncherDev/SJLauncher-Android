#include "sjhe/host/sjhe_host.h"

#include <jni.h>

namespace {

jint native_initialize(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_host_initialize());
}

jint native_shutdown(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_host_shutdown());
}

jint native_get_state(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_host_get_state());
}

jint native_get_host_abi_version(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_host_get_abi_version());
}

jint native_get_core_abi_version(JNIEnv*, jclass) {
    sjhe_host_info info{};
    info.struct_size = sizeof(info);
    if (sjhe_host_get_info(&info) != SJHE_HOST_STATUS_OK) return 0;
    return static_cast<jint>(info.core_abi_version);
}

JNINativeMethod kHostMethods[] = {
    {const_cast<char*>("nativeInitialize"), const_cast<char*>("()I"), reinterpret_cast<void*>(native_initialize)},
    {const_cast<char*>("nativeShutdown"), const_cast<char*>("()I"), reinterpret_cast<void*>(native_shutdown)},
    {const_cast<char*>("nativeGetState"), const_cast<char*>("()I"), reinterpret_cast<void*>(native_get_state)},
    {const_cast<char*>("nativeGetHostAbiVersion"), const_cast<char*>("()I"), reinterpret_cast<void*>(native_get_host_abi_version)},
    {const_cast<char*>("nativeGetCoreAbiVersion"), const_cast<char*>("()I"), reinterpret_cast<void*>(native_get_core_abi_version)},
};

}  // namespace

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    if (vm == nullptr) return JNI_ERR;

    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK || env == nullptr) {
        return JNI_ERR;
    }

    jclass host_class = env->FindClass("com/eka/sjlauncher/engine/sjhe/host/SJHEHost");
    if (host_class == nullptr) return JNI_ERR;

    const jint method_count = static_cast<jint>(sizeof(kHostMethods) / sizeof(kHostMethods[0]));
    const jint registration = env->RegisterNatives(host_class, kHostMethods, method_count);
    env->DeleteLocalRef(host_class);
    return registration == JNI_OK ? JNI_VERSION_1_6 : JNI_ERR;
}

#include "sjhe/host/sjhe_host.h"
#include "sjhe/coordinator/sjhe_coordinator.h"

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


jint coordinator_start(JNIEnv* env, jclass, jstring game_version,
        jint android_api, jint vulkan_available, jint vulkan_api,
        jint gles_available, jint gles_major, jint gles_minor,
        jint egl_available, jint window_available, jint requested_backend,
        jint compatibility_available, jint force_gles, jint override_major,
        jint display_width, jint display_height, jfloat refresh_rate) {
    if (game_version == nullptr) return SJHE_COORDINATOR_INVALID_ARGUMENT;
    const char* version = env->GetStringUTFChars(game_version, nullptr);
    if (version == nullptr) return SJHE_COORDINATOR_INVALID_ARGUMENT;

    sjhe_coordinator_config config{};
    config.struct_size = sizeof(config);
    config.game_version = version;
    config.platform.struct_size = sizeof(config.platform);
    config.platform.android_api_level = static_cast<uint32_t>(android_api);
    config.platform.vulkan_available = static_cast<uint32_t>(vulkan_available);
    config.platform.vulkan_api_version = static_cast<uint32_t>(vulkan_api);
    config.platform.opengles_available = static_cast<uint32_t>(gles_available);
    config.platform.opengles_major = static_cast<uint32_t>(gles_major);
    config.platform.opengles_minor = static_cast<uint32_t>(gles_minor);
    config.platform.egl_available = static_cast<uint32_t>(egl_available);
    config.platform.native_window_available = static_cast<uint32_t>(window_available);
    config.requested_backend = static_cast<sjhe_render_backend>(requested_backend);
    config.compatibility_available = static_cast<uint32_t>(compatibility_available);
    config.execution.struct_size = sizeof(config.execution);
    config.execution.force_gles_context = force_gles;
    config.execution.override_major_version = override_major;
    config.execution.display_width = display_width;
    config.execution.display_height = display_height;
    config.execution.display_refresh_rate = refresh_rate;

    const sjhe_coordinator_status status = sjhe_coordinator_start(&config);
    env->ReleaseStringUTFChars(game_version, version);
    return static_cast<jint>(status);
}

jint coordinator_shutdown(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_coordinator_shutdown());
}

jint coordinator_get_state(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_coordinator_get_state());
}

JNINativeMethod kCoordinatorMethods[] = {
    {const_cast<char*>("nativeStart"),
     const_cast<char*>("(Ljava/lang/String;IIIIIIIIIIIIIIIF)I"),
     reinterpret_cast<void*>(coordinator_start)},
    {const_cast<char*>("nativeShutdown"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(coordinator_shutdown)},
    {const_cast<char*>("nativeGetState"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(coordinator_get_state)},
};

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
    if (registration != JNI_OK) return JNI_ERR;

    jclass coordinator_class = env->FindClass(
            "com/eka/sjlauncher/engine/sjhe/SJHERuntimeCoordinator");
    if (coordinator_class == nullptr) return JNI_ERR;
    const jint coordinator_count = static_cast<jint>(
            sizeof(kCoordinatorMethods) / sizeof(kCoordinatorMethods[0]));
    const jint coordinator_registration = env->RegisterNatives(
            coordinator_class, kCoordinatorMethods, coordinator_count);
    env->DeleteLocalRef(coordinator_class);
    return coordinator_registration == JNI_OK ? JNI_VERSION_1_6 : JNI_ERR;
}

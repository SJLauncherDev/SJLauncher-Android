#include "sjhe/host/sjhe_host.h"
#include "sjhe/coordinator/sjhe_coordinator.h"
#include "sjhe/renderer/sjhe_egl.h"
#include "sjhe/renderer/sjhe_renderer.h"

#include <jni.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <mutex>
#include <cstring>

namespace {

std::mutex g_surface_mutex;
ANativeWindow* g_attached_window = nullptr;
bool g_egl_created = false;

jint release_attached_window_locked() {
    if (g_attached_window == nullptr) return 0;
    if (g_egl_created) {
        if (sjhe_egl_destroy() != SJHE_EGL_OK) return SJHE_EGL_INVALID_STATE;
        g_egl_created = false;
    }
    const sjhe_platform_state state = sjhe_platform_get_state();
    if (state == SJHE_PLATFORM_STATE_SURFACE_ATTACHED) {
        const sjhe_platform_status status = sjhe_platform_detach_window();
        if (status != SJHE_PLATFORM_STATUS_OK) return static_cast<jint>(status);
    }
    ANativeWindow_release(g_attached_window);
    g_attached_window = nullptr;
    return 0;
}

jint native_attach_surface(JNIEnv* env, jclass, jobject surface) {
    if (env == nullptr || surface == nullptr) return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (window == nullptr) return 4;
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (g_attached_window != nullptr) {
        ANativeWindow_release(window);
        return SJHE_PLATFORM_STATUS_INVALID_STATE;
    }
    const sjhe_platform_status status = sjhe_platform_attach_window(
            reinterpret_cast<uintptr_t>(window));
    if (status != SJHE_PLATFORM_STATUS_OK) {
        ANativeWindow_release(window);
        return static_cast<jint>(status);
    }
    if (sjhe_renderer_get_active_backend() == SJHE_RENDER_BACKEND_OPENGL_ES) {
        sjhe_platform_info platform_info{};
        platform_info.struct_size = sizeof(platform_info);
        if (sjhe_platform_get_info(&platform_info) != SJHE_PLATFORM_STATUS_OK) {
            sjhe_platform_detach_window();
            ANativeWindow_release(window);
            return SJHE_PLATFORM_STATUS_INVALID_STATE;
        }
        const uint32_t major = platform_info.opengles_major >= 3u ? 3u : 2u;
        const sjhe_egl_status egl_status = sjhe_egl_create(
                reinterpret_cast<uintptr_t>(window), major);
        if (egl_status != SJHE_EGL_OK) {
            sjhe_platform_detach_window();
            ANativeWindow_release(window);
            return static_cast<jint>(egl_status);
        }
        g_egl_created = true;
    }
    g_attached_window = window;
    return SJHE_PLATFORM_STATUS_OK;
}

jint native_make_egl_current(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (!g_egl_created) return SJHE_EGL_INVALID_STATE;
    return static_cast<jint>(sjhe_egl_make_current());
}

jint native_swap_egl_buffers(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (!g_egl_created) return SJHE_EGL_INVALID_STATE;
    return static_cast<jint>(sjhe_egl_swap_buffers());
}

jint native_begin_egl_frame(JNIEnv*, jclass, jfloat red, jfloat green,
                            jfloat blue, jfloat alpha) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (!g_egl_created) return SJHE_EGL_INVALID_STATE;
    return static_cast<jint>(sjhe_egl_begin_frame(red, green, blue, alpha));
}

jint native_end_egl_frame(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (!g_egl_created) return SJHE_EGL_INVALID_STATE;
    return static_cast<jint>(sjhe_egl_end_frame());
}

jint native_gles_create_shader(JNIEnv* env, jclass, jint type, jstring source, jintArray output) {
    if (env == nullptr || source == nullptr || output == nullptr || env->GetArrayLength(output) < 1)
        return SJHE_EGL_INVALID_ARGUMENT;
    const char* chars = env->GetStringUTFChars(source, nullptr);
    if (chars == nullptr) return SJHE_EGL_INVALID_ARGUMENT;
    const jsize length = env->GetStringUTFLength(source);
    uint32_t shader_id = 0;
    const sjhe_egl_status status = sjhe_gles_create_shader(
            static_cast<uint32_t>(type), chars, static_cast<uint32_t>(length), &shader_id);
    env->ReleaseStringUTFChars(source, chars);
    if (status == SJHE_EGL_OK) {
        const jint value = static_cast<jint>(shader_id);
        env->SetIntArrayRegion(output, 0, 1, &value);
    }
    return static_cast<jint>(status);
}

jint native_gles_create_program(JNIEnv* env, jclass, jint vertex, jint fragment, jintArray output) {
    if (env == nullptr || output == nullptr || env->GetArrayLength(output) < 1)
        return SJHE_EGL_INVALID_ARGUMENT;
    uint32_t program_id = 0;
    const sjhe_egl_status status = sjhe_gles_create_program(
            static_cast<uint32_t>(vertex), static_cast<uint32_t>(fragment), &program_id);
    if (status == SJHE_EGL_OK) {
        const jint value = static_cast<jint>(program_id);
        env->SetIntArrayRegion(output, 0, 1, &value);
    }
    return static_cast<jint>(status);
}

jint native_gles_create_buffer(JNIEnv* env, jclass, jint target, jbyteArray bytes,
                               jint usage, jintArray output) {
    if (env == nullptr || bytes == nullptr || output == nullptr || env->GetArrayLength(output) < 1)
        return SJHE_EGL_INVALID_ARGUMENT;
    const jsize length = env->GetArrayLength(bytes);
    if (length <= 0) return SJHE_EGL_INVALID_ARGUMENT;
    jbyte* data = env->GetByteArrayElements(bytes, nullptr);
    if (data == nullptr) return SJHE_EGL_INVALID_ARGUMENT;
    uint32_t buffer_id = 0;
    const sjhe_egl_status status = sjhe_gles_create_buffer(
            static_cast<uint32_t>(target), data, static_cast<uint32_t>(length),
            static_cast<uint32_t>(usage), &buffer_id);
    env->ReleaseByteArrayElements(bytes, data, JNI_ABORT);
    if (status == SJHE_EGL_OK) {
        const jint value = static_cast<jint>(buffer_id);
        env->SetIntArrayRegion(output, 0, 1, &value);
    }
    return static_cast<jint>(status);
}

jint native_gles_create_texture(JNIEnv* env, jclass, jint width, jint height,
                                jbyteArray pixels, jintArray output) {
    if (env == nullptr || width <= 0 || height <= 0 || pixels == nullptr
            || output == nullptr || env->GetArrayLength(output) < 1)
        return SJHE_EGL_INVALID_ARGUMENT;
    const int64_t pixel_count = static_cast<int64_t>(width) * height;
    if (pixel_count <= 0 || pixel_count > 0x7fffffffLL / 4LL
            || pixel_count * 4LL > env->GetArrayLength(pixels))
        return SJHE_EGL_INVALID_ARGUMENT;
    jbyte* data = env->GetByteArrayElements(pixels, nullptr);
    if (data == nullptr) return SJHE_EGL_INVALID_ARGUMENT;
    uint32_t texture_id = 0;
    const sjhe_egl_status status = sjhe_gles_create_texture_rgba(
            static_cast<uint32_t>(width), static_cast<uint32_t>(height), data, &texture_id);
    env->ReleaseByteArrayElements(pixels, data, JNI_ABORT);
    if (status == SJHE_EGL_OK) {
        const jint value = static_cast<jint>(texture_id);
        env->SetIntArrayRegion(output, 0, 1, &value);
    }
    return static_cast<jint>(status);
}

jint native_gles_delete_resource(JNIEnv*, jclass, jint type, jint id) {
    return static_cast<jint>(sjhe_gles_delete_resource(
            static_cast<uint32_t>(type), static_cast<uint32_t>(id)));
}

jint native_gles_release_all(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_gles_release_all_resources());
}

jint native_gles_use_program(JNIEnv*, jclass, jint id) {
    return static_cast<jint>(sjhe_gles_use_program(static_cast<uint32_t>(id)));
}
jint native_gles_bind_array_buffer(JNIEnv*, jclass, jint id) {
    return static_cast<jint>(sjhe_gles_bind_array_buffer(static_cast<uint32_t>(id)));
}
jint native_gles_bind_element_buffer(JNIEnv*, jclass, jint id) {
    return static_cast<jint>(sjhe_gles_bind_element_buffer(static_cast<uint32_t>(id)));
}
jint native_gles_set_vertex_attribute(JNIEnv*, jclass, jint location, jint components,
        jint type, jboolean normalized, jint stride, jlong offset) {
    if (location < 0 || stride < 0 || offset < 0) return SJHE_EGL_INVALID_ARGUMENT;
    return static_cast<jint>(sjhe_gles_set_vertex_attribute(
            static_cast<uint32_t>(location), static_cast<uint32_t>(components),
            static_cast<uint32_t>(type), normalized == JNI_TRUE ? 1u : 0u,
            static_cast<uint32_t>(stride), static_cast<uintptr_t>(offset)));
}
jint native_gles_draw_arrays(JNIEnv*, jclass, jint mode, jint first, jint count) {
    if (first < 0 || count < 0) return SJHE_EGL_INVALID_ARGUMENT;
    return static_cast<jint>(sjhe_gles_draw_arrays(
            static_cast<uint32_t>(mode), first, static_cast<uint32_t>(count)));
}
jint native_gles_draw_elements(JNIEnv*, jclass, jint mode, jint count, jint type, jlong offset) {
    if (count < 0 || offset < 0) return SJHE_EGL_INVALID_ARGUMENT;
    return static_cast<jint>(sjhe_gles_draw_elements(
            static_cast<uint32_t>(mode), static_cast<uint32_t>(count),
            static_cast<uint32_t>(type), static_cast<uintptr_t>(offset)));
}
jint native_gles_bind_texture(JNIEnv*, jclass, jint id, jint unit) {
    if (unit < 0) return SJHE_EGL_INVALID_ARGUMENT;
    return static_cast<jint>(sjhe_gles_bind_texture_2d(
            static_cast<uint32_t>(id), static_cast<uint32_t>(unit)));
}


jint native_gles_uniform_location(JNIEnv* e,jclass,jint p,jstring n,jintArray out){if(!e||!n||!out||e->GetArrayLength(out)<1)return SJHE_EGL_INVALID_ARGUMENT;const char* s=e->GetStringUTFChars(n,nullptr);if(!s)return SJHE_EGL_INVALID_ARGUMENT;int32_t loc=-1;auto st=sjhe_gles_get_uniform_location(static_cast<uint32_t>(p),s,&loc);e->ReleaseStringUTFChars(n,s);if(st==SJHE_EGL_OK){jint v=loc;e->SetIntArrayRegion(out,0,1,&v);}return static_cast<jint>(st);}
jint native_gles_uniform_int(JNIEnv*,jclass,jint l,jint v){return sjhe_gles_set_uniform_int(l,v);}
jint native_gles_uniform_float(JNIEnv*,jclass,jint l,jfloat v){return sjhe_gles_set_uniform_float(l,v);}
jint native_gles_uniform_vec(JNIEnv* e,jclass,jint l,jfloatArray a){if(!e||!a)return SJHE_EGL_INVALID_ARGUMENT;jsize n=e->GetArrayLength(a);if(n<2||n>4)return SJHE_EGL_INVALID_ARGUMENT;jfloat v[4]={};e->GetFloatArrayRegion(a,0,n,v);if(e->ExceptionCheck())return SJHE_EGL_INVALID_ARGUMENT;return sjhe_gles_set_uniform_vec(l,static_cast<uint32_t>(n),v);}
jint native_gles_uniform_mat4(JNIEnv* e,jclass,jint l,jfloatArray a){if(!e||!a||e->GetArrayLength(a)!=16)return SJHE_EGL_INVALID_ARGUMENT;jfloat v[16]={};e->GetFloatArrayRegion(a,0,16,v);if(e->ExceptionCheck())return SJHE_EGL_INVALID_ARGUMENT;return sjhe_gles_set_uniform_mat4(l,v,1u);}
jint native_gles_material(JNIEnv* e,jclass,jint p,jint cl,jint sl,jfloatArray a,jint t,jint u){if(!e||!a||e->GetArrayLength(a)!=4||t<0||u<0)return SJHE_EGL_INVALID_ARGUMENT;jfloat v[4]={};e->GetFloatArrayRegion(a,0,4,v);if(e->ExceptionCheck())return SJHE_EGL_INVALID_ARGUMENT;return sjhe_gles_bind_material(static_cast<uint32_t>(p),cl,sl,v,static_cast<uint32_t>(t),static_cast<uint32_t>(u));}
jint native_clear_egl_current(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (!g_egl_created) return SJHE_EGL_INVALID_STATE;
    return static_cast<jint>(sjhe_egl_clear_current());
}

jint native_update_surface_size(JNIEnv*, jclass, jint width, jint height) {
    if (width <= 0 || height <= 0) return SJHE_PLATFORM_STATUS_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (g_attached_window == nullptr) return SJHE_PLATFORM_STATUS_INVALID_STATE;
    const sjhe_platform_status status = sjhe_platform_update_surface_size(
            static_cast<uint32_t>(width), static_cast<uint32_t>(height));
    if (status != SJHE_PLATFORM_STATUS_OK) return static_cast<jint>(status);
    if (g_egl_created) return static_cast<jint>(sjhe_egl_resize(
            static_cast<uint32_t>(width), static_cast<uint32_t>(height)));
    return SJHE_PLATFORM_STATUS_OK;
}

jint native_detach_surface(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    if (g_attached_window == nullptr) return SJHE_PLATFORM_STATUS_INVALID_STATE;
    return release_attached_window_locked();
}

jint native_initialize(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_host_initialize());
}

jint native_shutdown(JNIEnv*, jclass) {
    {
        std::lock_guard<std::mutex> lock(g_surface_mutex);
        if (release_attached_window_locked() != 0) return SJHE_HOST_STATUS_INVALID_STATE;
    }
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
    {
        std::lock_guard<std::mutex> lock(g_surface_mutex);
        if (release_attached_window_locked() != 0) return SJHE_COORDINATOR_ROLLBACK_ERROR;
    }
    return static_cast<jint>(sjhe_coordinator_shutdown());
}

jint coordinator_get_state(JNIEnv*, jclass) {
    return static_cast<jint>(sjhe_coordinator_get_state());
}

JNINativeMethod kSurfaceMethods[] = {
    {const_cast<char*>("nativeAttachSurface"),
     const_cast<char*>("(Landroid/view/Surface;)I"), reinterpret_cast<void*>(native_attach_surface)},
    {const_cast<char*>("nativeDetachSurface"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(native_detach_surface)},
    {const_cast<char*>("nativeUpdateSurfaceSize"), const_cast<char*>("(II)I"),
     reinterpret_cast<void*>(native_update_surface_size)},
    {const_cast<char*>("nativeMakeEglCurrent"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(native_make_egl_current)},
    {const_cast<char*>("nativeSwapEglBuffers"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(native_swap_egl_buffers)},
    {const_cast<char*>("nativeBeginEglFrame"), const_cast<char*>("(FFFF)I"),
     reinterpret_cast<void*>(native_begin_egl_frame)},
    {const_cast<char*>("nativeEndEglFrame"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(native_end_egl_frame)},
    {const_cast<char*>("nativeClearEglCurrent"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(native_clear_egl_current)},
    {const_cast<char*>("nativeGlesCreateShader"), const_cast<char*>("(ILjava/lang/String;[I)I"),
     reinterpret_cast<void*>(native_gles_create_shader)},
    {const_cast<char*>("nativeGlesCreateProgram"), const_cast<char*>("(II[I)I"),
     reinterpret_cast<void*>(native_gles_create_program)},
    {const_cast<char*>("nativeGlesCreateBuffer"), const_cast<char*>("(I[BI[I)I"),
     reinterpret_cast<void*>(native_gles_create_buffer)},
    {const_cast<char*>("nativeGlesCreateTexture"), const_cast<char*>("(II[B[I)I"),
     reinterpret_cast<void*>(native_gles_create_texture)},
    {const_cast<char*>("nativeGlesDeleteResource"), const_cast<char*>("(II)I"),
     reinterpret_cast<void*>(native_gles_delete_resource)},
    {const_cast<char*>("nativeGlesReleaseAll"), const_cast<char*>("()I"),
     reinterpret_cast<void*>(native_gles_release_all)},
    {const_cast<char*>("nativeGlesUseProgram"), const_cast<char*>("(I)I"),
     reinterpret_cast<void*>(native_gles_use_program)},
    {const_cast<char*>("nativeGlesBindArrayBuffer"), const_cast<char*>("(I)I"),
     reinterpret_cast<void*>(native_gles_bind_array_buffer)},
    {const_cast<char*>("nativeGlesBindElementBuffer"), const_cast<char*>("(I)I"),
     reinterpret_cast<void*>(native_gles_bind_element_buffer)},
    {const_cast<char*>("nativeGlesSetVertexAttribute"), const_cast<char*>("(IIIZIJ)I"),
     reinterpret_cast<void*>(native_gles_set_vertex_attribute)},
    {const_cast<char*>("nativeGlesDrawArrays"), const_cast<char*>("(III)I"),
     reinterpret_cast<void*>(native_gles_draw_arrays)},
    {const_cast<char*>("nativeGlesDrawElements"), const_cast<char*>("(IIIJ)I"),
     reinterpret_cast<void*>(native_gles_draw_elements)},
    {const_cast<char*>("nativeGlesBindTexture"), const_cast<char*>("(II)I"), reinterpret_cast<void*>(native_gles_bind_texture)},
    {const_cast<char*>("nativeGlesUniformLocation"), const_cast<char*>("(ILjava/lang/String;[I)I"), reinterpret_cast<void*>(native_gles_uniform_location)},
    {const_cast<char*>("nativeGlesUniformInt"), const_cast<char*>("(II)I"), reinterpret_cast<void*>(native_gles_uniform_int)},
    {const_cast<char*>("nativeGlesUniformFloat"), const_cast<char*>("(IF)I"), reinterpret_cast<void*>(native_gles_uniform_float)},
    {const_cast<char*>("nativeGlesUniformVec"), const_cast<char*>("(I[F)I"), reinterpret_cast<void*>(native_gles_uniform_vec)},
    {const_cast<char*>("nativeGlesUniformMat4"), const_cast<char*>("(I[F)I"), reinterpret_cast<void*>(native_gles_uniform_mat4)},
    {const_cast<char*>("nativeGlesMaterial"), const_cast<char*>("(III[FII)I"), reinterpret_cast<void*>(native_gles_material)},
};

JNINativeMethod kCoordinatorMethods[] = {
    {const_cast<char*>("nativeStart"),
     const_cast<char*>("(Ljava/lang/String;IIIIIIIIIIIIIIF)I"),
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
    if (coordinator_registration != JNI_OK) return JNI_ERR;

    jclass surface_class = env->FindClass(
            "com/eka/sjlauncher/engine/sjhe/SJHESurfaceBridge");
    if (surface_class == nullptr) return JNI_ERR;
    const jint surface_count = static_cast<jint>(
            sizeof(kSurfaceMethods) / sizeof(kSurfaceMethods[0]));
    const jint surface_registration = env->RegisterNatives(
            surface_class, kSurfaceMethods, surface_count);
    env->DeleteLocalRef(surface_class);
    return surface_registration == JNI_OK ? JNI_VERSION_1_6 : JNI_ERR;
}

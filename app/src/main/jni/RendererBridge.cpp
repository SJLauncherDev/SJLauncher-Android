#include <jni.h>
#include <string>
#include "renderer/RendererLoader.h"
#include "renderer/RendererDetector.h"

extern "C" JNIEXPORT jint JNICALL
Java_com_eka_sjlauncher_renderer_RendererBridge_nativeInspectRenderer(
        JNIEnv* env, jclass, jstring rendererId) {
    if (rendererId == nullptr) return -1;
    const char* value = env->GetStringUTFChars(rendererId, nullptr);
    if (value == nullptr) return -2;
    const int result = sj::renderer::inspectBackend(value);
    env->ReleaseStringUTFChars(rendererId, value);
    return result;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_eka_sjlauncher_renderer_RendererBridge_nativeDeviceAbi(
        JNIEnv* env, jclass) {
    return env->NewStringUTF(sj::renderer::deviceAbi());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_eka_sjlauncher_renderer_RendererBridge_nativeGpuHintInternal(
        JNIEnv* env, jclass) {
    const std::string value = sj::renderer::gpuHint();
    return env->NewStringUTF(value.c_str());
}

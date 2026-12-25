#include <jni.h>
#include <android/log.h>

#include <dlfcn.h>
#include <unistd.h>
#include <stdlib.h>
#include <errno.h>
#include <string.h>

#include <vector>
#include <mutex>
#include <string>

#define TAG "SJNativeRuntime"

#define LOGI(...) \
    __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

#define LOGW(...) \
    __android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__)

#define LOGE(...) \
    __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

// --------------------------------------------------
// Runtime library handles
// --------------------------------------------------

static std::vector<void*> gRuntimeHandles;
static std::mutex gRuntimeMutex;
static std::string gLastDlopenError;

// --------------------------------------------------
// Android linker namespace update
// --------------------------------------------------

typedef void (*AndroidUpdateLdLibraryPath)(char*);

static bool updateAndroidLinkerPath(const char* libraryPath) {

    if (libraryPath == nullptr || libraryPath[0] == '\0') {
        LOGE("LD_LIBRARY_PATH is empty");
        return false;
    }

    void* libdlHandle = dlopen("libdl.so", RTLD_NOW);

    if (libdlHandle == nullptr) {
        const char* error = dlerror();
        LOGE(
                "Cannot open libdl.so: %s",
                error != nullptr ? error : "unknown error"
        );
        return false;
    }

    dlerror();

    void* symbol = dlsym(
            libdlHandle,
            "android_update_LD_LIBRARY_PATH"
    );

    if (symbol == nullptr) {
        dlerror();

        symbol = dlsym(
                libdlHandle,
                "__loader_android_update_LD_LIBRARY_PATH"
        );
    }

    if (symbol == nullptr) {
        const char* error = dlerror();

        LOGW(
                "Android linker path update symbol unavailable: %s",
                error != nullptr ? error : "unknown error"
        );

        dlclose(libdlHandle);
        return false;
    }

    AndroidUpdateLdLibraryPath updatePath =
            reinterpret_cast<AndroidUpdateLdLibraryPath>(symbol);

    // Android linker API expects a mutable char pointer.
    // The function is called synchronously.
    updatePath(const_cast<char*>(libraryPath));

    LOGI("Android linker library path updated");

    // Keep libdl handle open while the runtime is active.
    {
        std::lock_guard<std::mutex> lock(gRuntimeMutex);
        gRuntimeHandles.push_back(libdlHandle);
    }

    return true;
}

// --------------------------------------------------
// Change working directory
// --------------------------------------------------

extern "C"
JNIEXPORT jint JNICALL
Java_com_eka_sjlauncher_SJRuntimeBootstrap_nativeChangeDirectory(
        JNIEnv* env,
        jclass,
        jstring path) {

    if (path == nullptr) {
        LOGE("Directory path is null");
        return -1;
    }

    const char* nativePath =
            env->GetStringUTFChars(path, nullptr);

    if (nativePath == nullptr) {
        LOGE("Failed to read directory path");
        return -2;
    }

    int result = chdir(nativePath);

    if (result != 0) {
        int errorCode = errno;

        LOGE(
                "chdir failed: %s, errno=%d (%s)",
                nativePath,
                errorCode,
                strerror(errorCode)
        );
    } else {
        LOGI("Working directory changed: %s", nativePath);
    }

    env->ReleaseStringUTFChars(path, nativePath);

    return result;
}

// --------------------------------------------------
// Load native shared library
// --------------------------------------------------

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_eka_sjlauncher_SJRuntimeBootstrap_nativeDlopen(
        JNIEnv* env,
        jclass,
        jstring libraryPath) {

    if (libraryPath == nullptr) {
        LOGE("Library path is null");
        return JNI_FALSE;
    }

    const char* nativePath =
            env->GetStringUTFChars(libraryPath, nullptr);

    if (nativePath == nullptr) {
        LOGE("Failed to read library path");
        return JNI_FALSE;
    }

    dlerror();

    void* handle = dlopen(
            nativePath,
            RTLD_NOW | RTLD_GLOBAL
    );

    if (handle == nullptr) {
        const char* error = dlerror();
        {
            std::lock_guard<std::mutex> lock(gRuntimeMutex);
            gLastDlopenError = error != nullptr ? error : "unknown dlopen error";
        }

        LOGE(
                "dlopen failed for %s: %s",
                nativePath,
                error != nullptr ? error : "unknown error"
        );

        env->ReleaseStringUTFChars(libraryPath, nativePath);
        return JNI_FALSE;
    }

    {
        std::lock_guard<std::mutex> lock(gRuntimeMutex);
        gLastDlopenError.clear();
        gRuntimeHandles.push_back(handle);
    }

    LOGI("Native library loaded: %s", nativePath);

    env->ReleaseStringUTFChars(libraryPath, nativePath);

    return JNI_TRUE;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_eka_sjlauncher_SJRuntimeBootstrap_nativeGetLastDlopenError(
        JNIEnv* env,
        jclass) {
    std::lock_guard<std::mutex> lock(gRuntimeMutex);
    return env->NewStringUTF(gLastDlopenError.c_str());
}

// --------------------------------------------------
// Set process environment variable
// --------------------------------------------------

extern "C"
JNIEXPORT jint JNICALL
Java_com_eka_sjlauncher_SJRuntimeBootstrap_nativeSetEnvironment(
        JNIEnv* env,
        jclass,
        jstring name,
        jstring value) {

    if (name == nullptr || value == nullptr) {
        LOGE("Environment variable name/value is null");
        return -1;
    }

    const char* nativeName =
            env->GetStringUTFChars(name, nullptr);

    if (nativeName == nullptr) {
        LOGE("Failed to read environment variable name");
        return -2;
    }

    const char* nativeValue =
            env->GetStringUTFChars(value, nullptr);

    if (nativeValue == nullptr) {
        env->ReleaseStringUTFChars(name, nativeName);

        LOGE("Failed to read environment variable value");
        return -3;
    }

    int result = setenv(
            nativeName,
            nativeValue,
            1
    );

    if (result != 0) {
        int errorCode = errno;

        LOGE(
                "setenv failed: %s, errno=%d (%s)",
                nativeName,
                errorCode,
                strerror(errorCode)
        );

        env->ReleaseStringUTFChars(name, nativeName);
        env->ReleaseStringUTFChars(value, nativeValue);

        return result;
    }

    LOGI("Environment variable set: %s", nativeName);

    // Important:
    // Updating setenv() alone does not update Android's
    // existing linker namespace search path.
    //
    // Update the Android linker path when Java sets
    // LD_LIBRARY_PATH.

    if (strcmp(nativeName, "LD_LIBRARY_PATH") == 0) {

        bool updated =
                updateAndroidLinkerPath(nativeValue);

        if (!updated) {
            LOGW(
                    "LD_LIBRARY_PATH set in environment, "
                    "but Android linker path update failed"
            );
        }
    }

    env->ReleaseStringUTFChars(name, nativeName);
    env->ReleaseStringUTFChars(value, nativeValue);

    return 0;
}
